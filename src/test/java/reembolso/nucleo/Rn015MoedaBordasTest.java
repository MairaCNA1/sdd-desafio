package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.entrada.LeitorDeCambio;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-036 (continuação): bordas da conversão e da recusa em moeda estrangeira (RN-015, AMB-031,
 * AMB-034, AMB-035; RN-009, RN-010, RN-011, RN-012). Separa a recusa <b>antes</b> da conversão
 * ({@code valor_original} nulo) da recusa <b>depois</b> dela (valor em reais). Valores escritos à
 * mão a partir da spec e do {@code exemplos/envelope/cambio.json}.
 */
@Tag("RN-015")
@Tag("AMB-035")
class Rn015MoedaBordasTest {

    private static final TabelaDeCambio REAL = LeitorDeCambio.ler(Path.of("exemplos", "envelope", "cambio.json"));

    private static String despesa(String id, String data, String categoria, String valor, String moeda, boolean nota) {
        return "{\"id\":\"" + id + "\",\"data\":\"" + data + "\",\"categoria\":\"" + categoria + "\",\"valor\":" + valor
                + ",\"tem_nota_fiscal\":" + nota + ",\"fornecedor\":\"F-" + id + "\",\"moeda\":" + moeda + "}";
    }

    private static ResultadoGeral processar(PoliticaDeReembolso politica, TabelaDeCambio tabela, String centro,
            String... despesas) {
        String json = "{\"colaborador\":{\"id\":\"c-1\"" + (centro == null ? "" : ",\"centro_custo\":\"" + centro + "\"")
                + "},\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-13\",\"fim\":\"2026-07-31\"},"
                + "\"despesas\":[" + String.join(",", despesas) + "]}";
        return Processador.de(politica, tabela).processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static ResultadoGeral processar(TabelaDeCambio tabela, String... despesas) {
        return processar(PoliticaDeReembolso.v3(), tabela, null, despesas);
    }

    private static ResultadoDespesa uma(TabelaDeCambio tabela, String despesa) {
        return processar(tabela, despesa).resultados().get(0);
    }

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    private static Codigo codigo(ResultadoDespesa r) {
        return r.motivos().get(0).codigo();
    }

    // ---- Ordem do passo 1 ----------------------------------------------------------------------

    @Test
    @Tag("AMB-034")
    @DisplayName("AMB-034: valor zero vem antes da conversão: 0,00 e 0,004 GBP (sem cotação) são DADOS_INVALIDOS, não COTACAO_INDISPONIVEL")
    void zero_antes_da_conversao() {
        for (String valor : new String[] {"0.00", "0.004", "0"}) {
            ResultadoDespesa r = uma(REAL, despesa("g-1", "2026-07-21", "hospedagem", valor, "\"GBP\"", true));
            assertEquals(Codigo.DADOS_INVALIDOS, codigo(r), valor);
            assertNull(r.valorOriginal(), valor);
            assertEquals("GBP", r.cambio().moeda());
        }
    }

    @Test
    @Tag("RN-010")
    @Tag("AMB-031")
    @DisplayName("RN-010: estorno em moeda sem cotação (−10,00 GBP) é COTACAO_INDISPONIVEL e não entra em total_estornos_ignorados")
    void estorno_sem_cotacao() {
        ResultadoGeral g = processar(REAL, despesa("g-1", "2026-07-21", "hospedagem", "-10.00", "\"GBP\"", true));
        ResultadoDespesa r = g.resultados().get(0);
        assertEquals(Codigo.COTACAO_INDISPONIVEL, codigo(r));
        assertNull(r.valorOriginal());
        assertEquals(n("0.00"), g.totais().totalEstornosIgnorados());
        assertEquals(n("-10.00"), r.cambio().valorNaMoeda());
    }

    @Test
    @Tag("RN-011")
    @DisplayName("RN-011: o segundo arredondamento é metade para cima também no negativo: −10,01 EUR × 5,75 = −57,56")
    void estorno_arredonda_afastando_de_zero() {
        TabelaDeCambio t = TabelaDeCambio.de(Map.of(LocalDate.parse("2026-07-14"), Map.of("EUR", n("5.75"))));
        ResultadoGeral g = processar(t, despesa("e-1", "2026-07-14", "hospedagem", "-10.01", "\"EUR\"", true));
        assertEquals(n("-57.56"), g.resultados().get(0).valorOriginal());
        assertEquals(n("-57.56"), g.totais().totalEstornosIgnorados());
    }

    // ---- Recusa depois da conversão: valores em reais -------------------------------------------

    @Test
    @Tag("RN-008")
    @DisplayName("RN-008: duplicata em EUR: valor_original e recusado em reais (20,00 × 6,01 = 120,20), taxa preenchida")
    void duplicata_em_reais() {
        ResultadoGeral g = processar(REAL,
                despesa("d-1", "2026-07-20", "hospedagem", "20.00", "\"EUR\"", true),
                despesa("d-1b", "2026-07-20", "hospedagem", "20.00", "\"EUR\"", true).replace("F-d-1b", "F-d-1"));
        ResultadoDespesa r = g.resultados().get(1);
        assertEquals(Codigo.DUPLICATA, codigo(r));
        assertEquals(n("120.20"), r.valorOriginal());
        assertEquals(n("120.20"), r.valorRecusado());
        assertEquals(n("0.00"), r.valorAprovado());
        assertEquals(n("6.01"), r.cambio().taxa());
        assertEquals(n("20.00"), r.cambio().valorNaMoeda());
    }

    @Test
    @Tag("RN-007")
    @DisplayName("RN-007: FORA_DA_COMPETENCIA em EUR: valor em reais com a última cotação (55,00 × 6,02 = 331,10)")
    void fora_da_competencia_em_reais() {
        ResultadoDespesa r = uma(REAL, despesa("f-1", "2026-09-01", "hospedagem", "55.00", "\"EUR\"", true));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, codigo(r));
        assertEquals(n("331.10"), r.valorOriginal());
        assertEquals(n("331.10"), r.valorRecusado());
        assertEquals(LocalDate.parse("2026-07-28"), r.cambio().dataCotacao());
    }

