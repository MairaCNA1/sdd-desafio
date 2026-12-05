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
 * A parte de integração (códigos 0, 1 e 3) é da T-026.
 */
@Tag("DT-007")
class CliTest {

    private static final String USO = "Uso: java -jar motor-reembolso.jar calcular --input despesas.json --output resultado.json";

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
}
