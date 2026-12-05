package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * RN-004. T-019: reembolso parcial por limite, na hospedagem (despesa a despesa). T-020: parcial pelo saldo
 * diário de alimentação. A parte do saldo de transporte entra neste mesmo teste na T-021.
 */
@Tag("RN-004")
@Tag("AMB-003")
class Rn004ReembolsoParcialTest {

    private static final Politica POLITICA = Politica.v3();

    private static DespesaBrutaDeTeste hospedagem(String valor) {
        return umaDespesa().id(texto("d-010")).data(texto("2026-07-14")).categoria("hospedagem")
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static Decisao decidir(DespesaBrutaDeTeste bruta) {
        return ReembolsoDeHospedagem.aplicar(ElegivelDeTeste.de(bruta), POLITICA);
    }

    private static void assertDinheiro(String esperado, BigDecimal obtido) {
        assertEquals(new BigDecimal(esperado), obtido, "valor " + obtido);
    }

    @Test
    @DisplayName("RN-004: d-010 (480,00, uma diária) → aprovado 250,00, recusado 230,00, aprovada_parcial, LIMITE_EXCEDIDO")
    void rn004_d010_parcial() {
        Decisao d = decidir(hospedagem("480.00"));
        assertDinheiro("250.00", d.valorAprovado());
        assertDinheiro("230.00", d.valorRecusado());
        assertDinheiro("250.00", d.limiteAplicado());
        assertEquals(Status.APROVADA_PARCIAL, d.status());
        assertEquals(Codigo.LIMITE_EXCEDIDO, d.motivo().orElseThrow().codigo());
        assertTrue(d.motivo().orElseThrow().descricao().contains("480.00"), d.motivo().orElseThrow().descricao());
    }

    @Test
    @DisplayName("RN-004: o excedente é recusado, não a despesa inteira (AMB-003): aprovado maior que zero")
    void rn004_nao_recusa_a_despesa_inteira() {
        Decisao d = decidir(hospedagem("251.00"));
        assertDinheiro("250.00", d.valorAprovado());
        assertDinheiro("1.00", d.valorRecusado());
        assertEquals(Status.APROVADA_PARCIAL, d.status());
    }

    @Test
    @DisplayName("RN-004: exatamente no limite (250,00) é integral, sem motivo; 250,01 recusa 0,01")
    void rn004_fronteira_do_limite() {
        Decisao no = decidir(hospedagem("250.00"));
        assertDinheiro("250.00", no.valorAprovado());
        assertDinheiro("0.00", no.valorRecusado());
        assertEquals(Status.APROVADA_INTEGRAL, no.status());
        assertEquals(Optional.empty(), no.motivo());

        Decisao acima = decidir(hospedagem("250.01"));
        assertDinheiro("250.00", acima.valorAprovado());
        assertDinheiro("0.01", acima.valorRecusado());
        assertEquals(Status.APROVADA_PARCIAL, acima.status());
    }

    @ParameterizedTest(name = "valor {0}: aprovado {1}, recusado {2}")
    @DisplayName("RN-004: aprovado + recusado = valor original em toda despesa de valor positivo")
    @CsvSource({
        "0.01,0.01,0.00", "100.00,100.00,0.00", "249.99,249.99,0.00", "250.00,250.00,0.00",
        "250.004,250.00,0.00", "250.005,250.00,0.01", "480.00,250.00,230.00", "10000.00,250.00,9750.00"})
    void rn004_soma_fecha(String valor, String aprovado, String recusado) {
        Decisao d = decidir(hospedagem(valor));
        assertDinheiro(aprovado, d.valorAprovado());
        assertDinheiro(recusado, d.valorRecusado());
        assertEquals(0, d.despesa().valor().compareTo(d.valorAprovado().add(d.valorRecusado())));
    }

    // ---- T-020: parcial pelo saldo diário de alimentação -------------------------------------

    private static DespesaBrutaDeTeste alimentacao(int posicao, String id, String valor) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto("2026-07-03")).categoria("alimentacao")
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static Decisao decisaoDe(Desfecho d) {
        return org.junit.jupiter.api.Assertions.assertInstanceOf(Desfecho.Decidida.class, d).decisao();
    }

