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
 * T-036: campo {@code moeda} e conversão no passo 1 (RN-015, AMB-029 a AMB-035; RN-005, RN-008,
 * RN-010, RN-011, RN-012). De ponta a ponta no núcleo ({@link Processador}) com a entrada lida pelo
 * leitor real e, quando não se diz o contrário, as cotações do {@code exemplos/envelope/cambio.json}.
 * Valores esperados escritos à mão a partir da spec.
 */
@Tag("RN-015")
class Rn015MoedaEConversaoTest {

    private static final TabelaDeCambio REAL = LeitorDeCambio.ler(Path.of("exemplos", "envelope", "cambio.json"));

    /** Despesa em JSON; {@code moeda} é o texto JSON do campo ou {@code null} para omitir a chave. */
    private static String d(String id, String data, String categoria, String valor, String moeda, boolean nota) {
        return "{\"id\":\"" + id + "\",\"data\":\"" + data + "\",\"categoria\":\"" + categoria + "\",\"valor\":" + valor
                + ",\"tem_nota_fiscal\":" + nota + ",\"fornecedor\":\"F-" + id + "\""
                + (moeda == null ? "" : ",\"moeda\":" + moeda) + "}";
    }

    private static ResultadoGeral processar(TabelaDeCambio tabela, String... despesas) {
        String json = "{\"colaborador\":{\"id\":\"c-1\"},"
                + "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-13\",\"fim\":\"2026-07-31\"},"
                + "\"despesas\":[" + String.join(",", despesas) + "]}";
        return Processador.de(PoliticaDeReembolso.v3(), tabela)
                .processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static ResultadoDespesa uma(TabelaDeCambio tabela, String despesa) {
        return processar(tabela, despesa).resultados().get(0);
    }

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    private static TabelaDeCambio taxa(String data, String moeda, String taxa) {
        return TabelaDeCambio.de(Map.of(LocalDate.parse(data), Map.of(moeda, n(taxa))));
    }

    // ---- BRL ----------------------------------------------------------------------------------

    @ParameterizedTest(name = "[{index}] moeda {0}: igual à versão 1.4, sem campo de câmbio")
    @ValueSource(strings = {"null", "\"BRL\"", "\"brl\"", "\"Brl\""})
    @DisplayName("RN-015: sem moeda, BRL e brl não convertem e não trazem campos de câmbio")
    void brl(String moeda) {
        ResultadoDespesa r = uma(TabelaDeCambio.vazia(),
                d("a-1", "2026-07-14", "alimentacao", "60.00", moeda.equals("null") ? null : moeda, true));
        assertEquals(Status.APROVADA_INTEGRAL, r.status());
        assertEquals(n("60.00"), r.valorOriginal());
        assertEquals(n("60.00"), r.valorAprovado());
        assertNull(r.cambio());
    }

    // ---- Conversão ----------------------------------------------------------------------------

    @Test
    @DisplayName("RN-015: 22,00 EUR em 14/07 (5,93) = 130,46; taxa, data da cotação e valor na moeda saem no câmbio")
    void eur_14_07() {
        ResultadoDespesa r = uma(REAL, d("e-1", "2026-07-14", "hospedagem", "22.00", "\"EUR\"", true));
        assertEquals(n("130.46"), r.valorOriginal());
        assertEquals(n("130.46"), r.valorAprovado());
        assertEquals(Status.APROVADA_INTEGRAL, r.status());
        Cambio c = r.cambio();
        assertEquals("EUR", c.moeda());
        assertEquals(n("22.00"), c.valorNaMoeda());
        assertEquals(n("5.93"), c.taxa());
        assertEquals(LocalDate.parse("2026-07-14"), c.dataCotacao());
    }

    @Test
    @Tag("AMB-033")
    @DisplayName("RN-015: 14,50 EUR em 15/07 (5,88) = 85,26 exato; 40,00 USD em 20/07 (5,50) = 220,00; 12,00 USD em 21/07 = 65,76")
    void conversoes_exatas() {
        assertEquals(n("85.26"), uma(REAL, d("e-1", "2026-07-15", "hospedagem", "14.50", "\"EUR\"", true)).valorOriginal());
        assertEquals(n("220.00"), uma(REAL, d("e-2", "2026-07-20", "hospedagem", "40.00", "\"USD\"", true)).valorOriginal());
        assertEquals(n("65.76"), uma(REAL, d("e-3", "2026-07-21", "hospedagem", "12.00", "\"USD\"", true)).valorOriginal());
    }

    @Test
    @Tag("AMB-030")
    @DisplayName("AMB-030: 30,00 EUR em 18/07 (sábado) usa a cotação de 17/07 (5,96): 178,80")
    void sabado_usa_a_anterior() {
        ResultadoDespesa r = uma(REAL, d("e-1", "2026-07-18", "hospedagem", "30.00", "\"EUR\"", true));
        assertEquals(n("178.80"), r.valorOriginal());
        assertEquals(LocalDate.parse("2026-07-17"), r.cambio().dataCotacao());
        assertEquals(n("5.96"), r.cambio().taxa());
    }

    @Test
    @Tag("AMB-030")
    @DisplayName("AMB-030: 31/07, depois da última cotação, usa a de 28/07 (USD 5,51)")
    void depois_da_ultima() {
        ResultadoDespesa r = uma(REAL, d("e-1", "2026-07-31", "hospedagem", "10.00", "\"USD\"", true));
        assertEquals(n("55.10"), r.valorOriginal());
        assertEquals(LocalDate.parse("2026-07-28"), r.cambio().dataCotacao());
    }

    @Test
    @Tag("AMB-029")
    @DisplayName("AMB-029: moeda \"eur\" vale EUR: 10,00 em 14/07 = 59,30")
    void moeda_minuscula() {
        ResultadoDespesa r = uma(REAL, d("e-1", "2026-07-14", "hospedagem", "10.00", "\"eur\"", true));
        assertEquals(n("59.30"), r.valorOriginal());
        assertEquals("EUR", r.cambio().moeda());
    }

    @Test
    @Tag("AMB-030")
    @DisplayName("RN-015: a cotação é da moeda da despesa (14/07 só com USD: EUR usa a de 13/07)")
    void moeda_que_falta_na_data() {
        TabelaDeCambio t = TabelaDeCambio.de(Map.of(
                LocalDate.parse("2026-07-13"), Map.of("USD", n("5.42"), "EUR", n("5.91")),
                LocalDate.parse("2026-07-14"), Map.of("USD", n("5.44"))));
        ResultadoDespesa r = uma(t, d("e-1", "2026-07-14", "hospedagem", "10.00", "\"EUR\"", true));
        assertEquals(n("59.10"), r.valorOriginal());
        assertEquals(LocalDate.parse("2026-07-13"), r.cambio().dataCotacao());
    }

    // ---- Sem cotação --------------------------------------------------------------------------

    @Test
    @Tag("AMB-031")
    @Tag("AMB-035")
    @DisplayName("AMB-031: 55,00 GBP (moeda ausente do arquivo): COTACAO_INDISPONIVEL, original nulo, 0,00 e 0,00, taxa e data nulas")
    void gbp() {
        ResultadoGeral g = processar(REAL, d("g-1", "2026-07-21", "hospedagem", "55.00", "\"GBP\"", true));
        ResultadoDespesa r = g.resultados().get(0);
        assertEquals(Status.RECUSADA, r.status());
        assertEquals(Codigo.COTACAO_INDISPONIVEL, r.motivos().get(0).codigo());
        assertNull(r.valorOriginal());
        assertEquals(n("0.00"), r.valorAprovado());
        assertEquals(n("0.00"), r.valorRecusado());
        assertEquals("GBP", r.cambio().moeda());
        assertEquals(n("55.00"), r.cambio().valorNaMoeda());
        assertNull(r.cambio().taxa());
        assertNull(r.cambio().dataCotacao());
        assertEquals(n("0.00"), g.totais().totalAprovado());
        assertEquals(n("0.00"), g.totais().totalRecusado());
        assertEquals(1, g.totais().recusadas());
    }

    @Test
    @Tag("AMB-031")
    @DisplayName("AMB-031: EUR sem arquivo de câmbio e EUR antes da primeira cotação (10/07) são COTACAO_INDISPONIVEL")
    void sem_arquivo_e_antes_da_primeira() {
        assertEquals(Codigo.COTACAO_INDISPONIVEL, uma(TabelaDeCambio.vazia(),
                d("e-1", "2026-07-14", "hospedagem", "10.00", "\"EUR\"", true)).motivos().get(0).codigo());
        String json = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\","
                + "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"},\"despesas\":["
                + d("e-2", "2026-07-10", "hospedagem", "10.00", "\"EUR\"", true) + "]}";
        ResultadoGeral r = Processador.de(PoliticaDeReembolso.v3(), REAL)
                .processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
        assertEquals(Codigo.COTACAO_INDISPONIVEL, r.resultados().get(0).motivos().get(0).codigo());
    }

