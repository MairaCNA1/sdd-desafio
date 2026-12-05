package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-018: passagem B, consistência da condição de viagem (parte conflito). A parte do limite
 * ampliado (90,00, 120,00, 375,00) entra neste mesmo teste na T-019. Cada caso passa antes pela
 * passagem A real, porque o grupo só vale para as despesas que sobreviveram a ela.
 */
@Tag("RN-006")
@Tag("AMB-007")
@Tag("AMB-009")
class Rn006ViagemTest {

    private static final Periodo JULHO = new Periodo(
            YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

    private static List<AvaliacaoDaDespesa> passagemB(DespesaBrutaDeTeste... despesas) {
        List<DespesaBruta> brutas = new ArrayList<>();
        for (DespesaBrutaDeTeste d : despesas) {
            brutas.add(d.build());
        }
        return passagemB(brutas);
    }

    private static List<AvaliacaoDaDespesa> passagemB(List<DespesaBruta> brutas) {
        List<AvaliacaoDaDespesa> daA = new PassagemA(JULHO, Politica.v3()).avaliar(brutas);
        return new PassagemB().avaliar(daA);
    }

    /** Alimentação em 03/07, 20,00 (cada despesa tem valor próprio para não ser duplicata). */
    private static DespesaBrutaDeTeste alimentacao(int posicao, String id, String valor) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto("2026-07-03")).categoria("alimentacao")
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static DespesaBrutaDeTeste viagem(DespesaBrutaDeTeste d, boolean emViagem) {
        return d.emViagem(bool(emViagem));
    }

