package reembolso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T-039: aceite de ponta a ponta, pela CLI, dos arquivos do envelope (spec 2.0, seção 7.3). Os JSONs
 * esperados em {@code src/test/resources} foram escritos à mão a partir das tabelas 7.3.1 a 7.3.3, nunca
 * gerados pelo programa. Compara cada campo de cada despesa (inclusive a presença ou ausência dos
 * campos de câmbio), os códigos dos motivos e dos avisos e os totais; as descrições não são comparadas.
 */
@Tag("RN-014")
@Tag("RN-015")
@Tag("RN-016")
@Tag("RN-013")
@Tag("AMB-026")
@Tag("AMB-030")
@Tag("AMB-037")
class EnvelopeV4Test {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Path ENVELOPE = Path.of("exemplos", "envelope");
    private static final Path POLITICA = ENVELOPE.resolve("politica-v4.json");
    private static final Path CAMBIO = ENVELOPE.resolve("cambio.json");
    private static final Path OFICIAL = Path.of("exemplos", "despesas-exemplo.json");

    @TempDir
    Path pasta;

    private byte[] rodar(String nome, String... args) throws IOException {
        Path saida = pasta.resolve(nome);
        List<String> todos = new ArrayList<>(List.of("calcular"));
        todos.addAll(List.of(args));
        todos.add("--output");
        todos.add(saida.toString());
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int codigo = Cli.executar(todos.toArray(String[]::new), new PrintStream(err, true, StandardCharsets.UTF_8));
        assertEquals(0, codigo, err.toString(StandardCharsets.UTF_8));
        assertEquals("", err.toString(StandardCharsets.UTF_8));
        return Files.readAllBytes(saida);
    }

    private static JsonNode esperado(String recurso) throws IOException {
        try (InputStream in = EnvelopeV4Test.class.getResourceAsStream(recurso)) {
            assertNotNull(in, "recurso de teste ausente: " + recurso);
            return MAPPER.readTree(in);
        }
    }

    private static List<String> codigos(JsonNode lista) {
        List<String> codigos = new ArrayList<>();
        lista.forEach(m -> codigos.add(m.get("codigo").asText()));
        return codigos;
    }

    private static List<String> nomes(JsonNode no) {
        List<String> nomes = new ArrayList<>();
        no.fieldNames().forEachRemaining(nomes::add);
        return nomes;
    }

    /** Dois campos iguais: números por valor (compareTo), o resto pelo valor JSON. */
    private static void igual(JsonNode esperado, JsonNode obtido, String onde) {
        if (esperado.isNumber()) {
            assertTrue(obtido != null && obtido.isNumber(), onde + " deve ser número, veio " + obtido);
            assertEquals(0, esperado.decimalValue().compareTo(obtido.decimalValue()),
                    onde + ": esperado " + esperado + " e veio " + obtido);
        } else {
            assertEquals(esperado, obtido, onde);
        }
    }

    private static void conferir(JsonNode esperado, byte[] bytes) throws IOException {
        JsonNode obtido = MAPPER.readTree(bytes);
        assertEquals(esperado.get("colaborador"), obtido.get("colaborador"), "colaborador");
        assertEquals(esperado.get("periodo"), obtido.get("periodo"), "periodo");
        assertEquals(codigos(esperado.get("avisos")), codigos(obtido.get("avisos")), "avisos");

        JsonNode esperadas = esperado.get("resultados");
        JsonNode obtidas = obtido.get("resultados");
        assertEquals(esperadas.size(), obtidas.size(), "quantidade de resultados");
        for (int i = 0; i < esperadas.size(); i++) {
            JsonNode e = esperadas.get(i);
            JsonNode o = obtidas.get(i);
            String id = e.get("id").asText();
            assertEquals(id, o.get("id").asText(), "ordem das despesas na posição " + i);
            // Mesmos campos: nem a mais (câmbio em BRL) nem a menos.
            assertEquals(nomes(e).stream().sorted().toList(), nomes(o).stream().sorted().toList(),
                    id + ": conjunto de campos");
            for (String campo : nomes(e)) {
                if (campo.equals("motivos")) {
                    assertEquals(codigos(e.get(campo)), codigos(o.get(campo)), id + ": motivos");
                } else {
                    igual(e.get(campo), o.get(campo), id + "." + campo);
                }
            }
        }
        JsonNode totaisEsperados = esperado.get("totais");
        for (String campo : nomes(totaisEsperados)) {
            igual(totaisEsperados.get(campo), obtido.get("totais").get(campo), "totais." + campo);
        }
        assertEquals(nomes(totaisEsperados).stream().sorted().toList(),
                nomes(obtido.get("totais")).stream().sorted().toList(), "campos de totais");
    }

