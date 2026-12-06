package reembolso.entrada;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.nucleo.TabelaDeCambio;

/** T-035: leitor do arquivo de câmbio (spec 2.0, seção 4.3, RN-015, AMB-030 a AMB-032, AMB-036). */
@Tag("RN-015")
@Tag("RN-012")
@Tag("AMB-032")
@Tag("AMB-036")
class LeitorDeCambioTest {

    private static final Path REAL = Path.of("exemplos", "envelope", "cambio.json");

    private static final String BASE = """
            {"moeda_base":"BRL","fonte":"x","observacao":"y",
             "taxas":{"2026-07-13":{"USD":5.42,"EUR":5.91},"2026-07-14":{"EUR":5.93}}}
            """;

    private static TabelaDeCambio ler(String json) {
        return LeitorDeCambio.ler(json.getBytes(StandardCharsets.UTF_8));
    }

    private static String base(String de, String para) {
        assertTrue(BASE.contains(de), "trecho não encontrado: " + de);
        return BASE.replace(de, para);
    }

    @Test
    @DisplayName("RN-015: o cambio.json real é lido (12 datas) e dá as cotações da spec")
    void arquivo_real() {
        TabelaDeCambio t = LeitorDeCambio.ler(REAL);
        assertEquals(new BigDecimal("5.93"), t.buscar("EUR", LocalDate.parse("2026-07-14")).orElseThrow().taxa());
        assertEquals(new BigDecimal("5.96"), t.buscar("EUR", LocalDate.parse("2026-07-18")).orElseThrow().taxa());
        assertEquals(LocalDate.parse("2026-07-17"),
                t.buscar("EUR", LocalDate.parse("2026-07-18")).orElseThrow().dataDaCotacao());
        assertEquals(new BigDecimal("5.50"), t.buscar("USD", LocalDate.parse("2026-07-20")).orElseThrow().taxa());
        assertEquals(new BigDecimal("5.48"), t.buscar("USD", LocalDate.parse("2026-07-21")).orElseThrow().taxa());
        assertEquals(new BigDecimal("5.88"), t.buscar("EUR", LocalDate.parse("2026-07-15")).orElseThrow().taxa());
        assertEquals(new BigDecimal("5.51"), t.buscar("USD", LocalDate.parse("2026-07-31")).orElseThrow().taxa());
        assertTrue(t.buscar("GBP", LocalDate.parse("2026-07-21")).isEmpty());
        assertTrue(t.buscar("EUR", LocalDate.parse("2026-07-10")).isEmpty());
        long datas = java.util.stream.Stream.of(13, 14, 15, 16, 17, 20, 21, 22, 23, 24, 27, 28)
                .filter(d -> t.buscar("USD", LocalDate.of(2026, 7, d)).orElseThrow().dataDaCotacao().getDayOfMonth() == d)
                .count();
        assertEquals(12, datas, "as 12 datas do arquivo têm cotação própria");
    }

    @Test
    @DisplayName("RN-015: taxa lida pelo texto, sem erro de ponto flutuante (5.88 exato)")
    void taxa_exata() {
        assertEquals(new BigDecimal("5.88"), ler(base("5.91", "5.88")).buscar("EUR", LocalDate.parse("2026-07-13")).orElseThrow().taxa());
        assertEquals(new BigDecimal("6"), ler(base("5.91", "6")).buscar("EUR", LocalDate.parse("2026-07-13")).orElseThrow().taxa());
    }

    @Test
    @DisplayName("RN-015: taxas vazio vale (tabela sem cotação); fonte e observacao são informativos")
    void taxas_vazio() {
        TabelaDeCambio t = ler("{\"moeda_base\":\"BRL\",\"taxas\":{}}");
        assertTrue(t.buscar("USD", LocalDate.parse("2026-07-13")).isEmpty());
        assertTrue(ler("{\"moeda_base\":\"BRL\",\"taxas\":{\"2026-07-13\":{}}}")
                .buscar("USD", LocalDate.parse("2026-07-13")).isEmpty());
    }

    @ParameterizedTest(name = "[{index}] inválido: {0}")
    @ValueSource(strings = {
            "\"moeda_base\":\"BRL\",|",
            "\"moeda_base\":\"BRL\"|\"moeda_base\":\"USD\"",
            "\"moeda_base\":\"BRL\"|\"moeda_base\":\"brl\"",
            "\"moeda_base\":\"BRL\"|\"moeda_base\":1",
            "\"taxas\":{|\"taxas_\":{",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USD\":0,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USD\":-5.42,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USD\":\"5.42\",",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USD\":null,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USD\":1e5000,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USD\":1e-5000,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"usd\":5.42,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"BRL\":1,\"USD\":5.42,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"US\":5.42,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USDX\":5.42,",
            "\"2026-07-13\":{\"USD\":5.42,|\"2026-07-13\":{\"USD\":5.42,\"USD\":5.43,",
            "\"2026-07-14\":{\"EUR\":5.93}|\"2026-07-13\":{\"EUR\":5.93}",
            "\"2026-07-14\":{\"EUR\":5.93}|\"2026-02-30\":{\"EUR\":5.93}",
            "\"2026-07-14\":{\"EUR\":5.93}|\"14/07/2026\":{\"EUR\":5.93}",
            "\"2026-07-14\":{\"EUR\":5.93}|\"2026-07-14\":5.93",
            "\"2026-07-14\":{\"EUR\":5.93}|\"2026-07-14\":[]"
    })
    void formato_invalido(String par) {
        String[] partes = par.split("\\|", -1);
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> ler(base(partes[0], partes[1])));
        assertTrue(e.getMessage().startsWith("Arquivo de câmbio"), e.getMessage());
    }

    @Test
    @DisplayName("RN-012: raiz que não é objeto, JSON ilegível, vazio e UTF-8 inválido")
    void ilegivel() {
        for (String json : new String[] {"[]", "5", "", "{", BASE + "{}"}) {
            ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> ler(json), json);
            assertTrue(e.getMessage().startsWith("Arquivo de câmbio"), e.getMessage());
        }
        assertThrows(ErroDeEntrada.class, () -> LeitorDeCambio.ler(new byte[] {'{', (byte) 0xFF}));
    }

    @Test
    @DisplayName("RN-012: arquivo inexistente → ErroDeEntrada legível")
    void inexistente(@TempDir Path pasta) {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> LeitorDeCambio.ler(pasta.resolve("nao-existe.json")));
        assertTrue(e.getMessage().contains("não encontrado"), e.getMessage());
    }
}
