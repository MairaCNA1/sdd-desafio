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
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.nucleo.Aviso;
import reembolso.nucleo.Codigo;
import reembolso.nucleo.Motivo;
import reembolso.nucleo.Periodo;
import reembolso.nucleo.ResultadoDespesa;
import reembolso.nucleo.ResultadoGeral;
import reembolso.nucleo.Status;
import reembolso.nucleo.Totais;

/**
 * T-024: o escritor da seção 4.2. Os valores esperados do exemplo são os da própria seção 4.2 da
 * spec (d-001, d-002 e d-004), escritos à mão; a conferência é por estrutura e por texto dos
 * números, não por igualdade com saída gerada pelo programa.
 */
@Tag("RN-013")
@Tag("RN-011")
class EscritorDeSaidaTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Periodo JULHO = new Periodo(
            YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

    private static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }

    /** As três despesas do exemplo da seção 4.2 da spec. */
    private static ResultadoGeral exemploDaSecao42() {
        List<ResultadoDespesa> r = List.of(
                new ResultadoDespesa(1, "d-001", LocalDate.of(2026, 7, 3), "alimentacao", d("72.50"), d("60.00"),
                        d("12.50"), Status.APROVADA_PARCIAL, false, d("60.00"), List.of(new Motivo(
                                Codigo.LIMITE_EXCEDIDO,
                                "Despesa de 72.50 excede o saldo diário de 60.00; reembolsado 60.00."))),
                new ResultadoDespesa(2, "d-002", LocalDate.of(2026, 7, 3), "alimentacao", d("38.00"), d("0.00"),
                        d("38.00"), Status.RECUSADA, false, d("60.00"), List.of(new Motivo(
                                Codigo.SALDO_DIARIO_ESGOTADO,
                                "O saldo diário de alimentação de 2026-07-03 já foi consumido por despesas anteriores."))),
                new ResultadoDespesa(3, "d-004", LocalDate.of(2026, 7, 6), "transporte_urbano", d("100.01"),
                        d("0.00"), d("100.01"), Status.RECUSADA, false, null, List.of(new Motivo(
                                Codigo.NOTA_FISCAL_AUSENTE, "Valor acima de 100.00 exige nota fiscal."))));
        return new ResultadoGeral("c-0417", JULHO, List.of(), r,
                new Totais(3, 0, 1, 2, d("60.00"), d("150.51"), d("0.00")));
    }

    private static String texto(ResultadoGeral r) {
        return new String(EscritorDeSaida.serializar(r), StandardCharsets.UTF_8);
    }

    private static JsonNode arvore(ResultadoGeral r) {
        try {
            return MAPPER.readTree(EscritorDeSaida.serializar(r));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static List<String> campos(JsonNode no) {
        List<String> nomes = new ArrayList<>();
        no.fieldNames().forEachRemaining(nomes::add);
        return nomes;
    }

    private static boolean contem(String texto, String regex) {
        return Pattern.compile(regex).matcher(texto).find();
    }

    private static ResultadoGeral vazio() {
        return new ResultadoGeral("c-1", JULHO, List.of(), List.of(),
                new Totais(0, 0, 0, 0, d("0.00"), d("0.00"), d("0.00")));
    }

    private static ResultadoGeral com(ResultadoDespesa... despesas) {
        return new ResultadoGeral("c-1", JULHO, List.of(), List.of(despesas),
                new Totais(despesas.length, 0, 0, despesas.length, d("0.00"), d("0.00"), d("0.00")));
    }

    // ---- duas casas decimais -----------------------------------------------------------------

    @Test
    @DisplayName("RN-011/RN-013: valores monetários saem com duas casas no texto: 60.00 e 0.00, não 60 nem 0")
    void escritor_duas_casas_no_texto() {
        String t = texto(exemploDaSecao42());
        assertTrue(contem(t, "\"valor_aprovado\"\\s*:\\s*60\\.00\\b"), t);
        assertTrue(contem(t, "\"valor_aprovado\"\\s*:\\s*0\\.00\\b"), t);
        assertTrue(contem(t, "\"valor_recusado\"\\s*:\\s*12\\.50\\b"), t);
        assertTrue(contem(t, "\"limite_aplicado\"\\s*:\\s*60\\.00\\b"), t);
        assertTrue(contem(t, "\"total_estornos_ignorados\"\\s*:\\s*0\\.00\\b"), t);
        assertFalse(contem(t, "\"valor_aprovado\"\\s*:\\s*(60|0)\\s*[,}\\n]"), t);
        assertFalse(contem(t, "\"total_estornos_ignorados\"\\s*:\\s*0\\s*[,}\\n]"), t);
    }

    @Test
    @DisplayName("RN-011: valor que chega com escala diferente de 2 sai com duas casas e sem notação científica")
    void escritor_escala_normalizada() {
        ResultadoGeral r = com(new ResultadoDespesa(1, "a", LocalDate.of(2026, 7, 3), "alimentacao",
                new BigDecimal("60"), new BigDecimal("1E+3"), new BigDecimal("0.5"), Status.RECUSADA, false,
                new BigDecimal("1234567.8"), List.of(new Motivo(Codigo.LIMITE_EXCEDIDO, "x"))));
        String t = texto(r);
        assertTrue(contem(t, "\"valor_original\"\\s*:\\s*60\\.00\\b"), t);
        assertTrue(contem(t, "\"valor_aprovado\"\\s*:\\s*1000\\.00\\b"), t);
        assertTrue(contem(t, "\"valor_recusado\"\\s*:\\s*0\\.50\\b"), t);
        assertTrue(contem(t, "\"limite_aplicado\"\\s*:\\s*1234567\\.80\\b"), t);
        assertFalse(t.contains("E+"), t);
    }

    @Test
    @DisplayName("RN-011: estorno negativo sai com sinal e duas casas: -45.00")
    void escritor_valor_negativo() {
        ResultadoGeral r = new ResultadoGeral("c-1", JULHO, List.of(), List.of(
                new ResultadoDespesa(1, "d-009", LocalDate.of(2026, 7, 11), "transporte_urbano", d("-45.00"),
                        d("0.00"), d("0.00"), Status.RECUSADA, false, null,
                        List.of(new Motivo(Codigo.VALOR_NEGATIVO, "Estorno.")))),
                new Totais(1, 0, 0, 1, d("0.00"), d("0.00"), d("-45.00")));
        String t = texto(r);
        assertTrue(contem(t, "\"valor_original\"\\s*:\\s*-45\\.00\\b"), t);
        assertTrue(contem(t, "\"total_estornos_ignorados\"\\s*:\\s*-45\\.00\\b"), t);
    }

    // ---- ordem dos campos --------------------------------------------------------------------

    @Test
    @DisplayName("RN-013: ordem dos campos igual à da seção 4.2, em todos os níveis")
    void escritor_ordem_dos_campos() {
        ResultadoGeral r = exemploDaSecao42();
        r = new ResultadoGeral(r.colaboradorId(), r.periodo(),
                List.of(new Aviso(Codigo.COMPETENCIA_INCONSISTENTE, "aviso")), r.resultados(), r.totais());
        JsonNode raiz = arvore(r);
        assertEquals(List.of("colaborador", "periodo", "avisos", "resultados", "totais"), campos(raiz));
        assertEquals(List.of("id"), campos(raiz.get("colaborador")));
        assertEquals(List.of("competencia", "inicio", "fim"), campos(raiz.get("periodo")));
        assertEquals(List.of("codigo", "descricao"), campos(raiz.get("avisos").get(0)));
        JsonNode primeira = raiz.get("resultados").get(0);
        assertEquals(List.of("id", "data", "categoria", "valor_original", "valor_aprovado", "valor_recusado",
                "status", "em_viagem", "limite_aplicado", "motivos"), campos(primeira));
        assertEquals(List.of("codigo", "descricao"), campos(primeira.get("motivos").get(0)));
        assertEquals(List.of("quantidade_despesas", "aprovadas_integralmente", "aprovadas_parcialmente",
                "recusadas", "total_aprovado", "total_recusado", "total_estornos_ignorados"),
                campos(raiz.get("totais")));
    }

    // ---- conteúdo do exemplo da seção 4.2 ----------------------------------------------------

    @Test
    @DisplayName("RN-013: o exemplo da seção 4.2 sai com os valores, status, limite, motivos e totais da spec")
    void escritor_exemplo_da_secao_4_2() {
        JsonNode raiz = arvore(exemploDaSecao42());
        assertEquals("c-0417", raiz.get("colaborador").get("id").asText());
        assertEquals("2026-07", raiz.get("periodo").get("competencia").asText());
        assertEquals("2026-07-01", raiz.get("periodo").get("inicio").asText());
        assertEquals("2026-07-31", raiz.get("periodo").get("fim").asText());
        assertEquals(0, raiz.get("avisos").size());
        JsonNode r = raiz.get("resultados");
        assertEquals(3, r.size());

        assertEquals("d-001", r.get(0).get("id").asText());
        assertEquals("2026-07-03", r.get(0).get("data").asText());
        assertEquals("alimentacao", r.get(0).get("categoria").asText());
        assertEquals(0, d("72.50").compareTo(r.get(0).get("valor_original").decimalValue()));
        assertEquals(0, d("60.00").compareTo(r.get(0).get("valor_aprovado").decimalValue()));
        assertEquals(0, d("12.50").compareTo(r.get(0).get("valor_recusado").decimalValue()));
        assertEquals("aprovada_parcial", r.get(0).get("status").asText());
        assertFalse(r.get(0).get("em_viagem").asBoolean());
        assertEquals(0, d("60.00").compareTo(r.get(0).get("limite_aplicado").decimalValue()));
        assertEquals("LIMITE_EXCEDIDO", r.get(0).get("motivos").get(0).get("codigo").asText());

        assertEquals("recusada", r.get(1).get("status").asText());
        assertEquals("SALDO_DIARIO_ESGOTADO", r.get(1).get("motivos").get(0).get("codigo").asText());
        assertEquals(0, d("60.00").compareTo(r.get(1).get("limite_aplicado").decimalValue()));

        assertEquals("d-004", r.get(2).get("id").asText());
        assertEquals(0, d("100.01").compareTo(r.get(2).get("valor_recusado").decimalValue()));
        assertTrue(r.get(2).get("limite_aplicado").isNull());
        assertEquals("NOTA_FISCAL_AUSENTE", r.get(2).get("motivos").get(0).get("codigo").asText());

        JsonNode t = raiz.get("totais");
        assertEquals(3, t.get("quantidade_despesas").asInt());
        assertEquals(0, t.get("aprovadas_integralmente").asInt());
        assertEquals(1, t.get("aprovadas_parcialmente").asInt());
        assertEquals(2, t.get("recusadas").asInt());
        assertEquals(0, d("60.00").compareTo(t.get("total_aprovado").decimalValue()));
        assertEquals(0, d("150.51").compareTo(t.get("total_recusado").decimalValue()));
        assertEquals(0, d("0.00").compareTo(t.get("total_estornos_ignorados").decimalValue()));
    }

    @Test
    @DisplayName("RN-013: aprovada_integral sai com motivos como lista vazia")
    void escritor_motivos_vazio() {
        ResultadoGeral r = new ResultadoGeral("c-1", JULHO, List.of(), List.of(
                new ResultadoDespesa(1, "d-006", LocalDate.of(2026, 7, 9), "alimentacao", d("54.90"), d("54.90"),
                        d("0.00"), Status.APROVADA_INTEGRAL, false, d("60.00"), List.of())),
                new Totais(1, 1, 0, 0, d("54.90"), d("0.00"), d("0.00")));
        JsonNode motivos = arvore(r).get("resultados").get(0).get("motivos");
        assertTrue(motivos.isArray());
        assertEquals(0, motivos.size());
    }

    @Test
    @DisplayName("RN-013: aviso de competência sai com codigo e descricao")
    void escritor_avisos() {
        ResultadoGeral base = exemploDaSecao42();
        ResultadoGeral r = new ResultadoGeral(base.colaboradorId(), base.periodo(),
                List.of(new Aviso(Codigo.COMPETENCIA_INCONSISTENTE, "O período de 2026-07-01 a 2026-08-05 ...")),
                base.resultados(), base.totais());
        JsonNode avisos = arvore(r).get("avisos");
        assertEquals(1, avisos.size());
        assertEquals("COMPETENCIA_INCONSISTENTE", avisos.get(0).get("codigo").asText());
        assertEquals("O período de 2026-07-01 a 2026-08-05 ...", avisos.get(0).get("descricao").asText());
    }

    // ---- nulos -------------------------------------------------------------------------------

    @Test
    @DisplayName("RN-012/RN-013: valor_original e limite_aplicado saem null quando nulos; campos ilegíveis saem null; aprovado e recusado saem 0.00")
    @Tag("RN-012")
    void escritor_nulos() {
        ResultadoGeral r = com(
                new ResultadoDespesa(1, null, null, null, null, d("0.00"), d("0.00"), Status.RECUSADA, null, null,
                        List.of(new Motivo(Codigo.DADOS_INVALIDOS, "campo inválido"))));
        JsonNode x = arvore(r).get("resultados").get(0);
        for (String campo : List.of("id", "data", "categoria", "valor_original", "em_viagem", "limite_aplicado")) {
            assertTrue(x.has(campo), campo);
            assertTrue(x.get(campo).isNull(), campo);
        }
        assertEquals(0, d("0.00").compareTo(x.get("valor_aprovado").decimalValue()));
        assertEquals(0, d("0.00").compareTo(x.get("valor_recusado").decimalValue()));
        String t = texto(r);
        assertTrue(contem(t, "\"valor_original\"\\s*:\\s*null"), t);
        assertTrue(contem(t, "\"limite_aplicado\"\\s*:\\s*null"), t);
        assertTrue(contem(t, "\"valor_aprovado\"\\s*:\\s*0\\.00\\b"), t);
    }

    // ---- UTF-8 -------------------------------------------------------------------------------

    @Test
    @DisplayName("RN-013: acentos saem em UTF-8, sem escape \\u e sem corrupção")
    void escritor_acentos_em_utf8() {
        String descricao = "Despesa na posição 3: nota fiscal obrigatória não informada — ação.";
        ResultadoGeral r = com(new ResultadoDespesa(1, "d-ç", LocalDate.of(2026, 7, 3), "alimentacao", d("120.00"),
                d("0.00"), d("120.00"), Status.RECUSADA, false, null,
                List.of(new Motivo(Codigo.NOTA_FISCAL_AUSENTE, descricao))));
        byte[] bytes = EscritorDeSaida.serializar(r);
        String t = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(t.contains(descricao), t);
        assertTrue(t.contains("d-ç"), t);
        assertFalse(t.contains("\\u"), t);
        assertFalse(t.contains("�"), t);
        // "ç" em UTF-8 são os dois bytes C3 A7.
        boolean achou = false;
        for (int i = 0; i + 1 < bytes.length; i++) {
            if ((bytes[i] & 0xFF) == 0xC3 && (bytes[i + 1] & 0xFF) == 0xA7) {
                achou = true;
                break;
            }
        }
        assertTrue(achou);
        assertEquals(descricao, arvore(r).get("resultados").get(0).get("motivos").get(0).get("descricao").asText());
    }

    // ---- ordem das despesas, determinismo, lista vazia ---------------------------------------

    @Test
    @DisplayName("RN-013: resultados na ordem da entrada, inclusive com id repetido")
    void escritor_ordem_dos_resultados() {
        List<ResultadoDespesa> despesas = new ArrayList<>();
        String[] ids = {"c", "a", "b", "a", "c"};
        for (int i = 0; i < ids.length; i++) {
            despesas.add(new ResultadoDespesa(i + 1, ids[i], LocalDate.of(2026, 7, 3), "alimentacao", d("1.00"),
                    d("0.00"), d("1.00"), Status.RECUSADA, false, null,
                    List.of(new Motivo(Codigo.DADOS_INVALIDOS, "p" + (i + 1)))));
        }
        ResultadoGeral r = new ResultadoGeral("c-1", JULHO, List.of(), despesas,
                new Totais(5, 0, 0, 5, d("0.00"), d("5.00"), d("0.00")));
        JsonNode lista = arvore(r).get("resultados");
        List<String> lidos = new ArrayList<>();
        List<String> motivos = new ArrayList<>();
        for (JsonNode n : lista) {
            lidos.add(n.get("id").asText());
            motivos.add(n.get("motivos").get(0).get("descricao").asText());
        }
        assertEquals(List.of("c", "a", "b", "a", "c"), lidos);
        assertEquals(List.of("p1", "p2", "p3", "p4", "p5"), motivos);
    }

    @Test
    @DisplayName("RN-013: duas serializações do mesmo resultado, e de dois resultados iguais, são iguais byte a byte")
    void escritor_determinismo() {
        ResultadoGeral r = exemploDaSecao42();
        assertArrayEquals(EscritorDeSaida.serializar(r), EscritorDeSaida.serializar(r));
        assertArrayEquals(EscritorDeSaida.serializar(exemploDaSecao42()), EscritorDeSaida.serializar(exemploDaSecao42()));
    }

    @Test
    @DisplayName("RN-013: o texto usa só \\n como quebra de linha (mesma saída em qualquer sistema) e termina com uma quebra")
    void escritor_quebra_de_linha() {
        String t = texto(exemploDaSecao42());
        assertFalse(t.contains("\r"));
        assertTrue(t.endsWith("}\n"));
        assertFalse(t.endsWith("\n\n"));
    }

    @Test
    @DisplayName("RN-013: lista de despesas vazia serializa resultados: [] e totais zerados com duas casas")
    void escritor_lista_vazia() {
        String t = texto(vazio());
        JsonNode raiz = arvore(vazio());
        assertTrue(raiz.get("resultados").isArray());
        assertEquals(0, raiz.get("resultados").size());
        assertTrue(contem(t, "\"resultados\"\\s*:\\s*\\[\\s*\\]"), t);
        assertTrue(contem(t, "\"avisos\"\\s*:\\s*\\[\\s*\\]"), t);
        assertEquals(0, raiz.get("totais").get("quantidade_despesas").asInt());
        assertTrue(contem(t, "\"total_aprovado\"\\s*:\\s*0\\.00\\b"), t);
        assertTrue(contem(t, "\"total_recusado\"\\s*:\\s*0\\.00\\b"), t);
        assertTrue(contem(t, "\"total_estornos_ignorados\"\\s*:\\s*0\\.00\\b"), t);
    }
}