    @Test
    @Tag("RN-010")
    @DisplayName("RN-010: estorno em EUR sem nota (−20,00 × 6,01): VALOR_NEGATIVO (antes da nota), original −120,20, recusado 0,00")
    void estorno_sem_nota() {
        ResultadoGeral g = processar(REAL, despesa("s-1", "2026-07-20", "hospedagem", "-20.00", "\"EUR\"", false));
        ResultadoDespesa r = g.resultados().get(0);
        assertEquals(Codigo.VALOR_NEGATIVO, codigo(r));
        assertEquals(n("-120.20"), r.valorOriginal());
        assertEquals(n("0.00"), r.valorRecusado());
        assertEquals(n("-120.20"), g.totais().totalEstornosIgnorados());
    }

    @Test
    @Tag("RN-009")
    @DisplayName("RN-009: categoria fora da política em EUR é recusada depois da conversão: original e recusado em reais (10,00 × 5,93 = 59,30)")
    void categoria_nao_reembolsavel_em_reais() {
        ResultadoDespesa r = uma(REAL, despesa("c-1", "2026-07-14", "coworking", "10.00", "\"EUR\"", true));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, codigo(r));
        assertEquals(n("59.30"), r.valorOriginal());
        assertEquals(n("59.30"), r.valorRecusado());
        assertEquals("EUR", r.cambio().moeda());
    }

    // ---- Limite e nota em reais -----------------------------------------------------------------

    @Test
    @Tag("RN-001")
    @DisplayName("RN-001: 40,00 USD em 20/07 (220,00) em alimentação: limite 60,00 da v3 → 60,00 e 160,00; em CC-COMERCIAL (90,00) → 90,00 e 130,00")
    void limite_em_reais() {
        ResultadoDespesa v3 = uma(REAL, despesa("l-1", "2026-07-20", "alimentacao", "40.00", "\"USD\"", true));
        assertEquals(n("60.00"), v3.valorAprovado());
        assertEquals(n("160.00"), v3.valorRecusado());
        assertEquals(n("220.00"), v3.valorOriginal());
        ResultadoGeral comercial = processar(PoliticaDeReembolsoTest.v4(), REAL, "CC-COMERCIAL",
                despesa("l-1", "2026-07-20", "alimentacao", "40.00", "\"USD\"", true));
        ResultadoDespesa r = comercial.resultados().get(0);
        assertEquals(n("90.00"), r.valorAprovado());
        assertEquals(n("130.00"), r.valorRecusado());
        assertEquals(n("90.00"), r.limiteAplicado());
    }

    @Test
    @Tag("RN-005")
    @DisplayName("RN-005: 14,50 EUR em 15/07 (85,26, abaixo de 100,00) sem nota segue para o limite")
    void sem_nota_abaixo_do_limiar_em_reais() {
        ResultadoDespesa r = uma(REAL, despesa("n-1", "2026-07-15", "alimentacao", "14.50", "\"EUR\"", false));
        assertEquals(n("85.26"), r.valorOriginal());
        assertEquals(n("60.00"), r.valorAprovado());
        assertEquals(n("25.26"), r.valorRecusado());
    }

    // ---- Recusa antes da conversão --------------------------------------------------------------

    @ParameterizedTest(name = "[{index}] valor {0}: valor_na_moeda, taxa e valor_original nulos")
    @ValueSource(strings = {"\"x\"", "null", "true", "[]", "1e5000", "\"\""})
    @Tag("RN-012")
    void valor_nao_lido_em_moeda_estrangeira(String valor) {
        ResultadoDespesa r = uma(REAL, despesa("v-1", "2026-07-14", "alimentacao", valor, "\"EUR\"", true));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r));
        assertNull(r.valorOriginal());
        assertEquals("EUR", r.cambio().moeda());
        assertNull(r.cambio().valorNaMoeda());
        assertNull(r.cambio().taxa());
        assertNull(r.cambio().dataCotacao());
        assertEquals(n("0.00"), r.valorAprovado());
        assertEquals(n("0.00"), r.valorRecusado());
    }

    @Test
    @Tag("RN-012")
    @DisplayName("RN-012: valor ausente em moeda estrangeira também sai com valor_na_moeda e valor_original nulos")
    void valor_ausente() {
        String sem = "{\"id\":\"v-1\",\"data\":\"2026-07-14\",\"categoria\":\"alimentacao\",\"tem_nota_fiscal\":true,\"moeda\":\"EUR\"}";
        ResultadoDespesa r = uma(REAL, sem);
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r));
        assertNull(r.valorOriginal());
        assertNull(r.cambio().valorNaMoeda());
    }

    @Test
    @Tag("RN-012")
    @DisplayName("RN-012: categoria, data e quantidade_diarias inválidas em EUR: DADOS_INVALIDOS com moeda e valor_na_moeda, original nulo")
    void outros_campos_invalidos_em_moeda_estrangeira() {
        String categoriaErrada = "{\"id\":\"a\",\"data\":\"2026-07-14\",\"categoria\":5,\"valor\":22.00,\"tem_nota_fiscal\":true,\"moeda\":\"EUR\"}";
        String dataErrada = "{\"id\":\"b\",\"data\":\"2026-02-30\",\"categoria\":\"hospedagem\",\"valor\":22.00,\"tem_nota_fiscal\":true,\"moeda\":\"EUR\"}";
        String diariasErradas = "{\"id\":\"c\",\"data\":\"2026-07-14\",\"categoria\":\"hospedagem\",\"valor\":22.00,"
                + "\"tem_nota_fiscal\":true,\"quantidade_diarias\":2.5,\"moeda\":\"EUR\"}";
        for (String d : new String[] {categoriaErrada, dataErrada, diariasErradas}) {
            ResultadoDespesa r = uma(REAL, d);
            assertEquals(Codigo.DADOS_INVALIDOS, codigo(r), d);
            assertNull(r.valorOriginal(), d);
            assertEquals("EUR", r.cambio().moeda(), d);
            assertEquals(n("22.00"), r.cambio().valorNaMoeda(), d);
            assertNull(r.cambio().taxa(), d);
        }
    }

    @Test
    @Tag("AMB-029")
    @DisplayName("AMB-029: moeda inválida junto com outro campo inválido: sem campos de câmbio e original do valor lido")
    void moeda_invalida_com_outro_campo_invalido() {
        String d = "{\"id\":\"a\",\"data\":\"2026-02-30\",\"categoria\":\"hospedagem\",\"valor\":22.00,\"tem_nota_fiscal\":true,\"moeda\":\"EURO\"}";
        ResultadoDespesa r = uma(REAL, d);
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r));
        assertNull(r.cambio());
        assertEquals(n("22.00"), r.valorOriginal());
    }

    @Test
    @Tag("AMB-035")
    @DisplayName("AMB-035: despesa convertida e aprovada guarda o câmbio completo no resultado")
    void aprovada_guarda_o_cambio() {
        ResultadoDespesa r = uma(REAL, despesa("a-1", "2026-07-14", "hospedagem", "22.00", "\"EUR\"", true));
        assertNotNull(r.cambio().taxa());
        assertEquals(n("5.93"), r.cambio().taxa());
    }
}