    @Test
    @DisplayName("RN-004: d-014 (61,00) → aprovado 60,00, recusado 1,00, aprovada_parcial, LIMITE_EXCEDIDO")
    void rn004_d014_parcial_na_alimentacao() {
        Decisao d = decisaoDe(ElegivelDeTeste.desfechos(
                alimentacao(1, "d-014", "61.00").data(texto("2026-07-31")).categoria("ALIMENTACAO")).get(0));
        assertDinheiro("60.00", d.valorAprovado());
        assertDinheiro("1.00", d.valorRecusado());
        assertEquals(Status.APROVADA_PARCIAL, d.status());
        assertEquals(Codigo.LIMITE_EXCEDIDO, d.motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-004: d-002 com aprovado 0,00 por saldo esgotado tem status recusada e motivo SALDO_DIARIO_ESGOTADO")
    void rn004_d002_saldo_esgotado_e_recusada() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(
                alimentacao(1, "d-001", "72.50"), alimentacao(2, "d-002", "38.00"));
        Decisao d002 = decisaoDe(r.get(1));
        assertDinheiro("0.00", d002.valorAprovado());
        assertDinheiro("38.00", d002.valorRecusado());
        assertEquals(Status.RECUSADA, d002.status());
        assertEquals(Codigo.SALDO_DIARIO_ESGOTADO, d002.motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-004: aprovado + recusado = valor original em toda despesa decidida de alimentação e hospedagem")
    void rn004_soma_fecha_na_passagem_c() {
        DespesaBrutaDeTeste hotel = umaDespesa().posicao(4).id(texto("h")).data(texto("2026-07-03"))
                .categoria("hospedagem").valor(numero("480.00")).temNotaFiscal(bool(true));
        List<Desfecho> r = ElegivelDeTeste.desfechos(alimentacao(1, "a", "72.50"), alimentacao(2, "b", "38.00"),
                alimentacao(3, "c", "0.01"), hotel);
        for (Desfecho desfecho : r) {
            Decisao d = decisaoDe(desfecho);
            assertEquals(0, d.despesa().valor().compareTo(d.valorAprovado().add(d.valorRecusado())));
        }
    }

    @Test
    @DisplayName("RN-004: o status é derivado do aprovado: integral, parcial, recusada")
    void rn004_status_derivado() {
        Despesa despesa = ElegivelDeTeste.de(hospedagem("100.00"));
        BigDecimal limite = new BigDecimal("250.00");
        assertEquals(Status.APROVADA_INTEGRAL,
                new Decisao(despesa, limite, new BigDecimal("100.00"), Optional.empty()).status());
        Motivo m = new Motivo(Codigo.LIMITE_EXCEDIDO, "x");
        assertEquals(Status.APROVADA_PARCIAL,
                new Decisao(despesa, limite, new BigDecimal("40.00"), Optional.of(m)).status());
        assertEquals(Status.RECUSADA,
                new Decisao(despesa, limite, new BigDecimal("0.00"), Optional.of(m)).status());
    }

    @Test
    @DisplayName("RN-004: uma decisão incoerente é recusada na construção (aprovado fora de 0..valor, motivo sem sentido)")
    void rn004_decisao_incoerente() {
        Despesa despesa = ElegivelDeTeste.de(hospedagem("100.00"));
        BigDecimal limite = new BigDecimal("250.00");
        Motivo m = new Motivo(Codigo.LIMITE_EXCEDIDO, "x");
        assertThrows(IllegalArgumentException.class,
                () -> new Decisao(despesa, limite, new BigDecimal("100.01"), Optional.empty()));
        assertThrows(IllegalArgumentException.class,
                () -> new Decisao(despesa, limite, new BigDecimal("-0.01"), Optional.of(m)));
        assertThrows(IllegalArgumentException.class,
                () -> new Decisao(despesa, limite, new BigDecimal("100.00"), Optional.of(m)));
        assertThrows(IllegalArgumentException.class,
                () -> new Decisao(despesa, limite, new BigDecimal("50.00"), Optional.empty()));
    }

    @Test
    @Tag("AMB-017")
    @DisplayName("RN-004: cada hospedagem é limitada sozinha: duas do mesmo dia não dividem saldo")
    void rn004_sem_saldo_compartilhado() {
        Decisao a = decidir(hospedagem("250.00"));
        Decisao b = decidir(hospedagem("250.00").id(texto("d-011")));
        assertEquals(Status.APROVADA_INTEGRAL, a.status());
        assertEquals(Status.APROVADA_INTEGRAL, b.status());

        // 250,00 e 480,00 no mesmo dia: a segunda não é afetada pela primeira.
        Decisao primeira = decidir(hospedagem("250.00"));
        Decisao segunda = decidir(hospedagem("480.00").id(texto("d-012")));
        assertEquals(Status.APROVADA_INTEGRAL, primeira.status());
        assertDinheiro("250.00", segunda.valorAprovado());
        assertDinheiro("230.00", segunda.valorRecusado());
    }
}
