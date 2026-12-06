package reembolso;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T-027: o exemplo oficial de ponta a ponta, pela CLI. Lê {@code exemplos/despesas-exemplo.json}
 * direto do repositório (sem cópia) e compara a saída com
 * {@code src/test/resources/exemplo-oficial-esperado.json}, escrito à mão a partir da tabela 7.1 da
 * spec, nunca gerado pelo programa. Números por {@code compareTo}; o texto {@code 60.00} e
 * {@code 0.00} é conferido no arquivo gravado. As descrições dos motivos não são o contrato.
 */
@Tag("RN-001")
@Tag("RN-002")
@Tag("RN-003")
@Tag("RN-004")
@Tag("RN-005")
@Tag("RN-007")
@Tag("RN-008")
@Tag("RN-009")
@Tag("RN-010")
@Tag("RN-011")
@Tag("RN-012")
@Tag("RN-013")
@Tag("AMB-011")
@Tag("AMB-013")
@Tag("AMB-016")
class ExemploOficialTest {

    private static final Path EXEMPLO = Path.of("exemplos", "despesas-exemplo.json");
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    @TempDir
    Path pasta;

    private JsonNode esperado;
    private Path saida;
    private byte[] bytes;
    private JsonNode obtido;

    @BeforeEach
    void rodarACli() throws IOException {
        try (InputStream in = ExemploOficialTest.class.getResourceAsStream("/exemplo-oficial-esperado.json")) {
            assertNotNull(in, "recurso de teste ausente");
            esperado = MAPPER.readTree(in);
        }
        saida = pasta.resolve("resultado do exemplo.json");
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int codigo = Cli.executar(
                new String[] {"calcular", "--input", EXEMPLO.toString(), "--output", saida.toString()},
                new PrintStream(err, true, StandardCharsets.UTF_8));
        assertEquals(0, codigo, err.toString(StandardCharsets.UTF_8));
        assertEquals("", err.toString(StandardCharsets.UTF_8));
        bytes = Files.readAllBytes(saida);
        obtido = MAPPER.readTree(bytes);
    }

    private static BigDecimal num(JsonNode no, String campo) {
        JsonNode n = no.get(campo);
        assertNotNull(n, campo);
        assertTrue(n.isNumber(), campo + " deve ser número");
        return n.decimalValue();
    }

    private static List<String> ids(JsonNode resultados) {
        List<String> ids = new ArrayList<>();
        resultados.forEach(r -> ids.add(r.get("id").asText()));
        return ids;
    }

    // ---- estrutura e totais ------------------------------------------------------------------

    @Test
    @DisplayName("RN-013/seção 7.1: 14 resultados, os 14 id na ordem da entrada, colaborador e período copiados, sem avisos")
    void exemplo_oficial_catorze_resultados_na_ordem() {
        assertEquals(List.of("d-001", "d-002", "d-003", "d-004", "d-005", "d-006", "d-007", "d-008", "d-009",
                "d-010", "d-011", "d-012", "d-013", "d-014"), ids(obtido.get("resultados")));
        assertEquals(14, obtido.get("resultados").size());
        assertEquals(esperado.get("colaborador"), obtido.get("colaborador"));
        assertEquals(esperado.get("periodo"), obtido.get("periodo"));
        assertEquals(0, obtido.get("avisos").size());
    }

    @Test
    @DisplayName("RN-013/seção 7.1: totais 3 / 4 / 7, 585,43, 1276,41 e −45,00")
    void exemplo_oficial_totais() {
        JsonNode t = obtido.get("totais");
        assertEquals(14, t.get("quantidade_despesas").asInt());
        assertEquals(3, t.get("aprovadas_integralmente").asInt());
        assertEquals(4, t.get("aprovadas_parcialmente").asInt());
        assertEquals(7, t.get("recusadas").asInt());
        assertEquals(0, new BigDecimal("585.43").compareTo(num(t, "total_aprovado")));
        assertEquals(0, new BigDecimal("1276.41").compareTo(num(t, "total_recusado")));
        assertEquals(0, new BigDecimal("-45.00").compareTo(num(t, "total_estornos_ignorados")));
    }

    // ---- cada despesa ------------------------------------------------------------------------

