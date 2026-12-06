package reembolso.nucleo;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Contagens e totais do resultado (spec 1.4, seção 4.2). Só dados: o cálculo e a conferência de
 * consistência entre as contagens e as linhas são da T-022 (RN-013).
 */
public record Totais(
        int quantidadeDespesas,
        int aprovadasIntegralmente,
        int aprovadasParcialmente,
        int recusadas,
        BigDecimal totalAprovado,
        BigDecimal totalRecusado,
        BigDecimal totalEstornosIgnorados) {

    public Totais {
        if (quantidadeDespesas < 0
                || aprovadasIntegralmente < 0
                || aprovadasParcialmente < 0
                || recusadas < 0) {
            throw new IllegalArgumentException("contagens não podem ser negativas");
        }
        Objects.requireNonNull(totalAprovado, "totalAprovado");
        Objects.requireNonNull(totalRecusado, "totalRecusado");
        Objects.requireNonNull(totalEstornosIgnorados, "totalEstornosIgnorados");
    }
}