    private static Motivo recusa(AvaliacaoDaDespesa a) {
        AvaliacaoDaDespesa.Recusada r = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, a);
        return r.motivo();
    }

    private static void assertViagemInconsistente(AvaliacaoDaDespesa a) {
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, recusa(a).codigo());
    }

    private static void assertSegue(AvaliacaoDaDespesa a) {
        assertInstanceOf(AvaliacaoDaDespesa.Elegivel.class, a);
    }

    // ---- conflito ----------------------------------------------------------------------------

    @Test
    @DisplayName("RN-006: duas despesas de alimentação no mesmo dia, uma com em_viagem verdadeiro e outra falso → ambas VIAGEM_INCONSISTENTE")
    void rn006_conflito_verdadeiro_e_falso() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true), viagem(alimentacao(2, "d-002", "38.00"), false));
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
    }

    @Test
    @DisplayName("RN-006: d-001 verdadeiro e d-002 ausente (vale falso) → ambas VIAGEM_INCONSISTENTE; outra data não é afetada")
    void rn006_conflito_verdadeiro_e_ausente() {
        DespesaBrutaDeTeste outraData = alimentacao(3, "d-006", "54.90").data(texto("2026-07-09"));
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true), alimentacao(2, "d-002", "38.00"), outraData);
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
        assertSegue(r.get(2));
    }

    @Test
    @DisplayName("RN-006: conflito detectado também quando a divergente vem depois no arquivo (e a primeira vem antes)")
    void rn006_conflito_independe_da_posicao() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "b", "11.00"), true),
                alimentacao(3, "c", "12.00").data(texto("2026-07-04")),
                viagem(alimentacao(4, "d", "13.00"), false));
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
        assertSegue(r.get(2));
        assertViagemInconsistente(r.get(3));
    }

    @Test
    @DisplayName("RN-006: a divergente primeiro e as concordantes depois: o grupo inteiro é recusado")
    void rn006_divergente_primeiro() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), false),
                viagem(alimentacao(2, "b", "11.00"), true),
                viagem(alimentacao(3, "c", "12.00"), true));
        r.forEach(Rn006ViagemTest::assertViagemInconsistente);
    }

    @Test
    @DisplayName("RN-006: grupo em que todas concordam segue: todas verdadeiras, todas falsas, todas ausentes, uma só")
    void rn006_grupo_coerente_segue() {
        passagemB(viagem(alimentacao(1, "a", "10.00"), true), viagem(alimentacao(2, "b", "11.00"), true))
                .forEach(Rn006ViagemTest::assertSegue);
        passagemB(viagem(alimentacao(1, "a", "10.00"), false), viagem(alimentacao(2, "b", "11.00"), false))
                .forEach(Rn006ViagemTest::assertSegue);
        passagemB(alimentacao(1, "a", "10.00"), alimentacao(2, "b", "11.00")).forEach(Rn006ViagemTest::assertSegue);
        passagemB(alimentacao(1, "a", "10.00"), viagem(alimentacao(2, "b", "11.00"), false))
                .forEach(Rn006ViagemTest::assertSegue);
        passagemB(viagem(alimentacao(1, "a", "10.00"), true)).forEach(Rn006ViagemTest::assertSegue);
    }

    @Test
    @DisplayName("RN-006: despesa recusada antes do passo 5 (falta de nota) não entra no grupo e não gera conflito nas demais")
    void rn006_recusada_antes_nao_entra_no_grupo() {
        DespesaBrutaDeTeste semNota = viagem(alimentacao(2, "b", "150.00"), false).temNotaFiscal(bool(false));
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true), semNota, viagem(alimentacao(3, "c", "12.00"), true));
        assertSegue(r.get(0));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(r.get(1)).codigo());
        assertSegue(r.get(2));
    }

    @Test
    @DisplayName("RN-008/RN-006: uma duplicata (recusada no passo 4) com em_viagem diferente não entra no grupo")
    void rn006_duplicata_nao_entra_no_grupo() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true), viagem(alimentacao(2, "b", "10.00"), false));
        assertSegue(r.get(0));
        assertEquals(Codigo.DUPLICATA, recusa(r.get(1)).codigo());
    }

    @Test
    @DisplayName("RN-006: id repetido, categoria desconhecida e fora do período também ficam fora do grupo")
    void rn006_outras_recusas_ficam_fora_do_grupo() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "a", "11.00"), false),
                viagem(alimentacao(3, "c", "12.00"), true),
                viagem(alimentacao(4, "d", "13.00"), false).data(texto("2026-04-15")));
        assertSegue(r.get(0));
        assertEquals(Codigo.DADOS_INVALIDOS, recusa(r.get(1)).codigo());
        assertSegue(r.get(2));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, recusa(r.get(3)).codigo());
    }

    @Test
    @DisplayName("RN-006: categorias diferentes no mesmo dia não conflitam")
    void rn006_categorias_diferentes_nao_conflitam() {
        DespesaBrutaDeTeste taxi = umaDespesa().posicao(2).id(texto("t")).data(texto("2026-07-03"))
                .categoria("transporte_urbano").valor(numero("30.00")).temNotaFiscal(bool(true))
                .emViagem(bool(false));
        List<AvaliacaoDaDespesa> r = passagemB(viagem(alimentacao(1, "a", "10.00"), true), taxi);
        r.forEach(Rn006ViagemTest::assertSegue);
    }

    @Test
    @DisplayName("RN-006: datas diferentes na mesma categoria não conflitam")
    void rn006_datas_diferentes_nao_conflitam() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "b", "10.00"), false).data(texto("2026-07-04")));
        r.forEach(Rn006ViagemTest::assertSegue);
    }

    @Test
    @DisplayName("RN-006/RN-009: a categoria do grupo é a normalizada: ALIMENTACAO e alimentacao são o mesmo grupo")
    void rn006_categoria_normalizada_no_grupo() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "b", "11.00"), false).categoria("ALIMENTACAO"));
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
    }

    @Test
    @Tag("D-004")
    @DisplayName("RN-006/D-004: a regra vale para qualquer categoria: duas hospedagens do mesmo dia divergentes são recusadas")
    void rn006_hospedagem_tambem() {
        DespesaBrutaDeTeste a = umaDespesa().posicao(1).id(texto("h1")).data(texto("2026-07-14"))
                .categoria("hospedagem").valor(numero("200.00")).temNotaFiscal(bool(true)).emViagem(bool(true));
        DespesaBrutaDeTeste b = umaDespesa().posicao(2).id(texto("h2")).data(texto("2026-07-14"))
                .categoria("hospedagem").valor(numero("210.00")).temNotaFiscal(bool(true));
        List<AvaliacaoDaDespesa> r = passagemB(a, b);
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
    }

    @Test
    @Tag("D-004")
    @DisplayName("RN-006/D-004: duas hospedagens do mesmo dia que concordam (ambas verdadeiras, ou ambas ausentes) seguem, cada uma contra o seu limite")
    void rn006_hospedagens_concordantes_seguem() {
        DespesaBrutaDeTeste a = umaDespesa().posicao(1).id(texto("h1")).data(texto("2026-07-14"))
                .categoria("hospedagem").valor(numero("200.00")).temNotaFiscal(bool(true));
        DespesaBrutaDeTeste b = umaDespesa().posicao(2).id(texto("h2")).data(texto("2026-07-14"))
                .categoria("hospedagem").valor(numero("210.00")).temNotaFiscal(bool(true));
        passagemB(a, b).forEach(Rn006ViagemTest::assertSegue);
        passagemB(viagem(a, true), viagem(b, true)).forEach(Rn006ViagemTest::assertSegue);
        // Concordando, cada uma é limitada sozinha: 375,00 em viagem cobre as duas (sem saldo compartilhado).
        List<Desfecho> r = ElegivelDeTeste.desfechos(viagem(a, true), viagem(b, true));
        assertDecisao("200.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("210.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
    }

    // ---- o que a passagem entrega ------------------------------------------------------------

    @Test
    @DisplayName("RN-006: a descrição cita os id de todas as despesas do grupo; o motivo é um só por despesa")
    void rn006_descricao_cita_os_ids() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true),
                viagem(alimentacao(2, "d-002", "38.00"), false),
                viagem(alimentacao(3, "d-099", "5.00"), true));
        for (AvaliacaoDaDespesa a : r) {
            String descricao = recusa(a).descricao();
            assertTrue(descricao.contains("d-001") && descricao.contains("d-002") && descricao.contains("d-099"),
                    descricao);
        }
    }

    @Test
    @DisplayName("RN-006: a saída tem o mesmo tamanho e a mesma ordem; as despesas já recusadas passam intactas")
    void rn006_ordem_e_passagem_das_recusadas() {
        List<DespesaBruta> brutas = new ArrayList<>();
        brutas.add(viagem(alimentacao(1, "a", "10.00"), true).build());
        brutas.add(alimentacao(2, "b", "11.00").categoria("coworking").build());
        brutas.add(viagem(alimentacao(3, "c", "12.00"), false).build());
        List<AvaliacaoDaDespesa> daA = new PassagemA(JULHO, Politica.v3()).avaliar(brutas);
        List<AvaliacaoDaDespesa> daB = new PassagemB().avaliar(daA);
        assertEquals(List.of(1, 2, 3), daB.stream().map(AvaliacaoDaDespesa::posicao).toList());
        assertSame(daA.get(1), daB.get(1));
        assertViagemInconsistente(daB.get(0));
        assertViagemInconsistente(daB.get(2));
    }

    @Test
    @DisplayName("RN-006: a recusa por viagem traz a despesa lida (id, data, em_viagem) e a bruta")
    void rn006_recusa_traz_a_despesa_lida() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true), viagem(alimentacao(2, "d-002", "38.00"), false));
        AvaliacaoDaDespesa.Recusada primeira = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, r.get(0));
        assertEquals("d-001", primeira.lida().orElseThrow().id());
        assertTrue(primeira.lida().orElseThrow().emViagem());
        assertEquals(1, primeira.bruta().posicao());
    }

    @Test
    @DisplayName("RN-006: sem estado: mesma entrada, mesmo resultado; lista vazia dá lista vazia")
    void rn006_sem_estado() {
        List<DespesaBruta> brutas = List.of(
                viagem(alimentacao(1, "a", "10.00"), true).build(), viagem(alimentacao(2, "b", "11.00"), false).build());
        assertEquals(passagemB(brutas), passagemB(brutas));
        assertTrue(new PassagemB().avaliar(List.of()).isEmpty());
    }

    @Test
    @DisplayName("RN-006: o texto de descricao e fornecedor nunca vira condição de viagem (AMB-007)")
    void rn006_nada_e_deduzido() {
        DespesaBrutaDeTeste hotel = alimentacao(1, "a", "10.00").descricao(texto("viagem a trabalho")).fornecedor(texto("Hotel"));
        DespesaBrutaDeTeste cafe = alimentacao(2, "b", "11.00").descricao(texto("cafe do hotel"));
        List<AvaliacaoDaDespesa> r = passagemB(hotel, cafe);
        r.forEach(Rn006ViagemTest::assertSegue);
        assertEquals(false, ((AvaliacaoDaDespesa.Elegivel) r.get(0)).despesa().emViagem());
    }

    @Test
    @DisplayName("RN-006: em_viagem com tipo errado é DADOS_INVALIDOS (passagem A) e fica fora do grupo")
    void rn006_em_viagem_invalido_fica_fora() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                alimentacao(2, "b", "11.00").emViagem(texto("sim")));
        assertSegue(r.get(0));
        assertEquals(Codigo.DADOS_INVALIDOS, recusa(r.get(1)).codigo());
    }

    @Test
    @DisplayName("RN-006: o exemplo oficial, sem o campo, não tem conflito: tudo que passou na passagem A segue")
    void rn006_exemplo_oficial_sem_conflito() {
        EntradaBruta bruta = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        Entrada entrada = ValidadorDeArquivo.validar(bruta);
        List<AvaliacaoDaDespesa> daA = new PassagemA(entrada.periodo(), Politica.v3()).avaliar(entrada.despesas());
        assertEquals(daA, new PassagemB().avaliar(daA));
    }

    @Test
    @DisplayName("RN-006: lido do JSON, d-001 com em_viagem true e d-002 sem o campo → ambas VIAGEM_INCONSISTENTE")
    void rn006_lido_do_json() {
        String json = "{\"despesas\":["
                + "{\"id\":\"d-001\",\"data\":\"2026-07-03\",\"categoria\":\"alimentacao\",\"valor\":72.50,"
                + "\"tem_nota_fiscal\":true,\"em_viagem\":true},"
                + "{\"id\":\"d-002\",\"data\":\"2026-07-03\",\"categoria\":\"alimentacao\",\"valor\":38.00,"
                + "\"tem_nota_fiscal\":true}]}";
        List<DespesaBruta> brutas = LeitorDeEntrada
                .ler(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)).despesas().orElseThrow();
        List<AvaliacaoDaDespesa> r = passagemB(brutas);
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
        assertEquals(Bruto.AUSENTE, brutas.get(1).emViagem());
    }

    // ---- T-019: limite normal ou ampliado ----------------------------------------------------

    private static final Politica POLITICA = Politica.v3();

    private static BigDecimal limite(DespesaBrutaDeTeste bruta) {
        return LimiteDaDespesa.de(ElegivelDeTeste.de(bruta), POLITICA);
    }

    private static DespesaBrutaDeTeste umaDa(String categoria, String valor) {
        return umaDespesa().id(texto("x")).data(texto("2026-07-10")).categoria(categoria)
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    @Test
    @DisplayName("RN-006: sem o campo, nenhuma despesa recebe limite ampliado: 60,00, 80,00 e 250,00")
    void rn006_limite_sem_o_campo() {
        assertEquals(new BigDecimal("60.00"), limite(umaDa("alimentacao", "61.00")));
        assertEquals(new BigDecimal("80.00"), limite(umaDa("transporte_urbano", "90.00")));
        assertEquals(new BigDecimal("250.00"), limite(umaDa("hospedagem", "90.00")));
    }

    @Test
    @Tag("AMB-008")
    @DisplayName("RN-006: em viagem os tetos são ampliados em 50%: 90,00, 120,00 e 375,00")
    void rn006_limite_em_viagem() {
        assertEquals(new BigDecimal("90.00"), limite(viagem(umaDa("alimentacao", "61.00"), true)));
        assertEquals(new BigDecimal("120.00"), limite(viagem(umaDa("transporte_urbano", "90.00"), true)));
        assertEquals(new BigDecimal("375.00"), limite(viagem(umaDa("hospedagem", "90.00"), true)));
    }

    @Test
    @DisplayName("RN-006: em_viagem falso explícito dá o mesmo limite que ausente")
    void rn006_limite_falso_igual_a_ausente() {
        assertEquals(limite(umaDa("alimentacao", "61.00")), limite(viagem(umaDa("alimentacao", "61.00"), false)));
        assertEquals(limite(umaDa("transporte_urbano", "61.00")),
                limite(viagem(umaDa("transporte_urbano", "61.00"), false)));
    }

    @Test
    @DisplayName("RN-006: d-014 (ALIMENTACAO, 61,00) em viagem tem limite 90,00 (cabe inteira); sem viagem, 60,00")
    void rn006_limite_d014() {
        DespesaBrutaDeTeste d014 = umaDespesa().id(texto("d-014")).data(texto("2026-07-31"))
                .categoria("ALIMENTACAO").valor(numero("61.00")).temNotaFiscal(bool(true));
        assertEquals(new BigDecimal("60.00"), limite(d014));
        assertEquals(new BigDecimal("90.00"), limite(viagem(d014, true)));
    }

    @Test
    @Tag("AMB-008")
    @DisplayName("RN-006: d-003 (100,00) em viagem tem limite de transporte 120,00 e a nota continua dispensada em 100,00 e exigida em 100,01")
    void rn006_limite_d003_em_viagem() {
        DespesaBrutaDeTeste d003 = umaDespesa().id(texto("d-003")).data(texto("2026-07-06"))
                .categoria("transporte_urbano").valor(numero("100.00")).temNotaFiscal(bool(false));
        Despesa d = ElegivelDeTeste.de(viagem(d003, true));
        assertTrue(d.emViagem());
        assertEquals(new BigDecimal("120.00"), LimiteDaDespesa.de(d, POLITICA));
        assertFalse(POLITICA.exigeNotaFiscal(d.valor()));
        // O limiar de nota não é ampliado pela viagem (AMB-008): 100,01 em viagem e sem nota é recusada.
        List<AvaliacaoDaDespesa> r = new PassagemA(ElegivelDeTeste.JULHO, POLITICA).avaliar(List.of(
                viagem(d003, true).valor(numero("100.01")).build()));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(r.get(0)).codigo());
    }

    @Test
    @DisplayName("RN-006/AMB-007: d-011 (café do hotel) sem o campo tem limite normal, apesar de hotel e da hospedagem d-010 no dia anterior")
    void rn006_limite_d011_nao_infere_viagem() {
        DespesaBrutaDeTeste d011 = umaDespesa().id(texto("d-011")).data(texto("2026-07-15")).categoria("alimentacao")
                .descricao(texto("Cafe do hotel")).fornecedor(texto("Hotel Rio")).valor(numero("33.333"))
                .temNotaFiscal(bool(true));
        assertEquals(new BigDecimal("60.00"), limite(d011));
    }

    @Test
    @DisplayName("RN-006: o limite sai em escala 2 e a viagem não muda o valor da despesa")
    void rn006_limite_em_escala_2() {
        Despesa d = ElegivelDeTeste.de(viagem(umaDa("alimentacao", "61.00"), true));
        assertEquals(2, LimiteDaDespesa.de(d, POLITICA).scale());
        assertEquals(new BigDecimal("61.00"), d.valor());
    }

    // ---- T-020: alimentação em viagem (saldo de 90,00) ---------------------------------------

    private static Decisao decisao(Desfecho d) {
        return assertInstanceOf(Desfecho.Decidida.class, d).decisao();
    }

    private static void assertDecisao(String aprovado, String recusado, Status status, Decisao d) {
        assertEquals(new BigDecimal(aprovado), d.valorAprovado(), "aprovado " + d.valorAprovado());
        assertEquals(new BigDecimal(recusado), d.valorRecusado(), "recusado " + d.valorRecusado());
        assertEquals(status, d.status());
    }

    @Test
    @DisplayName("RN-006: d-001 + d-002 ambas em viagem: saldo de 90,00; d-001 recebe 72,50 e d-002 recebe 17,50")
    void rn006_saldo_d001_d002_em_viagem() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                viagem(alimentacao(1, "d-001", "72.50"), true), viagem(alimentacao(2, "d-002", "38.00"), true));
        Decisao d001 = decisao(r.get(0));
        assertDecisao("72.50", "0.00", Status.APROVADA_INTEGRAL, d001);
        assertEquals(new BigDecimal("90.00"), d001.limiteAplicado());
        Decisao d002 = decisao(r.get(1));
        assertDecisao("17.50", "20.50", Status.APROVADA_PARCIAL, d002);
        assertEquals(Codigo.LIMITE_EXCEDIDO, d002.motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-006: d-014 (61,00) com em_viagem verdadeiro → 61,00 integral (saldo de 90,00)")
    void rn006_saldo_d014_em_viagem() {
        Decisao d = decisao(ElegivelDeTeste.desfechos(
                viagem(alimentacao(1, "d-014", "61.00").data(texto("2026-07-31")).categoria("ALIMENTACAO"), true)).get(0));
        assertDecisao("61.00", "0.00", Status.APROVADA_INTEGRAL, d);
        assertTrue(d.motivo().isEmpty());
        assertEquals(new BigDecimal("90.00"), d.limiteAplicado());
    }

    @Test
    @DisplayName("RN-006: sem viagem, d-014 (61,00) recebe 60,00; o mesmo valor em viagem recebe tudo: só o campo muda o resultado")
    void rn006_saldo_so_o_campo_muda_o_resultado() {
        DespesaBrutaDeTeste d014 = alimentacao(1, "d-014", "61.00").data(texto("2026-07-31"));
        assertDecisao("60.00", "1.00", Status.APROVADA_PARCIAL, decisao(ElegivelDeTeste.desfechos(d014).get(0)));
        assertDecisao("61.00", "0.00", Status.APROVADA_INTEGRAL,
                decisao(ElegivelDeTeste.desfechos(viagem(d014, true)).get(0)));
    }

    @Test
    @DisplayName("RN-006: conflito de viagem não consome saldo: a despesa do mesmo dia recusada pelo conflito não tira saldo de ninguém")
    void rn006_saldo_conflito_nao_consome() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                viagem(alimentacao(1, "d-001", "72.50"), true),
                alimentacao(2, "d-002", "38.00"),
                alimentacao(3, "d-020", "10.00").data(texto("2026-07-04")));
        assertEquals(Codigo.VIAGEM_INCONSISTENTE,
                assertInstanceOf(Desfecho.JaRecusada.class, r.get(0)).recusada().motivo().codigo());
        assertEquals(Codigo.VIAGEM_INCONSISTENTE,
                assertInstanceOf(Desfecho.JaRecusada.class, r.get(1)).recusada().motivo().codigo());
        assertDecisao("10.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(2)));
    }

    @Test
    @DisplayName("RN-006: categoria fora da política não chega ao limite: é erro de programação")
    void rn006_limite_categoria_fora_da_politica() {
        Despesa d = ElegivelDeTeste.de(umaDa("alimentacao", "10.00"));
        Despesa coworking = new Despesa(d.posicao(), d.id(), d.data(), "coworking", d.valor(), true, false,
                d.quantidadeDiarias(), "", "");
        assertThrows(IllegalArgumentException.class, () -> LimiteDaDespesa.de(coworking, POLITICA));
    }
}
