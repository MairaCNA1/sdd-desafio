package reembolso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * T-025: CLI, parte "uso" (plan.md, DT-007). Código 2 e mensagem em {@code stderr} para argumento
 * faltando, desconhecido ou repetido e comando diferente de {@code calcular}; nada criado em disco.
 * T-026: integração com leitor, núcleo e escritor e os códigos 0, 1 e 3 (seção final da classe).
 */
@Tag("DT-007")
class CliTest {

    private static final String USO = "Uso: java -jar motor-reembolso.jar calcular --input despesas.json --output resultado.json"
            + " [--politica politica.json] [--cambio cambio.json]";

    @TempDir
    Path pasta;

    private record Execucao(int codigo, String stderr) {}

    private static Execucao executar(String... args) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int codigo = Cli.executar(args, new PrintStream(bytes, true, StandardCharsets.UTF_8));
        return new Execucao(codigo, bytes.toString(StandardCharsets.UTF_8));
    }

    private static Stream<Arguments> usosIncorretos() {
        // Cada String[] é um único argumento do teste, não uma lista de argumentos.
        return casosDeUsoIncorreto().map(a -> Arguments.of((Object) a));
    }

    private static Stream<String[]> casosDeUsoIncorreto() {
        return Stream.of(
                new String[] {},
                new String[] {"calcular"},
                new String[] {"calcular", "--output", "resultado.json"},
                new String[] {"calcular", "--input", "despesas.json"},
                new String[] {"calcular", "--input"},
                new String[] {"calcular", "--output"},
                new String[] {"calcular", "--input", "--output", "resultado.json"},
                new String[] {"calcular", "--input", "despesas.json", "--output"},
                new String[] {"calcular", "--input", "despesas.json", "--output", "r.json", "--verbose"},
                new String[] {"calcular", "--input", "despesas.json", "--output", "r.json", "extra"},
                new String[] {"calcular", "--input=despesas.json", "--output=r.json"},
                new String[] {"calcular", "--input", "a.json", "--input", "b.json", "--output", "r.json"},
                new String[] {"calcular", "--input", "a.json", "--output", "r.json", "--output", "s.json"},
                new String[] {"calcular", "--input", "", "--output", "r.json"},
                new String[] {"calcular", "-i", "despesas.json", "-o", "r.json"},
                new String[] {"--input", "despesas.json", "--output", "r.json"},
                new String[] {"processar", "--input", "despesas.json", "--output", "r.json"},
                new String[] {"Calcular", "--input", "despesas.json", "--output", "r.json"},
                new String[] {"calcular", "--INPUT", "despesas.json", "--output", "r.json"});
    }

    @ParameterizedTest
    @MethodSource("usosIncorretos")
    @DisplayName("DT-007: uso incorreto (sem argumentos, sem --input, sem --output, opção desconhecida ou repetida, comando inexistente) → código 2 e mensagem de uso em stderr")
    void uso_incorreto_devolve_2_com_mensagem(String[] args) {
        Execucao e = executar(args);
        assertEquals(2, e.codigo(), String.join(" ", args));
        assertTrue(e.stderr().startsWith("Erro: "), e.stderr());
        assertTrue(e.stderr().contains(USO), e.stderr());
    }

    @Test
    @DisplayName("DT-007: a mensagem diz o que faltou ou o que não se reconheceu")
    void mensagem_explica_o_problema() {
        assertTrue(executar().stderr().contains("calcular"));
        assertTrue(executar("calcular", "--output", "r.json").stderr().contains("--input"));
        assertTrue(executar("calcular", "--input", "d.json").stderr().contains("--output"));
        assertTrue(executar("calcular", "--input", "d.json", "--output", "r.json", "--verbose").stderr()
                .contains("--verbose"));
        assertTrue(executar("processar", "--input", "d.json", "--output", "r.json").stderr()
                .contains("processar"));
        assertTrue(executar("calcular", "--input", "a", "--input", "b", "--output", "r").stderr()
                .contains("mais de uma vez"));
    }

    @Test
    @DisplayName("DT-007: o erro de uso não cria nenhum arquivo: nem a saída informada, nem outra coisa na pasta")
    void uso_incorreto_nao_cria_nada_em_disco() throws IOException {
        Path entrada = pasta.resolve("despesas.json");
        Path saida = pasta.resolve("resultado.json");
        Files.writeString(entrada, "{}", StandardCharsets.UTF_8);
        List<String[]> casos = List.of(
                new String[] {"calcular", "--input", entrada.toString()},
                new String[] {"calcular", "--output", saida.toString()},
                new String[] {"calcular", "--input", entrada.toString(), "--output", saida.toString(), "--x"},
                new String[] {"emitir", "--input", entrada.toString(), "--output", saida.toString()});
        for (String[] caso : casos) {
            assertEquals(2, executar(caso).codigo(), String.join(" ", caso));
        }
        assertFalse(Files.exists(saida));
        try (Stream<Path> arquivos = Files.list(pasta)) {
            assertEquals(List.of(entrada), arquivos.toList());
        }
        assertEquals("{}", Files.readString(entrada, StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("DT-007: o interpretador aceita as opções em qualquer ordem e com caminhos com espaço, sem tocar o disco")
    void argumentos_validos_sao_interpretados() {
        Argumentos a = Argumentos.interpretar(new String[] {
                "calcular", "--input", "minha pasta/despesas.json", "--output", "saida/resultado.json"});
        assertEquals(Path.of("minha pasta/despesas.json"), a.entrada());
        assertEquals(Path.of("saida/resultado.json"), a.saida());
        Argumentos b = Argumentos.interpretar(new String[] {
                "calcular", "--output", "r.json", "--input", "d.json"});
        assertEquals(Path.of("d.json"), b.entrada());
        assertEquals(Path.of("r.json"), b.saida());
        assertFalse(Files.exists(Path.of("minha pasta")));
    }

    // ---- integração: leitor + núcleo + escritor e códigos de saída (T-026) --------------------

    private static final String CABECALHO = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\","
            + "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"},";
    private static final String D_006 = "{\"id\":\"d-006\",\"data\":\"2026-07-09\",\"categoria\":\"alimentacao\","
            + "\"valor\":54.90,\"tem_nota_fiscal\":true,\"descricao\":\"Almoço com ação\"}";
    private static final String COWORKING = "{\"id\":\"d-005\",\"data\":\"2026-07-07\",\"categoria\":\"coworking\","
            + "\"valor\":89.00,\"tem_nota_fiscal\":true}";

    private Path pastaComEspaco() throws IOException {
        return Files.createDirectories(pasta.resolve("minha pasta de testes"));
    }

    private Path entrada(Path dir, String conteudo) throws IOException {
        Path arquivo = dir.resolve("despesas de julho.json");
        Files.write(arquivo, conteudo.getBytes(StandardCharsets.UTF_8));
        return arquivo;
    }

    private Execucao rodar(Path entrada, Path saida) {
        return executar("calcular", "--input", entrada.toString(), "--output", saida.toString());
    }

    @Test
    @DisplayName("DT-007/RN-013: entrada válida → código 0, arquivo gravado em UTF-8 com o resultado, nada em stderr; pasta com espaço no nome")
    @Tag("RN-013")
    void entrada_valida_devolve_0_e_grava() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[" + D_006 + "," + COWORKING + "]}");
        Path out = dir.resolve("resultado final.json");
        Execucao e = rodar(in, out);
        assertEquals(0, e.codigo(), e.stderr());
        assertEquals("", e.stderr());
        String saida = Files.readString(out, StandardCharsets.UTF_8);
        assertTrue(saida.contains("\"id\" : \"d-006\""), saida);
        assertTrue(saida.contains("\"valor_aprovado\" : 54.90"), saida);
        assertTrue(saida.contains("CATEGORIA_NAO_REEMBOLSAVEL"), saida);
        assertTrue(saida.contains("\"total_recusado\" : 89.00"), saida);
        assertFalse(saida.contains("UnsupportedOperationException"));
    }

    @Test
    @DisplayName("DT-007/RN-012/RN-013: despesas recusadas ainda são sucesso (código 0), e a entrada não é alterada")
    @Tag("RN-012")
    @Tag("RN-013")
    void despesa_recusada_nao_e_erro_e_entrada_fica_intacta() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[" + COWORKING + ",{\"id\":\"x\"}]}");
        byte[] antes = Files.readAllBytes(in);
        Path out = dir.resolve("r.json");
        assertEquals(0, rodar(in, out).codigo());
        assertTrue(Files.readString(out, StandardCharsets.UTF_8).contains("DADOS_INVALIDOS"));
        assertTrue(java.util.Arrays.equals(antes, Files.readAllBytes(in)));
    }

    @Test
    @DisplayName("DT-007/RN-012/PD-7: despesas: [] → código 0 e arquivo gravado com resultados vazio")
    @Tag("RN-012")
    void lista_vazia_devolve_0_e_grava() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[]}");
        Path out = dir.resolve("r.json");
        Execucao e = rodar(in, out);
        assertEquals(0, e.codigo(), e.stderr());
        String saida = Files.readString(out, StandardCharsets.UTF_8);
        assertTrue(saida.contains("\"resultados\" : [ ]"), saida);
        assertTrue(saida.contains("\"total_aprovado\" : 0.00"), saida);
    }

    @Test
    @DisplayName("DT-007/RN-012: arquivo de entrada inexistente → código 1, mensagem legível e nenhuma saída")
    @Tag("RN-012")
    void entrada_inexistente_devolve_1() throws IOException {
        Path dir = pastaComEspaco();
        Path out = dir.resolve("r.json");
        Execucao e = rodar(dir.resolve("nao-existe.json"), out);
        assertEquals(1, e.codigo());
        assertTrue(e.stderr().contains("nao-existe.json"), e.stderr());
        assertFalse(Files.exists(out));
    }

    private static Stream<String> entradasInvalidas() {
        String periodoOk = "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}";
        return Stream.of(
                "isto não é json",
                "",
                "{\"colaborador\":{\"id\":\"c-1\"},",
                "{\"colaborador\":{\"id\":\"c-1\"},\"colaborador\":{\"id\":\"c-2\"}," + periodoOk + ",\"despesas\":[]}",
                "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"julho\",\"inicio\":\"2026-07-01\","
                        + "\"fim\":\"2026-07-31\"},\"despesas\":[]}",
                "{\"colaborador\":{\"id\":123}," + periodoOk + ",\"despesas\":[]}",
                "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":\"2026-07\",\"despesas\":[]}",
                "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-31\","
                        + "\"fim\":\"2026-07-01\"},\"despesas\":[]}",
                "{\"colaborador\":{\"id\":\"c-1\"}," + periodoOk + "}",
                "{\"colaborador\":{\"id\":\"c-1\"}," + periodoOk + ",\"despesas\":[]} lixo");
    }

    @ParameterizedTest
    @MethodSource("entradasInvalidas")
    @DisplayName("DT-007/RN-012/PD-4/PD-5: JSON ilegível, chave repetida, competência inválida, colaborador.id numérico, periodo não objeto, período invertido → código 1 e nenhuma saída criada")
    @Tag("RN-012")
    void entrada_invalida_devolve_1_sem_saida(String conteudo) throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, conteudo);
        byte[] antes = Files.readAllBytes(in);
        Path out = dir.resolve("r.json");
        Execucao e = rodar(in, out);
        assertEquals(1, e.codigo(), conteudo + " -> " + e.stderr());
        assertTrue(e.stderr().startsWith("Erro na entrada: "), e.stderr());
        assertFalse(e.stderr().contains("\tat "), "sem pilha de chamadas");
        assertFalse(Files.exists(out));
        assertTrue(java.util.Arrays.equals(antes, Files.readAllBytes(in)));
    }

    @Test
    @DisplayName("DT-007/RN-012: arquivo que não é UTF-8 válido → código 1 e nenhuma saída")
    @Tag("RN-012")
    void entrada_fora_de_utf8_devolve_1() throws IOException {
        Path dir = pastaComEspaco();
        Path in = dir.resolve("latin1.json");
        Files.write(in, new byte[] {'{', (byte) 0xE7, '}'});
        Path out = dir.resolve("r.json");
        assertEquals(1, rodar(in, out).codigo());
        assertFalse(Files.exists(out));
    }

    @Test
    @DisplayName("DT-007: diretório de saída inexistente → código 3, mensagem legível sem pilha, e nada criado")
    void diretorio_de_saida_inexistente_devolve_3() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[" + D_006 + "]}");
        Path out = dir.resolve("nao existe").resolve("r.json");
        Execucao e = rodar(in, out);
        assertEquals(3, e.codigo());
        assertTrue(e.stderr().startsWith("Erro ao gravar a saída"), e.stderr());
        assertFalse(e.stderr().contains("\tat "));
        assertFalse(Files.exists(out.getParent()));
    }

    @Test
    @DisplayName("DT-007: --output apontando para um diretório → código 3")
    void saida_que_e_diretorio_devolve_3() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[" + D_006 + "]}");
        Path destino = Files.createDirectories(dir.resolve("e-um-diretorio"));
        assertEquals(3, rodar(in, destino).codigo());
    }

    @Test
    @DisplayName("DT-007/DT-006: saída existente é sobrescrita por inteiro, sem sobrar conteúdo antigo")
    void saida_existente_e_sobrescrita() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[]}");
        Path out = dir.resolve("r.json");
        Files.writeString(out, "x".repeat(100_000), StandardCharsets.UTF_8);
        assertEquals(0, rodar(in, out).codigo());
        String saida = Files.readString(out, StandardCharsets.UTF_8);
        assertFalse(saida.contains("xxxx"));
        assertTrue(saida.startsWith("{"));
        assertTrue(saida.endsWith("}\n"));
    }

    @Test
    @DisplayName("DT-007/DT-006: erro de entrada não apaga nem altera uma saída que já existia")
    void erro_de_entrada_preserva_saida_anterior() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, "isto não é json");
        Path out = dir.resolve("r.json");
        Files.writeString(out, "resultado antigo", StandardCharsets.UTF_8);
        assertEquals(1, rodar(in, out).codigo());
        assertEquals("resultado antigo", Files.readString(out, StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("DT-007/DT-006: duas execuções com a mesma entrada gravam arquivos idênticos byte a byte")
    void duas_execucoes_gravam_o_mesmo_arquivo() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[" + D_006 + "," + COWORKING + "]}");
        Path um = dir.resolve("um.json");
        Path dois = dir.resolve("dois.json");
        assertEquals(0, rodar(in, um).codigo());
        assertEquals(0, rodar(in, dois).codigo());
        assertTrue(java.util.Arrays.equals(Files.readAllBytes(um), Files.readAllBytes(dois)));
    }

    @Test
    @DisplayName("DT-007: --output igual a --input → código 2 (uso incorreto) e a entrada fica intacta")
    void saida_igual_a_entrada_devolve_2() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[]}");
        byte[] antes = Files.readAllBytes(in);
        Execucao e = rodar(in, in);
        assertEquals(2, e.codigo());
        assertTrue(e.stderr().contains(USO), e.stderr());
        assertTrue(java.util.Arrays.equals(antes, Files.readAllBytes(in)));
    }

    @Test
    @DisplayName("DT-007: StackOverflowError (JSON muito aninhado ou recursão) → código 3, sem pilha e sem saída")
    void estouro_de_pilha_devolve_3_sem_saida() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[]}");
        Path out = dir.resolve("r.json");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int codigo = Cli.executar(
                new String[] {"calcular", "--input", in.toString(), "--output", out.toString()},
                new PrintStream(bytes, true, StandardCharsets.UTF_8),
                bruta -> {
                    throw new StackOverflowError();
                });
        String stderr = bytes.toString(StandardCharsets.UTF_8);
        assertEquals(3, codigo);
        assertTrue(stderr.contains("Erro interno inesperado"), stderr);
        assertFalse(stderr.contains("\tat "));
        assertFalse(Files.exists(out));
    }

    @Test
    @DisplayName("DT-007: exceção inesperada no cálculo → código 3, mensagem curta sem pilha e nenhuma saída criada")
    void erro_interno_devolve_3_sem_saida() throws IOException {
        Path dir = pastaComEspaco();
        Path in = entrada(dir, CABECALHO + "\"despesas\":[]}");
        Path out = dir.resolve("r.json");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int codigo = Cli.executar(
                new String[] {"calcular", "--input", in.toString(), "--output", out.toString()},
                new PrintStream(bytes, true, StandardCharsets.UTF_8),
                bruta -> {
                    throw new IllegalStateException("falha simulada");
                });
        String stderr = bytes.toString(StandardCharsets.UTF_8);
        assertEquals(3, codigo);
        assertTrue(stderr.contains("Erro interno inesperado"), stderr);
        assertTrue(stderr.contains("falha simulada"), stderr);
        assertFalse(stderr.contains("\tat "));
        assertFalse(Files.exists(out));
    }
}
