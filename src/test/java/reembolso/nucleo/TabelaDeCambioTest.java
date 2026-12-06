package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.nucleo.TabelaDeCambio.Cotacao;

/**
 * T-035: busca da cotação (RN-015, AMB-030, AMB-031). Cotações escritas à mão a partir do
 * {@code exemplos/envelope/cambio.json}.
 */
@Tag("RN-015")
@Tag("AMB-030")
@Tag("AMB-031")
class TabelaDeCambioTest {

    private static TabelaDeCambio tabela() {
        Map<LocalDate, Map<String, BigDecimal>> t = new LinkedHashMap<>();
        dia(t, "2026-07-13", "5.42", "5.91");
        dia(t, "2026-07-14", "5.44", "5.93");
        dia(t, "2026-07-17", "5.47", "5.96");
        dia(t, "2026-07-20", "5.50", "6.01");
        dia(t, "2026-07-28", "5.51", "6.02");
        return TabelaDeCambio.de(t);
    }

    private static void dia(Map<LocalDate, Map<String, BigDecimal>> t, String data, String usd, String eur) {
        Map<String, BigDecimal> moedas = new LinkedHashMap<>();
        moedas.put("USD", new BigDecimal(usd));
        moedas.put("EUR", new BigDecimal(eur));
        t.put(LocalDate.parse(data), moedas);
    }

    private static Cotacao busca(TabelaDeCambio t, String moeda, String data) {
        return t.buscar(moeda, LocalDate.parse(data)).orElseThrow();
    }

    @Test
    @DisplayName("RN-015: cotação exata da data (EUR 14/07 = 5,93)")
    void cotacao_exata() {
        Cotacao c = busca(tabela(), "EUR", "2026-07-14");
        assertEquals(new BigDecimal("5.93"), c.taxa());
        assertEquals(LocalDate.parse("2026-07-14"), c.dataDaCotacao());
    }

    @Test
    @DisplayName("AMB-030: sábado e domingo usam a cotação anterior (18/07 e 19/07 → 17/07)")
    void fim_de_semana() {
        assertEquals(new BigDecimal("5.96"), busca(tabela(), "EUR", "2026-07-18").taxa());
        Cotacao domingo = busca(tabela(), "EUR", "2026-07-19");
        assertEquals(new BigDecimal("5.96"), domingo.taxa());
        assertEquals(LocalDate.parse("2026-07-17"), domingo.dataDaCotacao());
    }

    @Test
    @DisplayName("AMB-030: depois da última cotação vale a última, de qualquer idade (31/07 → 28/07)")
    void depois_da_ultima() {
        Cotacao c = busca(tabela(), "USD", "2026-07-31");
        assertEquals(new BigDecimal("5.51"), c.taxa());
        assertEquals(LocalDate.parse("2026-07-28"), c.dataDaCotacao());
        assertEquals(LocalDate.parse("2026-07-28"), busca(tabela(), "USD", "2030-01-01").dataDaCotacao());
    }

    @Test
    @DisplayName("AMB-031: antes da primeira cotação não há cotação (10/07) e cotação futura nunca serve")
    void antes_da_primeira() {
        assertTrue(tabela().buscar("EUR", LocalDate.parse("2026-07-10")).isEmpty());
        assertTrue(tabela().buscar("EUR", LocalDate.parse("2026-07-12")).isEmpty());
    }

    @Test
    @DisplayName("AMB-031: moeda ausente da tabela (GBP) e tabela vazia não têm cotação")
    void moeda_ausente_e_tabela_vazia() {
        assertTrue(tabela().buscar("GBP", LocalDate.parse("2026-07-21")).isEmpty());
        assertTrue(TabelaDeCambio.vazia().buscar("EUR", LocalDate.parse("2026-07-21")).isEmpty());
        assertTrue(TabelaDeCambio.de(Map.of()).buscar("USD", LocalDate.parse("2026-07-21")).isEmpty());
    }

    @Test
    @DisplayName("RN-015: a cotação é da moeda da despesa: se 14/07 só tem USD, EUR usa a de 13/07")
    void moeda_que_falta_numa_data_usa_a_propria_anterior() {
        Map<LocalDate, Map<String, BigDecimal>> t = new LinkedHashMap<>();
        t.put(LocalDate.parse("2026-07-13"), Map.of("USD", new BigDecimal("5.42"), "EUR", new BigDecimal("5.91")));
        t.put(LocalDate.parse("2026-07-14"), Map.of("USD", new BigDecimal("5.44")));
        TabelaDeCambio tabela = TabelaDeCambio.de(t);
        Cotacao eur = busca(tabela, "EUR", "2026-07-14");
        assertEquals(new BigDecimal("5.91"), eur.taxa());
        assertEquals(LocalDate.parse("2026-07-13"), eur.dataDaCotacao());
        assertEquals(new BigDecimal("5.44"), busca(tabela, "USD", "2026-07-14").taxa());
    }

    @Test
    @DisplayName("RN-015: a ordem das datas na entrada não importa")
    void ordem_nao_importa() {
        Map<LocalDate, Map<String, BigDecimal>> t = new LinkedHashMap<>();
        t.put(LocalDate.parse("2026-07-20"), Map.of("USD", new BigDecimal("5.50")));
        t.put(LocalDate.parse("2026-07-13"), Map.of("USD", new BigDecimal("5.42")));
        assertEquals(new BigDecimal("5.42"), busca(TabelaDeCambio.de(t), "USD", "2026-07-15").taxa());
    }

    @Test
    @DisplayName("RN-015: taxa zero ou negativa é recusada pelo modelo")
    void taxa_invalida() {
        assertThrows(IllegalArgumentException.class, () -> TabelaDeCambio.de(
                Map.of(LocalDate.parse("2026-07-13"), Map.of("USD", BigDecimal.ZERO))));
        assertThrows(IllegalArgumentException.class, () -> TabelaDeCambio.de(
                Map.of(LocalDate.parse("2026-07-13"), Map.of("USD", new BigDecimal("-1")))));
    }
}
