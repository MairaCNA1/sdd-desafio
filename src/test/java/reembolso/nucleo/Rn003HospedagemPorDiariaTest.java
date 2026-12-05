package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-009: parte "validação" da RN-003 — {@code quantidade_diarias} só é lida e validada em
 * hospedagem. A parte "limite por diária" vem na T-019.
 */
@Tag("RN-003")
@Tag("AMB-004")
class Rn003HospedagemPorDiariaTest {

    private static ResultadoDaValidacao validaHospedagem(Bruto quantidade) {
        return ValidacaoDeCampos.validar(
                umaDespesa().categoria("hospedagem").quantidadeDiarias(quantidade).build());
    }

    private static Despesa valida(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Valida.class, r).despesa();
    }

    private static Motivo invalida(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Invalida.class, r).motivo();
    }

    // ---- Em hospedagem ----------------------------------------------------------------------

    @Test
    @DisplayName("RN-003: quantidade_diarias ausente em hospedagem vale 1 diária (d-010: nunca lida da descrição)")
    void rn003_ausente_vale_uma_diaria() {
        Despesa d = valida(ValidacaoDeCampos.validar(umaDespesa().categoria("hospedagem")
                .descricao(texto("Hotel Rio - 2 diarias")).valor(numero("480.00")).build()));
        assertEquals(BigInteger.ONE, d.quantidadeDiarias());
        assertEquals("Hotel Rio - 2 diarias", d.descricao());
    }

    @ParameterizedTest(name = "quantidade_diarias {0} em hospedagem vale")
    @DisplayName("RN-003: inteiro positivo escrito como inteiro vale")
    @ValueSource(strings = {"1", "2", "3", "10", "1000000000000000000000"})
    void rn003_inteiro_positivo_vale(String escrito) {
        Despesa d = valida(validaHospedagem(numero(escrito)));
        assertEquals(new BigInteger(escrito), d.quantidadeDiarias());
    }

    static Stream<Arguments> quantidadesInvalidas() {
        return Stream.of(
                Arguments.of("0", numero("0")),
                Arguments.of("-1", numero("-1")),
                Arguments.of("-3", numero("-3")),
                Arguments.of("1.5", numero("1.5")),
                Arguments.of("2.0 (parte decimal)", numero("2.0")),
                Arguments.of("2e0 (expoente)", numero("2e0")),
                Arguments.of("2E0 (expoente)", numero("2E0")),
                Arguments.of("1E2 (expoente)", numero("1E2")),
                Arguments.of("0.0", numero("0.0")),
                Arguments.of("\"2\" (texto)", texto("2")),
                Arguments.of("true (booleano)", bool(true)),
                Arguments.of("false (booleano)", bool(false)),
                Arguments.of("null", Bruto.NULO),
                Arguments.of("objeto ou lista", Bruto.OUTRO));
    }

    @ParameterizedTest(name = "quantidade_diarias {0} em hospedagem → DADOS_INVALIDOS")
    @DisplayName("RN-003/RN-012: quantidade inválida em hospedagem recusa a despesa por dados inválidos")
    @MethodSource("quantidadesInvalidas")
    @Tag("RN-012")
    @Tag("AMB-021")
    @Tag("PD-3")
    void rn003_quantidade_invalida_em_hospedagem(String rotulo, Bruto quantidade) {
        Motivo m = invalida(validaHospedagem(quantidade));
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("quantidade_diarias"), m.descricao());
        assertTrue(m.descricao().contains("posição 1"), m.descricao());
    }

    @ParameterizedTest(name = "categoria \"{0}\" é hospedagem")
    @DisplayName("RN-003: a categoria é comparada sem diferença de caixa antes de decidir se lê quantidade_diarias")
    @ValueSource(strings = {"hospedagem", "HOSPEDAGEM", "Hospedagem", "hOsPeDaGeM"})
    void rn003_categoria_hospedagem_sem_diferenca_de_caixa(String categoria) {
        ResultadoDaValidacao r = ValidacaoDeCampos.validar(
                umaDespesa().categoria(categoria).quantidadeDiarias(numero("2.0")).build());
        assertEquals(Codigo.DADOS_INVALIDOS, invalida(r).codigo());
        Despesa ok = valida(ValidacaoDeCampos.validar(
                umaDespesa().categoria(categoria).quantidadeDiarias(numero("2")).build()));
        assertEquals("hospedagem", ok.categoria());
        assertEquals(BigInteger.TWO, ok.quantidadeDiarias());
    }

    @ParameterizedTest(name = "JSON com quantidade_diarias {0} em hospedagem → {1}")
    @DisplayName("RN-003/PD-3: de ponta a ponta com o leitor real, 2 vale e 2.0/2e0 invalidam a despesa")
    @CsvSource({
        "2, true",
        "2.0, false",
        "2e0, false",
        "2E0, false",
        "0, false",
        "-1, false",
        "1.5, false",
        "null, false",
        "\"2\", false"
    })
    @Tag("RN-012")
    @Tag("PD-3")
    void rn003_lido_do_json_pelo_leitor_real(String escrito, boolean valida) {
        String json = "{\"despesas\":[{\"id\":\"d-010\",\"data\":\"2026-07-14\",\"categoria\":\"hospedagem\","
                + "\"valor\":480.00,\"tem_nota_fiscal\":true,\"quantidade_diarias\":" + escrito + "}]}";
        DespesaBruta bruta = LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8))
                .despesas().orElseThrow().get(0);
        ResultadoDaValidacao r = ValidacaoDeCampos.validar(bruta);
        if (valida) {
            assertEquals(BigInteger.TWO, valida(r).quantidadeDiarias());
        } else {
            assertEquals(Codigo.DADOS_INVALIDOS, invalida(r).codigo());
        }
    }

    @ParameterizedTest(name = "JSON de alimentação com quantidade_diarias {0} → ignorada")
    @DisplayName("RN-003 (D-002, conf. 1): de ponta a ponta com o leitor real, em alimentação 5, 2.0 e null são ignorados")
    @ValueSource(strings = {"5", "2.0", "null", "\"x\""})
    @Tag("AMB-021")
    void rn003_alimentacao_lida_do_json_ignora_o_campo(String escrito) {
        String json = "{\"despesas\":[{\"id\":\"d-014\",\"data\":\"2026-07-31\",\"categoria\":\"ALIMENTACAO\","
                + "\"valor\":61.00,\"tem_nota_fiscal\":true,\"quantidade_diarias\":" + escrito + "}]}";
        DespesaBruta bruta = LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8))
                .despesas().orElseThrow().get(0);
        assertEquals(BigInteger.ONE, valida(ValidacaoDeCampos.validar(bruta)).quantidadeDiarias());
    }

    // ---- Fora de hospedagem: ignorada --------------------------------------------------------

    static Stream<Arguments> valoresQualquer() {
        return Stream.of(
                Arguments.of("5", numero("5")),
                Arguments.of("2.0", numero("2.0")),
                Arguments.of("2e0", numero("2e0")),
                Arguments.of("null", Bruto.NULO),
                Arguments.of("0", numero("0")),
                Arguments.of("-3", numero("-3")),
                Arguments.of("1.5", numero("1.5")),
                Arguments.of("\"x\"", texto("x")),
                Arguments.of("true", bool(true)),
                Arguments.of("objeto ou lista", Bruto.OUTRO));
    }

    @ParameterizedTest(name = "alimentação com quantidade_diarias {0} → ignorada")
    @DisplayName("RN-003 (D-002, conf. 1): em alimentação, quantidade_diarias é ignorada, inclusive null e 2.0")
    @MethodSource("valoresQualquer")
    @Tag("AMB-021")
    void rn003_em_alimentacao_e_ignorada(String rotulo, Bruto quantidade) {
        Despesa d = valida(ValidacaoDeCampos.validar(umaDespesa()
                .categoria("alimentacao").quantidadeDiarias(quantidade).build()));
        assertEquals("alimentacao", d.categoria());
        assertEquals(BigInteger.ONE, d.quantidadeDiarias(), "ignorada: não vira o valor informado");
    }

    @ParameterizedTest(name = "categoria \"{0}\" com quantidade_diarias 2.0 → ignorada")
    @DisplayName("RN-003: transporte, categorias fora da política e variações de escrita da hospedagem ignoram o campo")
    @ValueSource(strings = {
        "transporte_urbano", "TRANSPORTE_URBANO", "coworking", "alimentação",
        "hospedagem ",  // espaço no fim: não é "hospedagem" (RN-009), logo o campo não é conferido
        "hospedagens", ""})
    void rn003_em_outras_categorias_e_ignorada(String categoria) {
        Despesa d = valida(ValidacaoDeCampos.validar(umaDespesa()
                .categoria(categoria).quantidadeDiarias(numero("2.0")).build()));
        assertEquals(BigInteger.ONE, d.quantidadeDiarias());
    }

    @Test
    @DisplayName("RN-003: d-014 (alimentação) com quantidade_diarias 5 segue com o saldo normal (campo ignorado)")
    void rn003_d014_com_quantidade_5_e_ignorada() {
        Despesa d = valida(ValidacaoDeCampos.validar(umaDespesa().id(texto("d-014"))
                .categoria("ALIMENTACAO").valor(numero("61.00")).quantidadeDiarias(numero("5")).build()));
        assertEquals("alimentacao", d.categoria());
        assertEquals(BigInteger.ONE, d.quantidadeDiarias());
    }
}
