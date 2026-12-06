package reembolso.nucleo;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Período de apuração, copiado da entrada para a saída (spec 1.4, seção 4.2).
 *
 * <p>Só dados; a validação ({@code inicio} não posterior a {@code fim}, mês válido) é da T-007.
 */
public record Periodo(YearMonth competencia, LocalDate inicio, LocalDate fim) {

    public Periodo {
        Objects.requireNonNull(competencia, "competencia");
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
    }
}
