package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-020: saldo diário de alimentação (RN-001) e o que ele causa na RN-004 e na RN-006. Cada caso
 * passa pelas passagens A, B e C reais; o total do resultado e o registro são da T-022.
 */
@Tag("RN-001")
@Tag("RN-004")
@Tag("AMB-001")
@Tag("AMB-002")
class Rn001AlimentacaoSaldoDiarioTest {

    private static final String DIA3 = "2026-07-03";

    private static DespesaBrutaDeTeste alimentacao(int posicao, String id, String data, String valor) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto(data)).categoria("alimentacao")
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static Decisao decisao(Desfecho d) {
        return assertInstanceOf(Desfecho.Decidida.class, d).decisao();
    }

    private static void assertDecisao(String aprovado, String recusado, Status status, Decisao d) {
        assertEquals(new BigDecimal(aprovado), d.valorAprovado(), "aprovado " + d.valorAprovado());
        assertEquals(new BigDecimal(recusado), d.valorRecusado(), "recusado " + d.valorRecusado());
        assertEquals(status, d.status());
    }

    private static Codigo motivo(Decisao d) {
        return d.motivo().orElseThrow().codigo();
    }

    // ---- RN-001: o saldo do dia ---------------------------------------------------------------

    @Test
    @DisplayName("RN-001: d-001 (72,50) recebe 60,00 e recusa 12,50; d-002 (38,00) do mesmo dia recebe 0,00 por SALDO_DIARIO_ESGOTADO")
    void rn001_d001_d002() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "d-001", DIA3, "72.50"), alimentacao(2, "d-002", DIA3, "38.00"));
        Decisao d001 = decisao(r.get(0));
        assertDecisao("60.00", "12.50", Status.APROVADA_PARCIAL, d001);
        assertEquals(Codigo.LIMITE_EXCEDIDO, motivo(d001));
        assertEquals(new BigDecimal("60.00"), d001.limiteAplicado());
        Decisao d002 = decisao(r.get(1));
        assertDecisao("0.00", "38.00", Status.RECUSADA, d002);
        assertEquals(Codigo.SALDO_DIARIO_ESGOTADO, motivo(d002));
        assertEquals(new BigDecimal("60.00"), d002.limiteAplicado());
    }

    @Test
    @DisplayName("RN-001: ordem trocada no arquivo: d-002 recebe 38,00 e d-001 recebe 22,00 (só a ordem muda)")
    void rn001_ordem_trocada() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "d-002", DIA3, "38.00"), alimentacao(2, "d-001", DIA3, "72.50"));
        Decisao d002 = decisao(r.get(0));
        assertDecisao("38.00", "0.00", Status.APROVADA_INTEGRAL, d002);
        assertTrue(d002.motivo().isEmpty());
        Decisao d001 = decisao(r.get(1));
        assertDecisao("22.00", "50.50", Status.APROVADA_PARCIAL, d001);
        assertEquals(Codigo.LIMITE_EXCEDIDO, motivo(d001));
    }

    @Test
    @DisplayName("RN-001: d-006 (54,90) sozinha recebe tudo e o saldo restante do dia é 5,10 (a próxima de 10,00 recebe 5,10)")
    void rn001_d006_saldo_restante() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "d-006", "2026-07-09", "54.90"), alimentacao(2, "x", "2026-07-09", "10.00"));
        assertDecisao("54.90", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("5.10", "4.90", Status.APROVADA_PARCIAL, decisao(r.get(1)));
    }

    @Test
    @DisplayName("RN-008/RN-001: após d-006 e d-007 (duplicata), uma terceira de 10,00 no mesmo dia recebe 5,10: a duplicata não consumiu saldo")
    void rn001_duplicata_nao_consome() {
        DespesaBrutaDeTeste d006 = alimentacao(1, "d-006", "2026-07-09", "54.90")
                .fornecedor(texto("Tavola")).descricao(texto("Almoco"));
        DespesaBrutaDeTeste d007 = alimentacao(2, "d-007", "2026-07-09", "54.90")
                .fornecedor(texto("Tavola")).descricao(texto("Almoco"));
        List<Desfecho> r = ElegivelDeTeste.desfechos(d006, d007, alimentacao(3, "d-015", "2026-07-09", "10.00"));
        assertDecisao("54.90", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertEquals(Codigo.DUPLICATA, assertInstanceOf(Desfecho.JaRecusada.class, r.get(1)).recusada().motivo().codigo());
        assertDecisao("5.10", "4.90", Status.APROVADA_PARCIAL, decisao(r.get(2)));
    }

    @Test
    @DisplayName("RN-001: o saldo não acumula: 20,00 num dia e 100,00 no dia seguinte → o segundo recebe 60,00")
    void rn001_dia_seguinte_sem_acumulo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "a", "2026-07-03", "20.00"), alimentacao(2, "b", "2026-07-04", "100.00"));
        assertDecisao("20.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("60.00", "40.00", Status.APROVADA_PARCIAL, decisao(r.get(1)));
    }

    @Test
    @DisplayName("RN-001: exatamente 60,00 é paga integralmente; 60,01 paga 60,00 e recusa 0,01")
    void rn001_fronteira_do_teto() {
        assertDecisao("60.00", "0.00", Status.APROVADA_INTEGRAL,
                decisao(ElegivelDeTeste.desfechos(alimentacao(1, "a", DIA3, "60.00")).get(0)));
        Decisao acima = decisao(ElegivelDeTeste.desfechos(alimentacao(1, "a", DIA3, "60.01")).get(0));
        assertDecisao("60.00", "0.01", Status.APROVADA_PARCIAL, acima);
        assertEquals(Codigo.LIMITE_EXCEDIDO, motivo(acima));
    }

    @Test
    @DisplayName("RN-001/RN-004: d-014 (ALIMENTACAO, 61,00) → aprovado 60,00, recusado 1,00, aprovada_parcial, LIMITE_EXCEDIDO")
    void rn001_d014() {
        Decisao d = decisao(ElegivelDeTeste.desfechos(
                alimentacao(1, "d-014", "2026-07-31", "61.00").categoria("ALIMENTACAO")).get(0));
        assertDecisao("60.00", "1.00", Status.APROVADA_PARCIAL, d);
        assertEquals(Codigo.LIMITE_EXCEDIDO, motivo(d));
    }

    @Test
    @Tag("AMB-016")
    @DisplayName("AMB-016: d-012 (sábado, plantão, 47,20) recebe 47,20 sem tratamento especial; o dia da semana não muda nada")
    void rn001_d012_plantao_sem_tratamento_especial() {
        Decisao sabado = decisao(ElegivelDeTeste.desfechos(
                alimentacao(1, "d-012", "2026-07-18", "47.20").descricao(texto("Almoco - plantao"))).get(0));
        assertDecisao("47.20", "0.00", Status.APROVADA_INTEGRAL, sabado);
        // 2026-07-18 é sábado; 20 e 21 são segunda e terça. O mesmo valor dá o mesmo resultado.
        for (String dia : List.of("2026-07-18", "2026-07-19", "2026-07-20", "2026-07-21")) {
            Decisao d = decisao(ElegivelDeTeste.desfechos(alimentacao(1, "x", dia, "72.50")).get(0));
            assertDecisao("60.00", "12.50", Status.APROVADA_PARCIAL, d);
            assertEquals(new BigDecimal("60.00"), d.limiteAplicado());
        }
    }

    @ParameterizedTest(name = "dois lançamentos {0} e {1} no mesmo dia → {2} e {3}")
    @DisplayName("RN-001/RN-004: aprovado + recusado = original em cada despesa, e o aprovado do dia nunca passa de 60,00")
    @CsvSource({
        "30.00,30.00,30.00,30.00", "30.00,40.00,30.00,30.00", "59.99,0.02,59.99,0.01",
        "60.00,0.01,60.00,0.00", "100.00,100.00,60.00,0.00", "0.01,0.01,0.01,0.01"})
    void rn001_soma_fecha(String v1, String v2, String ap1, String ap2) {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "a", DIA3, v1), alimentacao(2, "b", DIA3, v2).descricao(texto("outra")));
        Decisao a = decisao(r.get(0));
        Decisao b = decisao(r.get(1));
        assertEquals(new BigDecimal(ap1), a.valorAprovado());
        assertEquals(new BigDecimal(ap2), b.valorAprovado());
        for (Decisao d : List.of(a, b)) {
            assertEquals(0, d.despesa().valor().compareTo(d.valorAprovado().add(d.valorRecusado())));
        }
        assertTrue(a.valorAprovado().add(b.valorAprovado()).compareTo(new BigDecimal("60.00")) <= 0);
    }

    // ---- despesas recusadas não consomem saldo -----------------------------------------------

    @Test
    @DisplayName("RN-012/RN-001: despesa recusada por id repetido não consome saldo: a seguinte do mesmo dia recebe o saldo como se ela não existisse")
    void rn001_id_repetido_nao_consome_saldo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "d-030", DIA3, "30.00"),
                alimentacao(2, "d-030", DIA3, "50.00"),
                alimentacao(3, "d-031", DIA3, "40.00"));
        assertDecisao("30.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertEquals(Codigo.DADOS_INVALIDOS, assertInstanceOf(Desfecho.JaRecusada.class, r.get(1)).recusada().motivo().codigo());
        // Se a repetida tivesse consumido 30,00, esta receberia 0,00; sem ela, recebe os 30,00 que sobram.
        assertDecisao("30.00", "10.00", Status.APROVADA_PARCIAL, decisao(r.get(2)));
    }

    @Test
    @DisplayName("RN-005/RN-001: despesa recusada por falta de nota não consome saldo")
    void rn001_nota_ausente_nao_consome_saldo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "a", DIA3, "150.00").temNotaFiscal(bool(false)),
                alimentacao(2, "b", DIA3, "60.00"));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, assertInstanceOf(Desfecho.JaRecusada.class, r.get(0)).recusada().motivo().codigo());
        assertDecisao("60.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
    }

    @Test
    @DisplayName("RN-001: fora do período, categoria desconhecida e estorno também não consomem saldo")
    void rn001_outras_recusas_nao_consomem_saldo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "a", "2026-07-31", "50.00").data(texto("2026-08-01")),
                alimentacao(2, "b", DIA3, "50.00").categoria("coworking"),
                alimentacao(3, "c", DIA3, "-50.00"),
                alimentacao(4, "d", DIA3, "60.00"));
        for (int i = 0; i < 3; i++) {
            assertInstanceOf(Desfecho.JaRecusada.class, r.get(i));
        }
        assertDecisao("60.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(3)));
    }

    // ---- independência e ordem ---------------------------------------------------------------

    @Test
    @DisplayName("RN-001: hospedagem do mesmo dia não consome o saldo de alimentação e vice-versa")
    void rn001_hospedagem_nao_divide_saldo() {
        DespesaBrutaDeTeste hotel = umaDespesa().posicao(1).id(texto("h")).data(texto(DIA3)).categoria("hospedagem")
                .valor(numero("250.00")).temNotaFiscal(bool(true));
        List<Desfecho> r = ElegivelDeTeste.desfechos(hotel, alimentacao(2, "a", DIA3, "60.00"));
        assertDecisao("250.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("60.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
    }

    @Test
    @DisplayName("RN-001: a saída tem o mesmo tamanho e a mesma ordem; as já recusadas passam intactas")
    void rn001_ordem_e_passagem_das_recusadas() {
        List<DespesaBruta> brutas = new ArrayList<>();
        brutas.add(alimentacao(1, "a", DIA3, "10.00").build());
        brutas.add(alimentacao(2, "b", DIA3, "10.00").categoria("coworking").build());
        brutas.add(alimentacao(3, "c", DIA3, "20.00").build());
        List<Desfecho> r = ElegivelDeTeste.desfechos(brutas);
        assertEquals(List.of(1, 2, 3), r.stream().map(Desfecho::posicao).toList());
        assertInstanceOf(Desfecho.JaRecusada.class, r.get(1));
    }

    @Test
    @DisplayName("RN-001: a decisão não guarda estado entre chamadas: mesma entrada, mesmo resultado")
    void rn001_sem_estado_entre_chamadas() {
        List<DespesaBruta> brutas = List.of(
                alimentacao(1, "a", DIA3, "72.50").build(), alimentacao(2, "b", DIA3, "38.00").build());
        assertEquals(ElegivelDeTeste.desfechos(brutas), ElegivelDeTeste.desfechos(brutas));
        assertTrue(new PassagemC(Politica.v3()).avaliar(List.of()).isEmpty());
    }

    @Test
    @DisplayName("RN-001: o saldo é por data da despesa, não pela ordem de envio: lançamentos fora de ordem de data dividem o saldo de cada dia")
    void rn001_datas_intercaladas() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "a", "2026-07-03", "50.00"),
                alimentacao(2, "b", "2026-07-04", "50.00"),
                alimentacao(3, "c", "2026-07-03", "45.00"),
                alimentacao(4, "d", "2026-07-04", "5.00"));
        assertDecisao("50.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("50.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
        assertDecisao("10.00", "35.00", Status.APROVADA_PARCIAL, decisao(r.get(2)));
        assertDecisao("5.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(3)));
    }

    @Test
    @DisplayName("RN-001: a categoria do saldo é a normalizada: ALIMENTACAO e alimentacao dividem o mesmo saldo")
    void rn001_categoria_normalizada() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "a", DIA3, "40.00"), alimentacao(2, "b", DIA3, "41.00").categoria("ALIMENTACAO"));
        assertDecisao("40.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("20.00", "21.00", Status.APROVADA_PARCIAL, decisao(r.get(1)));
    }

    // ---- exemplo oficial (alimentação e hospedagem) -----------------------------------------

    @Test
    @DisplayName("RN-001/RN-004: exemplo oficial, alimentação e hospedagem: d-001, d-002, d-006, d-010, d-011, d-012 e d-014 conforme a tabela 7.1")
    void rn001_exemplo_oficial() {
        EntradaBruta entrada = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        // d-003 é transporte (saldo de transporte é da T-021) e fica de fora desta lista.
        List<DespesaBruta> brutas = entrada.despesas().orElseThrow().stream()
                .filter(b -> !"d-003".equals(((Bruto.Texto) b.id()).valor())).toList();
        List<Desfecho> r = ElegivelDeTeste.desfechos(brutas);
        for (int i = 0; i < brutas.size(); i++) {
            String id = ((Bruto.Texto) brutas.get(i).id()).valor();
            if (!(r.get(i) instanceof Desfecho.Decidida decidida)) {
                continue;
            }
            Decisao d = decidida.decisao();
            switch (id) {
                case "d-001" -> assertDecisao("60.00", "12.50", Status.APROVADA_PARCIAL, d);
                case "d-002" -> assertDecisao("0.00", "38.00", Status.RECUSADA, d);
                case "d-006" -> assertDecisao("54.90", "0.00", Status.APROVADA_INTEGRAL, d);
                case "d-010" -> assertDecisao("250.00", "230.00", Status.APROVADA_PARCIAL, d);
                case "d-011" -> assertDecisao("33.33", "0.00", Status.APROVADA_INTEGRAL, d);
                case "d-012" -> assertDecisao("47.20", "0.00", Status.APROVADA_INTEGRAL, d);
                case "d-014" -> assertDecisao("60.00", "1.00", Status.APROVADA_PARCIAL, d);
                default -> throw new AssertionError("despesa inesperada decidida: " + id);
            }
        }
        List<String> decididas = new ArrayList<>();
        for (int i = 0; i < brutas.size(); i++) {
            if (r.get(i) instanceof Desfecho.Decidida) {
                decididas.add(((Bruto.Texto) brutas.get(i).id()).valor());
            }
        }
        assertEquals(List.of("d-001", "d-002", "d-006", "d-010", "d-011", "d-012", "d-014"), decididas);
    }

    @Test
    @DisplayName("RN-001: recusa já definida passa intacta (mesma instância) pela passagem C")
    void rn001_ja_recusada_passa_intacta() {
        List<AvaliacaoDaDespesa> daA = new PassagemA(ElegivelDeTeste.JULHO, Politica.v3())
                .avaliar(List.of(alimentacao(1, "a", DIA3, "10.00").categoria("coworking").build()));
        AvaliacaoDaDespesa.Recusada recusada = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, daA.get(0));
        Desfecho d = new PassagemC(Politica.v3()).avaliar(daA).get(0);
        assertSame(recusada, assertInstanceOf(Desfecho.JaRecusada.class, d).recusada());
    }
}