    @Test
    @Tag("AMB-034")
    @DisplayName("AMB-034: ordem: GBP fora do período é COTACAO_INDISPONIVEL (conversão no passo 1, antes da competência)")
    void ordem_conversao_antes_da_competencia() {
        ResultadoDespesa r = uma(REAL, d("g-1", "2026-09-01", "hospedagem", "55.00", "\"GBP\"", true));
        assertEquals(Codigo.COTACAO_INDISPONIVEL, r.motivos().get(0).codigo());
        ResultadoDespesa eur = uma(REAL, d("g-2", "2026-09-01", "hospedagem", "55.00", "\"EUR\"", true));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, eur.motivos().get(0).codigo(), "EUR converte; depois a competência recusa");
        assertNotNull(eur.cambio().taxa());
    }

    // ---- Moeda inválida -----------------------------------------------------------------------

    @ParameterizedTest(name = "[{index}] moeda {0}: DADOS_INVALIDOS e sem campos de câmbio")
    @ValueSource(strings = {"\"EURO\"", "\"\"", "null", "5", "true", "\"EU\"", "\"E1R\"", "[]", "\"EUR \"", "\"É€R\""})
    @Tag("AMB-029")
    @Tag("RN-012")
    void moeda_invalida(String moeda) {
        ResultadoDespesa r = uma(REAL, d("a-1", "2026-07-14", "alimentacao", "30.00", moeda, true));
        assertEquals(Status.RECUSADA, r.status());
        assertEquals(Codigo.DADOS_INVALIDOS, r.motivos().get(0).codigo());
        assertNull(r.cambio());
        assertEquals(n("30.00"), r.valorOriginal(), "moeda inválida não é estrangeira: sai como o valor lido");
    }

    // ---- Arredondamento -----------------------------------------------------------------------

    @Test
    @Tag("RN-011")
    @Tag("AMB-033")
    @DisplayName("AMB-033: 10,005 EUR × 5,00: arredonda para 10,01 e converte para 50,05; 10,01 × 5,75 = 57,5575 vira 57,56")
    void dois_arredondamentos() {
        ResultadoDespesa a = uma(taxa("2026-07-14", "EUR", "5.00"), d("e-1", "2026-07-14", "hospedagem", "10.005", "\"EUR\"", true));
        assertEquals(n("10.01"), a.cambio().valorNaMoeda());
        assertEquals(n("50.05"), a.valorOriginal());
        ResultadoDespesa b = uma(taxa("2026-07-14", "EUR", "5.75"), d("e-2", "2026-07-14", "hospedagem", "10.01", "\"EUR\"", true));
        assertEquals(n("57.56"), b.valorOriginal());
    }

    @Test
    @Tag("RN-011")
    @DisplayName("RN-015: converte para zero (0,01 USD × 0,10) → DADOS_INVALIDOS; arredonda para zero antes (0,004 EUR) → DADOS_INVALIDOS")
    void zero() {
        ResultadoDespesa a = uma(taxa("2026-07-14", "USD", "0.10"), d("e-1", "2026-07-14", "hospedagem", "0.01", "\"USD\"", true));
        assertEquals(Codigo.DADOS_INVALIDOS, a.motivos().get(0).codigo());
        assertNull(a.valorOriginal());
        // Spec 4.2 e AMB-035: moeda e valor na moeda saem; taxa e data da cotação, nulas (não houve conversão válida).
        assertEquals("USD", a.cambio().moeda());
        assertEquals(n("0.01"), a.cambio().valorNaMoeda());
        assertNull(a.cambio().taxa());
        assertNull(a.cambio().dataCotacao());
        ResultadoDespesa b = uma(REAL, d("e-2", "2026-07-14", "hospedagem", "0.004", "\"EUR\"", true));
        assertEquals(Codigo.DADOS_INVALIDOS, b.motivos().get(0).codigo());
        assertNull(b.valorOriginal());
        assertEquals("EUR", b.cambio().moeda());
        assertEquals(n("0.00"), b.cambio().valorNaMoeda());
        assertNull(b.cambio().taxa());
    }

    // ---- Estorno, nota, duplicata, limite, saldo ----------------------------------------------

    @Test
    @Tag("RN-010")
    @DisplayName("RN-010: estorno de −10,00 EUR com taxa 5,00: VALOR_NEGATIVO e total_estornos_ignorados −50,00")
    void estorno() {
        ResultadoGeral g = processar(taxa("2026-07-14", "EUR", "5.00"),
                d("e-1", "2026-07-14", "hospedagem", "-10.00", "\"EUR\"", true));
        ResultadoDespesa r = g.resultados().get(0);
        assertEquals(Codigo.VALOR_NEGATIVO, r.motivos().get(0).codigo());
        assertEquals(n("-50.00"), r.valorOriginal());
        assertEquals(n("0.00"), r.valorAprovado());
        assertEquals(n("0.00"), r.valorRecusado());
        assertEquals(n("-50.00"), g.totais().totalEstornosIgnorados());
        assertEquals(n("-10.00"), r.cambio().valorNaMoeda());
        assertEquals(n("5.00"), r.cambio().taxa());
    }

    @Test
    @Tag("RN-005")
    @DisplayName("RN-005: nota fiscal pelo valor em reais: 40,00 USD (220,00) sem nota é recusada; 18,00 USD (99,00) sem nota passa")
    void nota_fiscal_em_reais() {
        ResultadoDespesa sem = uma(REAL, d("e-1", "2026-07-20", "hospedagem", "40.00", "\"USD\"", false));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, sem.motivos().get(0).codigo());
        assertEquals(n("220.00"), sem.valorOriginal());
        assertEquals(n("220.00"), sem.valorRecusado());
        assertEquals(n("5.50"), sem.cambio().taxa());
        ResultadoDespesa passa = uma(REAL, d("e-2", "2026-07-20", "hospedagem", "18.00", "\"USD\"", false));
        assertEquals(Status.APROVADA_INTEGRAL, passa.status());
        assertEquals(n("99.00"), passa.valorAprovado());
    }

    @Test
    @Tag("RN-005")
    @DisplayName("RN-005: o limiar é em reais, não no número escrito: 20,00 EUR (escrito abaixo de 100) vale 120,20 e exige nota")
    void limiar_nao_e_o_numero_escrito() {
        // 20,00 EUR escrito (< 100) vale 120,20 (> 100) em 20/07 (6,01): exige nota.
        ResultadoDespesa r = uma(REAL, d("e-1", "2026-07-20", "hospedagem", "20.00", "\"EUR\"", false));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, r.motivos().get(0).codigo());
    }

    @Test
    @Tag("RN-008")
    @DisplayName("RN-008: duas despesas idênticas em EUR: a segunda é DUPLICATA; a mesma em EUR e em USD, ou em EUR e BRL, não é")
    void duplicata() {
        String base = "\"data\":\"2026-07-20\",\"categoria\":\"hospedagem\",\"valor\":20.00,\"tem_nota_fiscal\":true,\"fornecedor\":\"H\"";
        ResultadoGeral g = processar(REAL,
                "{\"id\":\"d-1\"," + base + ",\"moeda\":\"EUR\"}",
                "{\"id\":\"d-2\"," + base + ",\"moeda\":\"eur\"}",
                "{\"id\":\"d-3\"," + base + ",\"moeda\":\"USD\"}",
                "{\"id\":\"d-4\"," + base + "}");
        assertEquals(Status.APROVADA_INTEGRAL, g.resultados().get(0).status());
        assertEquals(Codigo.DUPLICATA, g.resultados().get(1).motivos().get(0).codigo());
        assertEquals(Status.APROVADA_INTEGRAL, g.resultados().get(2).status());
        assertEquals(Status.APROVADA_INTEGRAL, g.resultados().get(3).status());
    }

    @Test
    @Tag("RN-001")
    @DisplayName("RN-001: limite e saldo diário em reais: 5,00 EUR (29,65) e 6,00 EUR (35,58) no mesmo dia: 29,65 e 30,35 (parcial)")
    void saldo_em_reais() {
        ResultadoGeral g = processar(REAL,
                d("s-1", "2026-07-14", "alimentacao", "5.00", "\"EUR\"", true),
                d("s-2", "2026-07-14", "alimentacao", "6.00", "\"EUR\"", true));
        assertEquals(n("29.65"), g.resultados().get(0).valorAprovado());
        assertEquals(n("30.35"), g.resultados().get(1).valorAprovado());
        assertEquals(n("5.23"), g.resultados().get(1).valorRecusado());
        assertEquals(n("60.00"), g.resultados().get(1).limiteAplicado());
        assertEquals(n("60.00"), g.totais().totalAprovado());
        assertEquals(n("5.23"), g.totais().totalRecusado());
    }

    @Test
    @Tag("RN-012")
    @DisplayName("RN-012: id repetido em moeda estrangeira: DADOS_INVALIDOS, original nulo (sem conversão), moeda no câmbio")
    void id_repetido_estrangeiro() {
        ResultadoGeral g = processar(REAL,
                d("x-1", "2026-07-14", "alimentacao", "5.00", "\"EUR\"", true),
                d("x-1", "2026-07-14", "alimentacao", "6.00", "\"EUR\"", true));
        ResultadoDespesa r = g.resultados().get(1);
        assertEquals(Codigo.DADOS_INVALIDOS, r.motivos().get(0).codigo());
        assertNull(r.valorOriginal());
        assertEquals("EUR", r.cambio().moeda());
        assertEquals(n("6.00"), r.cambio().valorNaMoeda());
        assertNull(r.cambio().taxa());
    }

    @Test
    @Tag("RN-013")
    @DisplayName("RN-013: a mesma entrada com a mesma tabela dá o mesmo resultado")
    void deterministico() {
        String[] ds = {d("a-1", "2026-07-14", "hospedagem", "22.00", "\"EUR\"", true),
            d("a-2", "2026-07-18", "hospedagem", "30.00", "\"EUR\"", true),
            d("a-3", "2026-07-21", "hospedagem", "55.00", "\"GBP\"", true)};
        assertEquals(processar(REAL, ds), processar(REAL, ds));
    }
}
