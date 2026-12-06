package reembolso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * T-038: CLI com {@code --politica} e {@code --cambio} (plan.md, DT-007; spec 2.0, AMB-036, RN-012).
 * A conferência despesa a despesa dos resultados do envelope é da T-039; aqui só o contrato da linha de
 * comando (códigos de saída, arquivos lidos antes, nada gravado em erro) e os totais das tabelas 7.3.
 */
@Tag("DT-007")
@Tag("AMB-036")
class CliEnvelopeTest {

    private static final Path ENVELOPE = Path.of("exemplos", "envelope");
    private static final Path POLITICA = ENVELOPE.resolve("politica-v4.json");
    private static final Path CAMBIO = ENVELOPE.resolve("cambio.json");
    private static final Path DESPESAS = ENVELOPE.resolve("despesas-envelope.json");
    private static final Path DESCONHECIDO = ENVELOPE.resolve("despesas-envelope-cc-desconhecido.json");
    private static final Path OFICIAL = Path.of("exemplos", "despesas-exemplo.json");

    @TempDir
    Path pasta;

    private record Execucao(int codigo, String stderr) {}

    private static Execucao executar(String... args) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int codigo = Cli.executar(args, new PrintStream(bytes, true, StandardCharsets.UTF_8));
        return new Execucao(codigo, bytes.toString(StandardCharsets.UTF_8));
    }

    private static String s(Path p) {
        return p.toString();
    }

    private String lerSaida(Path saida) throws IOException {
        return Files.readString(saida, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("AMB-036: política v4 e câmbio do envelope → código 0, totais da tabela 7.3.2 (1143,26 aprovado, 1314,26 recusado)")
    @Tag("RN-014")
    @Tag("RN-015")
    void envelope_com_as_duas_opcoes() throws IOException {
        Path out = pasta.resolve("r.json");
        Execucao e = executar("calcular", "--input", s(DESPESAS), "--politica", s(POLITICA), "--cambio", s(CAMBIO),
                "--output", s(out));
        assertEquals(0, e.codigo(), e.stderr());
        assertEquals("", e.stderr());
        String saida = lerSaida(out);
        assertTrue(saida.contains("\"total_aprovado\" : 1143.26"), saida);
        assertTrue(saida.contains("\"total_recusado\" : 1314.26"), saida);
        assertTrue(saida.contains("\"taxa_cambio\""), saida);
        assertFalse(saida.contains("CENTRO_CUSTO_SEM_POLITICA"), saida);
    }

    @Test
    @Tag("RN-012")
    @DisplayName("AMB-036: as opções valem em qualquer ordem e o caminho pode ter espaço")
    void qualquer_ordem_e_caminho_com_espaco() throws IOException {
        Path dir = Files.createDirectories(pasta.resolve("minha pasta"));
        Path politica = Files.copy(POLITICA, dir.resolve("política v4.json"));
        Path cambio = Files.copy(CAMBIO, dir.resolve("câmbio do mês.json"));
        Path um = dir.resolve("um.json");
        Path dois = dir.resolve("dois.json");
        assertEquals(0, executar("calcular", "--cambio", s(cambio), "--output", s(um), "--politica", s(politica),
                "--input", s(DESPESAS)).codigo());
        assertEquals(0, executar("calcular", "--input", s(DESPESAS), "--politica", s(POLITICA), "--cambio",
                s(CAMBIO), "--output", s(dois)).codigo());
        assertTrue(java.util.Arrays.equals(Files.readAllBytes(um), Files.readAllBytes(dois)));
    }

    @Test
    @DisplayName("RN-014: centro desconhecido usa o padrão e avisa; totais da tabela 7.3.3 (373,76 e 250,00)")
    @Tag("RN-014")
    void centro_desconhecido() throws IOException {
        Path out = pasta.resolve("r.json");
        Execucao e = executar("calcular", "--input", s(DESCONHECIDO), "--politica", s(POLITICA), "--cambio",
                s(CAMBIO), "--output", s(out));
        assertEquals(0, e.codigo(), e.stderr());
        String saida = lerSaida(out);
        assertTrue(saida.contains("CENTRO_CUSTO_SEM_POLITICA"), saida);
        assertTrue(saida.contains("\"total_aprovado\" : 373.76"), saida);
        assertTrue(saida.contains("\"total_recusado\" : 250.00"), saida);
    }

    @Test
    @Tag("AMB-037")
    @DisplayName("AMB-036/AMB-037: sem as opções a saída não ganha campos novos (a igualdade com a seção 7.1 é do ExemploOficialTest); com a v4 o resultado muda (351,43)")
    void exemplo_oficial_com_e_sem_opcoes() throws IOException {
        Path semOpcoes = pasta.resolve("sem.json");
        Path comV4 = pasta.resolve("v4.json");
        assertEquals(0, executar("calcular", "--input", s(OFICIAL), "--output", s(semOpcoes)).codigo());
        assertEquals(0, executar("calcular", "--input", s(OFICIAL), "--politica", s(POLITICA), "--cambio", s(CAMBIO),
                "--output", s(comV4)).codigo());
        String v3 = lerSaida(semOpcoes);
        assertFalse(v3.contains("taxa_cambio"), "saída da 1.4 sem campos de câmbio");
        assertFalse(v3.contains("CENTRO_CUSTO_SEM_POLITICA"));
        assertTrue(lerSaida(comV4).contains("\"total_aprovado\" : 351.43"));
        assertNotEquals(v3, lerSaida(comV4));
    }

    @Test
    @DisplayName("AMB-036: só --cambio, sem --politica: despesa em EUR é convertida e os limites são os da v3")
    @Tag("RN-015")
    void so_cambio() throws IOException {
        Path out = pasta.resolve("r.json");
        Execucao e = executar("calcular", "--input", s(DESPESAS), "--cambio", s(CAMBIO), "--output", s(out));
        assertEquals(0, e.codigo(), e.stderr());
        assertTrue(lerSaida(out).contains("\"taxa_cambio\""));
    }

    @Test
    @DisplayName("AMB-036: sem --cambio, despesa em moeda estrangeira → COTACAO_INDISPONIVEL (código 0)")
    @Tag("RN-015")
    void so_politica_sem_cambio() throws IOException {
        Path out = pasta.resolve("r.json");
        Execucao e = executar("calcular", "--input", s(DESPESAS), "--politica", s(POLITICA), "--output", s(out));
        assertEquals(0, e.codigo(), e.stderr());
        assertTrue(lerSaida(out).contains("COTACAO_INDISPONIVEL"));
    }

    @Test
    @DisplayName("AMB-036/RN-012: política inexistente → código 1, mensagem com o arquivo e nenhuma saída")
    @Tag("RN-012")
    void politica_inexistente() {
        Path out = pasta.resolve("r.json");
        Execucao e = executar("calcular", "--input", s(DESPESAS), "--politica", s(pasta.resolve("nao-existe.json")),
                "--output", s(out));
        assertEquals(1, e.codigo());
        assertTrue(e.stderr().startsWith("Erro na entrada: "), e.stderr());
        assertTrue(e.stderr().contains("nao-existe.json"), e.stderr());
        assertFalse(e.stderr().contains("\tat "));
        assertFalse(Files.exists(out));
    }

    @Test
    @DisplayName("AMB-036/RN-012: câmbio inexistente → código 1, mensagem com o arquivo e nenhuma saída")
    @Tag("RN-012")
    void cambio_inexistente() {
        Path out = pasta.resolve("r.json");
        Execucao e = executar("calcular", "--input", s(DESPESAS), "--cambio", s(pasta.resolve("sem-cambio.json")),
                "--output", s(out));
        assertEquals(1, e.codigo());
        assertTrue(e.stderr().contains("sem-cambio.json"), e.stderr());
        assertFalse(Files.exists(out));
    }

    @Test
    @DisplayName("AMB-036/RN-012: política ilegível ou inválida → código 1, saída anterior preservada")
    @Tag("RN-012")
    void politica_invalida() throws IOException {
        for (String conteudo : new String[] {"isto não é json", "", "{}", "[]"}) {
            Path ruim = pasta.resolve("politica-ruim.json");
            Files.writeString(ruim, conteudo, StandardCharsets.UTF_8);
            Path out = pasta.resolve("r.json");
            Files.writeString(out, "resultado antigo", StandardCharsets.UTF_8);
            Execucao e = executar("calcular", "--input", s(DESPESAS), "--politica", s(ruim), "--output", s(out));
            assertEquals(1, e.codigo(), conteudo + " -> " + e.stderr());
            assertTrue(e.stderr().contains("política"), e.stderr());
            assertEquals("resultado antigo", lerSaida(out));
        }
    }

    @Test
    @DisplayName("AMB-036/RN-012: câmbio ilegível ou inválido → código 1, saída anterior preservada")
    @Tag("RN-012")
    void cambio_invalido() throws IOException {
        for (String conteudo : new String[] {"isto não é json", "", "[]"}) {
            Path ruim = pasta.resolve("cambio-ruim.json");
            Files.writeString(ruim, conteudo, StandardCharsets.UTF_8);
            Path out = pasta.resolve("r.json");
            Files.writeString(out, "resultado antigo", StandardCharsets.UTF_8);
            Execucao e = executar("calcular", "--input", s(DESPESAS), "--cambio", s(ruim), "--output", s(out));
            assertEquals(1, e.codigo(), conteudo + " -> " + e.stderr());
            assertTrue(e.stderr().contains("câmbio"), e.stderr());
            assertEquals("resultado antigo", lerSaida(out));
        }
    }

    @Test
    @DisplayName("AMB-036/RN-012: política e câmbio são lidos antes da entrada: com tudo inválido, o erro cita a política; depois o câmbio")
    @Tag("RN-012")
    void politica_e_cambio_sao_lidos_antes_da_entrada() throws IOException {
        Path entradaRuim = pasta.resolve("entrada-ruim.json");
        Files.writeString(entradaRuim, "isto não é json", StandardCharsets.UTF_8);
        Path ruim = pasta.resolve("ruim.json");
        Files.writeString(ruim, "isto não é json", StandardCharsets.UTF_8);
        Path out = pasta.resolve("r.json");
        Execucao a = executar("calcular", "--input", s(entradaRuim), "--politica", s(ruim), "--cambio", s(ruim),
                "--output", s(out));
        assertEquals(1, a.codigo());
        assertTrue(a.stderr().contains("política"), a.stderr());
        Execucao b = executar("calcular", "--input", s(entradaRuim), "--cambio", s(ruim), "--output", s(out));
        assertEquals(1, b.codigo());
        assertTrue(b.stderr().contains("câmbio"), b.stderr());
        assertFalse(Files.exists(out));
    }

    @Test
    @DisplayName("DT-007: política válida mas entrada inválida → código 1 e nenhuma saída")
    void entrada_invalida_com_politica_valida() throws IOException {
        Path in = pasta.resolve("ruim.json");
        Files.writeString(in, "isto não é json", StandardCharsets.UTF_8);
        Path out = pasta.resolve("r.json");
        assertEquals(1, executar("calcular", "--input", s(in), "--politica", s(POLITICA), "--output", s(out))
                .codigo());
        assertFalse(Files.exists(out));
    }

    @Test
    @DisplayName("DT-007: uso incorreto com as opções novas (sem valor, repetida, valor vazio) → código 2 e nada criado")
    void uso_incorreto_das_opcoes_novas() {
        Path out = pasta.resolve("r.json");
        String[][] casos = {
            {"calcular", "--input", s(DESPESAS), "--output", s(out), "--politica"},
            {"calcular", "--input", s(DESPESAS), "--output", s(out), "--cambio"},
            {"calcular", "--input", s(DESPESAS), "--politica", "--output", s(out)},
            {"calcular", "--input", s(DESPESAS), "--output", s(out), "--politica", s(POLITICA), "--politica", s(POLITICA)},
            {"calcular", "--input", s(DESPESAS), "--output", s(out), "--cambio", s(CAMBIO), "--cambio", s(CAMBIO)},
            {"calcular", "--input", s(DESPESAS), "--output", s(out), "--politica", ""},
            {"calcular", "--input", s(DESPESAS), "--output", s(out), "--politica=" + s(POLITICA)},
        };
        for (String[] caso : casos) {
            Execucao e = executar(caso);
            assertEquals(2, e.codigo(), String.join(" ", caso));
            assertTrue(e.stderr().contains("[--politica politica.json] [--cambio cambio.json]"), e.stderr());
            assertFalse(Files.exists(out));
        }
    }

    @Test
    @DisplayName("DT-007: --output igual a --politica ou a --cambio → código 2 e o arquivo lido fica intacto")
    void saida_igual_a_politica_ou_cambio() throws IOException {
        Path politica = Files.copy(POLITICA, pasta.resolve("politica.json"));
        Path cambio = Files.copy(CAMBIO, pasta.resolve("cambio.json"));
        byte[] p = Files.readAllBytes(politica);
        byte[] c = Files.readAllBytes(cambio);
        Execucao a = executar("calcular", "--input", s(DESPESAS), "--politica", s(politica), "--cambio", s(cambio),
                "--output", s(politica));
        Execucao b = executar("calcular", "--input", s(DESPESAS), "--politica", s(politica), "--cambio", s(cambio),
                "--output", s(cambio));
        assertEquals(2, a.codigo(), a.stderr());
        assertEquals(2, b.codigo(), b.stderr());
        assertTrue(a.stderr().contains("--politica"), a.stderr());
        assertTrue(b.stderr().contains("--cambio"), b.stderr());
        assertTrue(java.util.Arrays.equals(p, Files.readAllBytes(politica)));
        assertTrue(java.util.Arrays.equals(c, Files.readAllBytes(cambio)));
    }

    @Test
    @DisplayName("RN-013: duas execuções com os mesmos arquivos gravam saídas idênticas byte a byte")
    @Tag("RN-013")
    void deterministico() throws IOException {
        Path um = pasta.resolve("um.json");
        Path dois = pasta.resolve("dois.json");
        String[] base = {"calcular", "--input", s(DESPESAS), "--politica", s(POLITICA), "--cambio", s(CAMBIO)};
        for (Path out : new Path[] {um, dois}) {
            String[] args = java.util.Arrays.copyOf(base, base.length + 2);
            args[base.length] = "--output";
            args[base.length + 1] = s(out);
            assertEquals(0, executar(args).codigo());
        }
        assertTrue(java.util.Arrays.equals(Files.readAllBytes(um), Files.readAllBytes(dois)));
    }
}
