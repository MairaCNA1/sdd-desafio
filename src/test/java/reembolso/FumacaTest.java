package reembolso;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

/** Teste de fumaça da T-001: só prova que o JUnit 5 roda. Não testa regra de negócio. */
class FumacaTest {

    @Test
    void build_e_junit_funcionam() {
        assertDoesNotThrow(() -> Main.main(new String[0]));
    }
}
