package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * T-021: saldo diário de transporte urbano (RN-002), independente do de alimentação. Cada caso passa
 * pelas passagens A, B e C reais; o total do resultado e o registro são da T-022.
 */
@Tag("RN-002")
@Tag("RN-004")
@Tag("AMB-001")
@Tag("AMB-002")
class Rn002TransporteSaldoDiarioTest {

    private static final String DIA6 = "2026-07-06";

    private static DespesaBrutaDeTeste transporte(int posicao, String id, String data, String valor) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto(data)).categoria("transporte_urbano")
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static DespesaBrutaDeTeste alimentacao(int posicao, String id, String data, String valor) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto(data)).categoria("alimentacao")
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static Decisao decisao(Desfecho d) {
        return assertInstanceOf(Desfecho.Decidida.class, d).decisao();
    }

    private static Codigo recusa(Desfecho d) {
        return assertInstanceOf(Desfecho.JaRecusada.class, d).recusada().motivo().codigo();
    }

    private static void assertDecisao(String aprovado, String recusado, Status status, Decisao d) {
        assertEquals(new BigDecimal(aprovado), d.valorAprovado(), "aprovado " + d.valorAprovado());
        assertEquals(new BigDecimal(recusado), d.valorRecusado(), "recusado " + d.valorRecusado());
        assertEquals(status, d.status());
    }

    @Test
    @DisplayName("RN-002: d-003 (100,00, sem nota) recebe 80,00 e recusa 20,00: parcial por LIMITE_EXCEDIDO, com a nota dispensada em 100,00")
    void rn002_d003() {
        Decisao d = decisao(ElegivelDeTeste.desfechos(
                transporte(1, "d-003", DIA6, "100.00").temNotaFiscal(bool(false))).get(0));
        assertDecisao("80.00", "20.00", Status.APROVADA_PARCIAL, d);
        assertEquals(Codigo.LIMITE_EXCEDIDO, d.motivo().orElseThrow().codigo());
        assertEquals(new BigDecimal("80.00"), d.limiteAplicado());
    }

    @Test
    @DisplayName("RN-002: duas despesas de transporte de 50,00 no mesmo dia → a primeira recebe 50,00 e a segunda 30,00")
    void rn002_cinquenta_mais_cinquenta() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "a", DIA6, "50.00"), transporte(2, "b", DIA6, "50.00").descricao(texto("volta")));
        assertDecisao("50.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        Decisao segunda = decisao(r.get(1));
        assertDecisao("30.00", "20.00", Status.APROVADA_PARCIAL, segunda);
        assertEquals(Codigo.LIMITE_EXCEDIDO, segunda.motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-002: com o saldo de 80,00 zerado, a seguinte do dia é recusada com SALDO_DIARIO_ESGOTADO")
    void rn002_saldo_esgotado() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "a", DIA6, "80.00"), transporte(2, "b", DIA6, "10.00"));
        assertDecisao("80.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        Decisao segunda = decisao(r.get(1));
        assertDecisao("0.00", "10.00", Status.RECUSADA, segunda);
        assertEquals(Codigo.SALDO_DIARIO_ESGOTADO, segunda.motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-002: um dia com 60,00 de alimentação e 80,00 de transporte: ambos pagos integralmente (saldos independentes)")
    void rn002_saldos_independentes() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "a", DIA6, "60.00"), transporte(2, "t", DIA6, "80.00"));
        assertDecisao("60.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("80.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
        assertEquals(new BigDecimal("60.00"), decisao(r.get(0)).limiteAplicado());
        assertEquals(new BigDecimal("80.00"), decisao(r.get(1)).limiteAplicado());
    }

    @Test
    @DisplayName("RN-002: o saldo de transporte esgotado não tira nada da alimentação do mesmo dia, em qualquer ordem")
    void rn002_independentes_em_qualquer_ordem() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "t1", DIA6, "80.00"), alimentacao(2, "a", DIA6, "60.00"),
                transporte(3, "t2", DIA6, "5.00"), alimentacao(4, "a2", DIA6, "1.00"));
        assertDecisao("80.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("60.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
        assertEquals(Codigo.SALDO_DIARIO_ESGOTADO, decisao(r.get(2)).motivo().orElseThrow().codigo());
        assertEquals(Codigo.SALDO_DIARIO_ESGOTADO, decisao(r.get(3)).motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-002: o saldo de transporte não acumula: 30,00 num dia e 100,00 no seguinte → o segundo recebe 80,00")
    void rn002_dia_seguinte_sem_acumulo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "a", "2026-07-06", "30.00"), transporte(2, "b", "2026-07-07", "100.00"));
        assertDecisao("30.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("80.00", "20.00", Status.APROVADA_PARCIAL, decisao(r.get(1)));
    }

    @Test
    @DisplayName("RN-002: exatamente 80,00 é paga integralmente; 80,01 paga 80,00 e recusa 0,01")
    void rn002_fronteira_do_teto() {
        assertDecisao("80.00", "0.00", Status.APROVADA_INTEGRAL,
                decisao(ElegivelDeTeste.desfechos(transporte(1, "a", DIA6, "80.00")).get(0)));
        assertDecisao("80.00", "0.01", Status.APROVADA_PARCIAL,
                decisao(ElegivelDeTeste.desfechos(transporte(1, "a", DIA6, "80.01")).get(0)));
    }

    // ---- RN-006: transporte em viagem (teto de 120,00) ---------------------------------------

    @Test
    @Tag("RN-006")
    @DisplayName("RN-006: d-003 e d-004 em viagem: d-003 recebe 100,00 (limite 120,00) e d-004 continua recusada por nota")
    void rn006_d003_d004_em_viagem() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "d-003", DIA6, "100.00").temNotaFiscal(bool(false)).emViagem(bool(true)),
                transporte(2, "d-004", DIA6, "100.01").temNotaFiscal(bool(false)).emViagem(bool(true)));
        Decisao d003 = decisao(r.get(0));
        assertDecisao("100.00", "0.00", Status.APROVADA_INTEGRAL, d003);
        assertEquals(new BigDecimal("120.00"), d003.limiteAplicado());
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(r.get(1)));
    }

    @Test
    @Tag("RN-006")
    @DisplayName("RN-006: em viagem o saldo de transporte é 120,00: 100,00 + 50,00 → 100,00 e 20,00")
    void rn006_saldo_de_120() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "a", DIA6, "100.00").emViagem(bool(true)),
                transporte(2, "b", DIA6, "50.00").emViagem(bool(true)));
        assertDecisao("100.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertDecisao("20.00", "30.00", Status.APROVADA_PARCIAL, decisao(r.get(1)));
    }

    @Test
    @Tag("RN-006")
    @DisplayName("RN-006: transporte em viagem e transporte sem viagem no mesmo dia → VIAGEM_INCONSISTENTE, sem consumir saldo")
    void rn006_conflito_em_transporte() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "a", DIA6, "50.00").emViagem(bool(true)),
                transporte(2, "b", DIA6, "60.00"),
                transporte(3, "c", "2026-07-07", "70.00"));
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, recusa(r.get(0)));
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, recusa(r.get(1)));
        assertDecisao("70.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(2)));
    }

    // ---- despesas recusadas não consomem saldo -----------------------------------------------

    @Test
    @Tag("RN-010")
    @DisplayName("RN-010/RN-002: estorno de transporte do mesmo dia não abate: o estorno é VALOR_NEGATIVO e a despesa de 50,00 recebe 50,00")
    void rn002_estorno_nao_abate() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "d-009", "2026-07-11", "-45.00").temNotaFiscal(bool(false)),
                transporte(2, "x", "2026-07-11", "50.00"));
        assertEquals(Codigo.VALOR_NEGATIVO, recusa(r.get(0)));
        assertDecisao("50.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
    }

    @Test
    @Tag("RN-010")
    @DisplayName("RN-010/RN-002: o estorno não aumenta nem reduz o saldo: 80,00 do mesmo dia seguem 80,00, e o excedente continua recusado")
    void rn002_estorno_nao_muda_o_saldo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "e", DIA6, "-30.00"), transporte(2, "a", DIA6, "80.00"), transporte(3, "b", DIA6, "10.00"));
        assertEquals(Codigo.VALOR_NEGATIVO, recusa(r.get(0)));
        assertDecisao("80.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
        assertEquals(Codigo.SALDO_DIARIO_ESGOTADO, decisao(r.get(2)).motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-012/RN-002: despesa de transporte recusada por id repetido não consome saldo: a seguinte recebe o saldo como se ela não existisse")
    void rn002_id_repetido_nao_consome_saldo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "d-040", DIA6, "30.00"),
                transporte(2, "d-040", DIA6, "50.00"),
                transporte(3, "d-041", DIA6, "60.00"));
        assertDecisao("30.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(0)));
        assertEquals(Codigo.DADOS_INVALIDOS, recusa(r.get(1)));
        // Se a repetida tivesse consumido 50,00, esta receberia 0,00; sem ela, recebe os 50,00 que sobram.
        assertDecisao("50.00", "10.00", Status.APROVADA_PARCIAL, decisao(r.get(2)));
    }

    @Test
    @Tag("RN-005")
    @DisplayName("RN-005/RN-002: despesa de transporte recusada por falta de nota não consome saldo")
    void rn002_nota_ausente_nao_consome_saldo() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "d-004", DIA6, "100.01").temNotaFiscal(bool(false)),
                transporte(2, "x", DIA6, "80.00"));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(r.get(0)));
        assertDecisao("80.00", "0.00", Status.APROVADA_INTEGRAL, decisao(r.get(1)));
    }

    @Test
    @DisplayName("RN-002: aprovado + recusado = valor original em toda despesa de transporte decidida")
    void rn002_soma_fecha() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "a", DIA6, "100.00"), transporte(2, "b", DIA6, "0.01"),
                transporte(3, "c", DIA6, "33.333"), transporte(4, "d", "2026-07-07", "79.99"));
        for (Desfecho desfecho : r) {
            Decisao d = decisao(desfecho);
            assertEquals(0, d.despesa().valor().compareTo(d.valorAprovado().add(d.valorRecusado())));
            assertTrue(d.valorAprovado().compareTo(new BigDecimal("80.00")) <= 0);
        }
    }

    @Test
    @DisplayName("RN-002: a saída tem o mesmo tamanho e a mesma ordem, com transporte, alimentação e hospedagem misturados")
    void rn002_ordem_com_categorias_misturadas() {
        DespesaBrutaDeTeste hotel = umaDespesa().posicao(3).id(texto("h")).data(texto(DIA6)).categoria("hospedagem")
                .valor(numero("480.00")).temNotaFiscal(bool(true));
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                transporte(1, "t", DIA6, "100.00"), alimentacao(2, "a", DIA6, "72.50"), hotel);
        assertEquals(List.of(1, 2, 3), r.stream().map(Desfecho::posicao).toList());
        assertDecisao("80.00", "20.00", Status.APROVADA_PARCIAL, decisao(r.get(0)));
        assertDecisao("60.00", "12.50", Status.APROVADA_PARCIAL, decisao(r.get(1)));
        assertDecisao("250.00", "230.00", Status.APROVADA_PARCIAL, decisao(r.get(2)));
    }
}
