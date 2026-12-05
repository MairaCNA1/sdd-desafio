package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** T-002: valores da política v3 e cálculo do limite efetivo (spec 1.2, RN-001/002/003/005/006). */
class PoliticaTest {

    private final Politica politica = Politica.v3();

    private static void igual(String esperado, BigDecimal atual) {
        assertEquals(0, new BigDecimal(esperado).compareTo(atual), "esperado " + esperado + " mas foi " + atual);
        assertEquals(2, atual.scale(), "valor monetário deve estar em escala 2: " + atual);
    }

    @Test
    @Tag("RN-001")
    @DisplayName("RN-001: alimentação 60,00 por dia; 90,00 em viagem")
    void rn001_alimentacao_60_e_90_em_viagem() {
        igual("60.00", politica.limiteAlimentacao());
        igual("60.00", politica.limiteAlimentacao(false));
        igual("90.00", politica.limiteAlimentacao(true));
    }

    @Test
    @Tag("RN-002")
    @DisplayName("RN-002: transporte urbano 80,00 por dia; 120,00 em viagem")
    void rn002_transporte_80_e_120_em_viagem() {
        igual("80.00", politica.limiteTransporte());
        igual("80.00", politica.limiteTransporte(false));
        igual("120.00", politica.limiteTransporte(true));
    }

    @Test
    @Tag("RN-003")
    @Tag("RN-006")
    @DisplayName("RN-003/RN-006: hospedagem 250,00 por diária; 375,00 em viagem")
    void rn003_hospedagem_250_e_375_em_viagem() {
        igual("250.00", politica.limiteHospedagemPorDiaria());
        igual("250.00", politica.limiteHospedagem(false, BigInteger.ONE));
        igual("375.00", politica.limiteHospedagem(true, BigInteger.ONE));
    }

    @ParameterizedTest(name = "RN-003: {0} diária(s), viagem={1} -> {2}")
    @Tag("RN-003")
    @Tag("RN-006")
    @CsvSource({
        "1, false, 250.00",
        "2, false, 500.00",
        "3, false, 750.00",
        "1, true, 375.00",
        "2, true, 750.00",
        "10, true, 3750.00"
    })
    void rn003_hospedagem_multiplica_pela_quantidade_de_diarias(
            String diarias, boolean emViagem, String esperado) {
        igual(esperado, politica.limiteHospedagem(emViagem, new BigInteger(diarias)));
    }

    @Test
    @Tag("RN-003")
    @DisplayName("RN-003: quantidade de diárias sem teto (inteiro de qualquer tamanho)")
    void rn003_quantidade_de_diarias_sem_teto() {
        igual("250000000000000000000000.00",
                politica.limiteHospedagem(false, new BigInteger("1000000000000000000000")));
    }

    @Test
    @Tag("RN-003")
    @DisplayName("RN-003: quantidade zero ou negativa não é aceita pelo cálculo")
    void rn003_quantidade_nao_positiva_e_rejeitada() {
        assertThrows(IllegalArgumentException.class, () -> politica.limiteHospedagem(false, BigInteger.ZERO));
        assertThrows(IllegalArgumentException.class, () -> politica.limiteHospedagem(false, BigInteger.valueOf(-1)));
    }

    @Test
    @Tag("RN-006")
    @DisplayName("RN-006: fator de viagem 1,50 resultando em 90,00, 120,00 e 375,00")
    void rn006_fator_de_viagem_1_50() {
        igual("1.50", politica.fatorViagem());
        igual("90.00", politica.limiteAlimentacao(true));
        igual("120.00", politica.limiteTransporte(true));
        igual("375.00", politica.limiteHospedagem(true, BigInteger.ONE));
    }

    @Test
    @Tag("RN-005")
    @DisplayName("RN-005: limiar 100,00 e comparação estritamente maior")
    void rn005_limiar_100_estritamente_maior() {
        igual("100.00", politica.limiarNotaFiscal());
        assertFalse(politica.exigeNotaFiscal(new BigDecimal("99.99")));
        assertFalse(politica.exigeNotaFiscal(new BigDecimal("100.00")), "100,00 não exige nota");
        assertTrue(politica.exigeNotaFiscal(new BigDecimal("100.01")), "100,01 exige nota");
    }

    @Test
    @Tag("RN-005")
    @DisplayName("RN-005: comparação por compareTo ignora a escala (100, 100.0, 100.00)")
    void rn005_comparacao_ignora_a_escala() {
        assertFalse(politica.exigeNotaFiscal(new BigDecimal("100")));
        assertFalse(politica.exigeNotaFiscal(new BigDecimal("100.0")));
        assertFalse(politica.exigeNotaFiscal(new BigDecimal("1E+2")));
        assertTrue(politica.exigeNotaFiscal(new BigDecimal("101")));
    }

    @Test
    @DisplayName("Política: imutável, com igualdade por valor e valores inválidos rejeitados")
    void politica_e_imutavel_e_valida_parametros() {
        assertEquals(Politica.v3(), politica);
        assertThrows(NullPointerException.class, () -> new Politica(null,
                new BigDecimal("80"), new BigDecimal("250"), new BigDecimal("1.5"), new BigDecimal("100")));
        assertThrows(IllegalArgumentException.class, () -> new Politica(new BigDecimal("0"),
                new BigDecimal("80"), new BigDecimal("250"), new BigDecimal("1.5"), new BigDecimal("100")));
        assertThrows(IllegalArgumentException.class, () -> new Politica(new BigDecimal("60"),
                new BigDecimal("80"), new BigDecimal("250"), new BigDecimal("-1.5"), new BigDecimal("100")));
    }

    @Test
    @DisplayName("Política injetável: outra instância muda os limites sem tocar no código")
    void politica_e_injetavel() {
        Politica outra = new Politica(new BigDecimal("70"), new BigDecimal("80"),
                new BigDecimal("250"), new BigDecimal("1.5"), new BigDecimal("100"));
        igual("70.00", outra.limiteAlimentacao(false));
        igual("105.00", outra.limiteAlimentacao(true));
    }
}
