package reembolso.saida;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.nucleo.Aviso;
import reembolso.nucleo.Cambio;
import reembolso.nucleo.Codigo;
import reembolso.nucleo.Motivo;
import reembolso.nucleo.Periodo;
import reembolso.nucleo.ResultadoDespesa;
import reembolso.nucleo.ResultadoGeral;
import reembolso.nucleo.Status;
import reembolso.nucleo.Totais;

/**
 * T-037: campos de câmbio e códigos novos na saída (spec 2.0, seção 4.2, RN-013, RN-015, AMB-035).
 * Os textos esperados são escritos à mão a partir da spec.
 */
@Tag("RN-013")
@Tag("RN-015")
@Tag("AMB-035")
class EscritorDeSaidaCambioTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Periodo JULHO = new Periodo(
            YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    private static ResultadoGeral com(List<Aviso> avisos, ResultadoDespesa... despesas) {
        BigDecimal zero = d("0.00");
        return new ResultadoGeral("c-1", JULHO, avisos, List.of(despesas),
                new Totais(despesas.length, 0, 0, 0, zero, zero, zero));
    }

    private static String texto(ResultadoGeral r) {
        return new String(EscritorDeSaida.serializar(r), StandardCharsets.UTF_8);
    }

    private static List<String> campos(JsonNode no) {
        List<String> nomes = new ArrayList<>();
        for (Iterator<String> it = no.fieldNames(); it.hasNext(); ) {
            nomes.add(it.next());
        }
        return nomes;
    }

    private static ResultadoDespesa emEur() {
        return new ResultadoDespesa(1, "e-001", LocalDate.of(2026, 7, 14), "hospedagem", d("130.46"), d("130.46"),
                d("0.00"), Status.APROVADA_INTEGRAL, false, d("250.00"), List.of(),
                new Cambio("EUR", d("22.00"), d("5.93"), LocalDate.of(2026, 7, 14)));
    }

    private static ResultadoDespesa emBrl() {
        return new ResultadoDespesa(2, "e-002", LocalDate.of(2026, 7, 14), "alimentacao", d("60.00"), d("60.00"),
                d("0.00"), Status.APROVADA_INTEGRAL, false, d("60.00"), List.of());
    }

    @Test
    @DisplayName("RN-015: despesa em EUR traz moeda, valor_na_moeda, taxa_cambio e data_cotacao logo depois de valor_original")
    void quatro_campos_na_ordem() throws IOException {
        JsonNode r = MAPPER.readTree(texto(com(List.of(), emEur()))).get("resultados").get(0);
        assertEquals(List.of("id", "data", "categoria", "valor_original", "moeda", "valor_na_moeda", "taxa_cambio",
                "data_cotacao", "valor_aprovado", "valor_recusado", "status", "em_viagem", "limite_aplicado", "motivos"),
                campos(r));
        assertEquals("EUR", r.get("moeda").asText());
        assertEquals(0, d("22.00").compareTo(r.get("valor_na_moeda").decimalValue()));
        assertEquals(0, d("5.93").compareTo(r.get("taxa_cambio").decimalValue()));
        assertEquals("2026-07-14", r.get("data_cotacao").asText());
    }

    @Test
    @DisplayName("RN-015: os números de câmbio saem como texto com duas casas e a taxa como está no arquivo")
    void texto_dos_numeros() {
        String t = texto(com(List.of(), emEur()));
        assertTrue(t.contains("\"valor_original\" : 130.46"), t);
        assertTrue(t.contains("\"valor_na_moeda\" : 22.00"), t);
        assertTrue(t.contains("\"taxa_cambio\" : 5.93"), t);
        ResultadoDespesa taxaLonga = new ResultadoDespesa(1, "x", LocalDate.of(2026, 7, 14), "hospedagem", d("1.00"),
                d("1.00"), d("0.00"), Status.APROVADA_INTEGRAL, false, d("250.00"), List.of(),
                new Cambio("USD", d("1.00"), d("5.4"), LocalDate.of(2026, 7, 14)));
        assertTrue(texto(com(List.of(), taxaLonga)).contains("\"taxa_cambio\" : 5.4"), "a taxa não é arredondada");
    }

    @Test
    @DisplayName("AMB-035: despesa sem cotação traz moeda e valor_na_moeda, taxa_cambio e data_cotacao nulos, original nulo")
    void sem_cotacao() throws IOException {
        ResultadoDespesa gbp = new ResultadoDespesa(1, "g-001", LocalDate.of(2026, 7, 21), "hospedagem", null, d("0.00"),
                d("0.00"), Status.RECUSADA, false, null,
                List.of(new Motivo(Codigo.COTACAO_INDISPONIVEL, "sem cotação")),
                new Cambio("GBP", d("55.00"), null, null));
        JsonNode r = MAPPER.readTree(texto(com(List.of(), gbp))).get("resultados").get(0);
        assertTrue(r.get("valor_original").isNull());
        assertEquals("GBP", r.get("moeda").asText());
        assertEquals(0, d("55.00").compareTo(r.get("valor_na_moeda").decimalValue()));
        assertTrue(r.has("taxa_cambio") && r.get("taxa_cambio").isNull());
        assertTrue(r.has("data_cotacao") && r.get("data_cotacao").isNull());
        assertEquals("COTACAO_INDISPONIVEL", r.get("motivos").get(0).get("codigo").asText());
    }

    @Test
    @DisplayName("AMB-035: valor_na_moeda nulo quando o valor não pôde ser lido")
    void valor_na_moeda_nulo() throws IOException {
        ResultadoDespesa r = new ResultadoDespesa(1, "x", null, null, null, d("0.00"), d("0.00"), Status.RECUSADA,
                null, null, List.of(new Motivo(Codigo.DADOS_INVALIDOS, "inválida")),
                new Cambio("EUR", null, null, null));
        JsonNode n = MAPPER.readTree(texto(com(List.of(), r))).get("resultados").get(0);
        assertEquals("EUR", n.get("moeda").asText());
        assertTrue(n.get("valor_na_moeda").isNull());
    }

    @Test
    @DisplayName("AMB-035: despesa em BRL não traz nenhum dos quatro campos de câmbio (saída da versão 1.4)")
    void brl_sem_campos() throws IOException {
        JsonNode r = MAPPER.readTree(texto(com(List.of(), emBrl()))).get("resultados").get(0);
        assertEquals(List.of("id", "data", "categoria", "valor_original", "valor_aprovado", "valor_recusado",
                "status", "em_viagem", "limite_aplicado", "motivos"), campos(r));
    }

    @Test
    @Tag("RN-014")
    @DisplayName("RN-014: o aviso CENTRO_CUSTO_SEM_POLITICA e o código COTACAO_INDISPONIVEL saem pelo nome do enum")
    void codigos_novos() {
        String t = texto(com(List.of(new Aviso(Codigo.CENTRO_CUSTO_SEM_POLITICA, "padrão")), emBrl()));
        assertTrue(t.contains("\"codigo\" : \"CENTRO_CUSTO_SEM_POLITICA\""), t);
    }

    @Test
    @DisplayName("RN-013: duas serializações do mesmo resultado são byte a byte iguais; acentos em UTF-8")
    void deterministico_e_utf8() {
        ResultadoGeral r = com(List.of(new Aviso(Codigo.CENTRO_CUSTO_SEM_POLITICA, "centro 'CC-Ação' não cadastrado")),
                emEur(), emBrl());
        assertArrayEquals(EscritorDeSaida.serializar(r), EscritorDeSaida.serializar(r));
        assertTrue(texto(r).contains("CC-Ação"));
        assertFalse(texto(r).contains("\\u00e7"));
    }
}