    @Test
    @DisplayName("RN-014/RN-015/RN-016 (7.3.2): despesas-envelope.json em CC-COMERCIAL, com política e câmbio do envelope")
    void envelope_cc_comercial() throws IOException {
        byte[] saida = rodar("envelope.json", "--input", ENVELOPE.resolve("despesas-envelope.json").toString(),
                "--politica", POLITICA.toString(), "--cambio", CAMBIO.toString());
        conferir(esperado("/envelope-esperado.json"), saida);
        // Forma do texto: duas casas nos valores em reais; a taxa como está no arquivo de câmbio.
        String texto = new String(saida, StandardCharsets.UTF_8);
        assertTrue(texto.contains("\"valor_aprovado\" : 85.26"), texto);
        assertTrue(texto.contains("\"valor_na_moeda\" : 14.50"), texto);
        assertTrue(texto.contains("\"taxa_cambio\" : 5.50"), texto);
        assertTrue(texto.contains("\"total_estornos_ignorados\" : 0.00"), texto);
    }

    @Test
    @DisplayName("RN-014/RN-015 (7.3.3): centro desconhecido usa a política padrão e traz um aviso")
    void envelope_cc_desconhecido() throws IOException {
        byte[] saida = rodar("desconhecido.json",
                "--input", ENVELOPE.resolve("despesas-envelope-cc-desconhecido.json").toString(),
                "--politica", POLITICA.toString(), "--cambio", CAMBIO.toString());
        conferir(esperado("/envelope-cc-desconhecido-esperado.json"), saida);
    }

    @Test
    @DisplayName("RN-014 (7.3.1): exemplo oficial com a política v4, sem câmbio (AMB-037)")
    void exemplo_oficial_com_v4() throws IOException {
        byte[] saida = rodar("oficial-v4.json", "--input", OFICIAL.toString(), "--politica", POLITICA.toString());
        conferir(esperado("/exemplo-oficial-v4-esperado.json"), saida);
    }

    @Test
    @DisplayName("RN-013: a saída do envelope é a mesma com as opções em outra ordem, byte a byte")
    void deterministico_com_opcoes_em_outra_ordem() throws IOException {
        Path despesas = ENVELOPE.resolve("despesas-envelope.json");
        byte[] a = rodar("a.json", "--input", despesas.toString(), "--politica", POLITICA.toString(),
                "--cambio", CAMBIO.toString());
        byte[] b = rodar("b.json", "--cambio", CAMBIO.toString(), "--politica", POLITICA.toString(),
                "--input", despesas.toString());
        assertTrue(java.util.Arrays.equals(a, b));
    }

    @Test
    @DisplayName("Seção 7.1: sem as opções o exemplo oficial continua sem campos de câmbio e sem avisos (a igualdade com a 7.1 é do ExemploOficialTest)")
    void regressao_do_exemplo_oficial_sem_opcoes() throws IOException {
        byte[] saida = rodar("oficial.json", "--input", OFICIAL.toString());
        JsonNode obtido = MAPPER.readTree(saida);
        assertEquals(0, obtido.get("avisos").size());
        assertEquals(14, obtido.get("resultados").size());
        assertEquals(0, new java.math.BigDecimal("585.43").compareTo(obtido.get("totais").get("total_aprovado").decimalValue()));
        obtido.get("resultados").forEach(r -> assertTrue(!r.has("moeda") && !r.has("taxa_cambio")));
    }
}
