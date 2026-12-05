package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * T-004: arredondamento a duas casas, metade para cima, empate negativo afastando do zero.
 * T-011 (parte zero): o valor que arredonda para zero é recusado como dados inválidos.
 */
@Tag("RN-011")
class Rn011ArredondamentoTest {

    private static void confere(String entrada, String esperado) {
        BigDecimal atual = Dinheiro.arredondar(new BigDecimal(entrada));
        assertEquals(0, new BigDecimal(esperado).compareTo(atual),
                entrada + " deveria virar " + esperado + " mas virou " + atual);
        assertEquals(2, atual.scale(), "escala deve ser 2 para " + entrada + ": " + atual);
    }

    @ParameterizedTest(name = "RN-011: {0} -> {1}")
    @DisplayName("RN-011: casos positivos da spec (d-011, fronteiras de 33,335, 0,005 e 100,00)")
    @CsvSource({
        "33.333, 33.33",
        "33.334, 33.33",
        "33.335, 33.34",
        "33.336, 33.34",
        "33.3349, 33.33",
        "0.005, 0.01",
        "0.004, 0.00",
        "100.004, 100.00",
        "100.005, 100.01",
        "72.50, 72.50",
        "100.01, 100.01"
    })
    @Tag("AMB-014")
    void rn011_positivos(String entrada, String esperado) {
        confere(entrada, esperado);
    }

    @ParameterizedTest(name = "RN-011: {0} -> {1}")
    @DisplayName("RN-011: negativos preservam o sinal; empate se afasta do zero (PD-6)")
    @CsvSource({
        "-0.005, -0.01",
        "-45.005, -45.01",
        "-33.335, -33.34",
        "-33.334, -33.33",
        "-33.336, -33.34",
        "-0.004, 0.00",
        "-0.0049, 0.00",
        "-45.00, -45.00"
    })
    @Tag("AMB-014")
    void rn011_negativos(String entrada, String esperado) {
        confere(entrada, esperado);
    }

    @ParameterizedTest(name = "RN-011: {0} -> {1}")
    @DisplayName("RN-011: escala de saída é sempre 2, qualquer que seja a escala da entrada")
    @CsvSource({
        "60, 60.00",
        "60.0, 60.00",
        "60.00, 60.00",
        "60.000, 60.00",
        "6E+1, 60.00",
        "1E+2, 100.00",
        "0, 0.00",
        "100, 100.00"
    })
    void rn011_escala_sempre_2(String entrada, String esperado) {
        confere(entrada, esperado);
    }

    @Test
    @DisplayName("RN-011: sem double — 2,675 sobe para 2,68 (com double daria 2,67)")
    @Tag("AMB-014")
    void rn011_decimal_exato_sem_double() {
        confere("2.675", "2.68");
        confere("1.005", "1.01");
        confere("0.145", "0.15");
    }

    @Test
    @DisplayName("RN-011: valor que arredonda para zero fica 0,00; a recusa é de outra task")
    void rn011_arredondar_para_zero_nao_e_validado_aqui() {
        BigDecimal positivo = Dinheiro.arredondar(new BigDecimal("0.004"));
        BigDecimal negativo = Dinheiro.arredondar(new BigDecimal("-0.004"));
        assertEquals(0, positivo.signum());
        assertEquals(0, negativo.signum());
        assertEquals("0.00", positivo.toPlainString());
        assertEquals("0.00", negativo.toPlainString(), "BigDecimal não tem zero negativo");
    }

    @Test
    @DisplayName("RN-011: o sinal nunca é trocado e o arredondamento é idempotente")
    void rn011_sinal_preservado_e_idempotente() {
        BigDecimal neg = Dinheiro.arredondar(new BigDecimal("-12.345"));
        assertTrue(neg.signum() < 0);
        assertEquals(neg, Dinheiro.arredondar(neg));
        BigDecimal pos = Dinheiro.arredondar(new BigDecimal("12.345"));
        assertTrue(pos.signum() > 0);
        assertEquals(pos, Dinheiro.arredondar(pos));
    }

    @Test
    @DisplayName("RN-011: a entrada não é alterada e a escala constante é 2")
    void rn011_entrada_intacta_e_escala_constante() {
        BigDecimal entrada = new BigDecimal("33.335");
        Dinheiro.arredondar(entrada);
        assertEquals(new BigDecimal("33.335"), entrada);
        assertEquals(2, Dinheiro.ESCALA);
    }

    // ---- T-011: parte "zero depois de arredondado" (passo 1c; D-002, confirmação 4) -----------

    private static ResultadoDaValidacao passo1c(String valorEscrito) {
        ResultadoDaValidacao campos = ValidacaoDeCampos.validar(
                DespesaBrutaDeTeste.umaDespesa().valor(DespesaBrutaDeTeste.numero(valorEscrito)).build());
        Despesa despesa = assertInstanceOf(ResultadoDaValidacao.Valida.class, campos).despesa();
        return ValidacaoDoValor.validar(despesa);
    }

    @ParameterizedTest(name = "valor {0} vira 0,00 → DADOS_INVALIDOS")
    @DisplayName("RN-011/RN-012: valor que arredonda para zero é recusado por DADOS_INVALIDOS (0,00, 0,004, −0,004)")
    @ValueSource(strings = {"0", "0.00", "0.004", "-0.004", "0.0049", "-0.0049", "0E+5", "1E-3", "-1E-1000", "0.000"})
    @Tag("RN-012")
    @Tag("AMB-014")
    void rn011_zero_depois_de_arredondar_e_dados_invalidos(String escrito) {
        Motivo m = assertInstanceOf(ResultadoDaValidacao.Invalida.class, passo1c(escrito)).motivo();
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("posição 1") && m.descricao().contains("valor"), m.descricao());
    }

    @ParameterizedTest(name = "valor {0} → segue com {1}")
    @DisplayName("RN-011/RN-012: valor que não vira zero segue com o valor arredondado (0,005, −0,005, 33,335)")
    @CsvSource({
        "0.005, 0.01",
        "-0.005, -0.01",
        "0.01, 0.01",
        "-0.01, -0.01",
        "33.335, 33.34",
        "100.005, 100.01",
        "72.50, 72.50",
        "-45.00, -45.00",
        "-45.005, -45.01"
    })
    @Tag("RN-012")
    void rn011_valor_nao_zero_segue_arredondado(String escrito, String esperado) {
        Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, passo1c(escrito)).despesa();
        assertEquals(0, new BigDecimal(esperado).compareTo(d.valor()), d.valor().toPlainString());
        assertEquals(2, d.valor().scale());
    }

    @Test
    @DisplayName("RN-011: valor nulo é rejeitado")
    void rn011_nulo_e_rejeitado() {
        assertThrows(NullPointerException.class, () -> Dinheiro.arredondar(null));
    }
}
