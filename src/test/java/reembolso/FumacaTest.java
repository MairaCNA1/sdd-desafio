package reembolso;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;

/**
 * Teste de fumaça da T-001: só prova que o JUnit 5 roda. Não testa regra de negócio. Desde a T-025
 * o {@code main} termina a JVM com {@code System.exit}, então o teste não o chama: confere que a
 * classe existe e que a {@link Cli}, que ele usa, responde sem lançar exceção.
 */
class FumacaTest {

    @Test
    void build_e_junit_funcionam() {
        assertNotNull(Main.class);
        assertDoesNotThrow(() -> Cli.executar(new String[0], new PrintStream(new ByteArrayOutputStream())));
    }
}