    @Test
    @DisplayName("RN-013/seção 7.1: cada uma das 14 despesas confere com o resultado esperado escrito à mão: campos, ordem dos campos, status, valores, limite, em_viagem e código do motivo")
    void exemplo_oficial_cada_despesa() {
        JsonNode esperadas = esperado.get("resultados");
        JsonNode obtidas = obtido.get("resultados");
        assertEquals(esperadas.size(), obtidas.size());
        for (int i = 0; i < esperadas.size(); i++) {
            JsonNode e = esperadas.get(i);
            JsonNode o = obtidas.get(i);
            String id = e.get("id").asText();
            List<String> campos = new ArrayList<>();
            o.fieldNames().forEachRemaining(campos::add);
            assertEquals(List.of("id", "data", "categoria", "valor_original", "valor_aprovado", "valor_recusado",
                    "status", "em_viagem", "limite_aplicado", "motivos"), campos, id);
            assertEquals(id, o.get("id").asText(), id);
            assertEquals(e.get("data").asText(), o.get("data").asText(), id);
            assertEquals(e.get("categoria").asText(), o.get("categoria").asText(), id);
            assertEquals(e.get("status").asText(), o.get("status").asText(), id);
            assertEquals(e.get("em_viagem").asBoolean(), o.get("em_viagem").asBoolean(), id);
            for (String campo : List.of("valor_original", "valor_aprovado", "valor_recusado")) {
                assertEquals(0, num(e, campo).compareTo(num(o, campo)), id + " " + campo);
            }
            if (e.get("limite_aplicado").isNull()) {
                assertTrue(o.get("limite_aplicado").isNull(), id + " limite_aplicado");
            } else {
                assertEquals(0, num(e, "limite_aplicado").compareTo(num(o, "limite_aplicado")), id + " limite");
            }
            JsonNode motivosE = e.get("motivos");
            JsonNode motivosO = o.get("motivos");
            assertEquals(motivosE.size(), motivosO.size(), id + " motivos");
            for (int m = 0; m < motivosE.size(); m++) {
                assertEquals(motivosE.get(m).get("codigo").asText(), motivosO.get(m).get("codigo").asText(), id);
                assertFalse(motivosO.get(m).get("descricao").asText().isBlank(), id + " descrição legível");
            }
            if (id.equals("d-007")) {
                // A spec (seção 4.2, DUPLICATA) manda citar o id da ocorrência preservada.
                assertTrue(motivosO.get(0).get("descricao").asText().contains("d-006"), id);
            }
        }
    }

    // ---- propriedades ------------------------------------------------------------------------

    @Test
    @DisplayName("RN-004/RN-013: para despesa de valor positivo, aprovado + recusado = original; a soma dos positivos é 1861,84 = 585,43 + 1276,41")
    void exemplo_oficial_propriedades_de_soma() {
        BigDecimal positivos = BigDecimal.ZERO;
        for (JsonNode r : obtido.get("resultados")) {
            BigDecimal original = num(r, "valor_original");
            if (original.signum() > 0) {
                positivos = positivos.add(original);
                assertEquals(0, original.compareTo(num(r, "valor_aprovado").add(num(r, "valor_recusado"))),
                        r.get("id").asText());
            }
        }
        assertEquals(0, new BigDecimal("1861.84").compareTo(positivos));
        assertEquals(0, positivos.compareTo(
                num(obtido.get("totais"), "total_aprovado").add(num(obtido.get("totais"), "total_recusado"))));
    }

    @Test
    @DisplayName("RN-011/RN-013: no arquivo gravado os valores saem com duas casas: 60.00 e 0.00, nunca 60 nem 0")
    void exemplo_oficial_duas_casas_no_texto() {
        String texto = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(Pattern.compile("\"valor_aprovado\"\\s*:\\s*60\\.00\\b").matcher(texto).find(), texto);
        assertTrue(Pattern.compile("\"valor_aprovado\"\\s*:\\s*0\\.00\\b").matcher(texto).find(), texto);
        assertTrue(Pattern.compile("\"valor_original\"\\s*:\\s*-45\\.00\\b").matcher(texto).find(), texto);
        assertTrue(Pattern.compile("\"valor_original\"\\s*:\\s*33\\.33\\b").matcher(texto).find(), texto);
        assertTrue(Pattern.compile("\"total_aprovado\"\\s*:\\s*585\\.43\\b").matcher(texto).find(), texto);
        assertTrue(Pattern.compile("\"total_recusado\"\\s*:\\s*1276\\.41\\b").matcher(texto).find(), texto);
        assertTrue(Pattern.compile("\"total_estornos_ignorados\"\\s*:\\s*-45\\.00\\b").matcher(texto).find(), texto);
        // Nenhum valor monetário com menos de duas casas.
        assertFalse(Pattern.compile(
                "\"(valor_original|valor_aprovado|valor_recusado|limite_aplicado|total_[a-z_]+)\"\\s*:\\s*-?\\d+(\\.\\d)?\\s*[,}\\n]")
                .matcher(texto).find(), texto);
    }

    @Test
    @DisplayName("RN-013: duas execuções sobre o mesmo exemplo geram o mesmo arquivo, byte a byte")
    void exemplo_oficial_duas_execucoes_mesmo_arquivo() throws IOException {
        Path outra = pasta.resolve("segunda execucao.json");
        int codigo = Cli.executar(
                new String[] {"calcular", "--input", EXEMPLO.toString(), "--output", outra.toString()},
                new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
        assertEquals(0, codigo);
        assertArrayEquals(bytes, Files.readAllBytes(outra));
    }

    @Test
    @DisplayName("RN-012: o exemplo do repositório não é alterado pela execução")
    void exemplo_oficial_entrada_intacta() throws IOException {
        byte[] antes = Files.readAllBytes(EXEMPLO);
        Path outra = pasta.resolve("terceira.json");
        Cli.executar(new String[] {"calcular", "--input", EXEMPLO.toString(), "--output", outra.toString()},
                new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8));
        assertArrayEquals(antes, Files.readAllBytes(EXEMPLO));
    }
}
