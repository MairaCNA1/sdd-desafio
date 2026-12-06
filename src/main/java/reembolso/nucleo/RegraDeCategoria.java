package reembolso.nucleo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Regra de uma categoria numa política: limite base e periodicidade (spec 2.0, seção 4.3, AMB-026,
 * AMB-028; plan.md, DT-013; T-031). Limite {@code 0.00} significa "não reembolsável".
 *
 * @param limite ≥ 0, no máximo duas casas; guardado em escala 2
 */
public record RegraDeCategoria(BigDecimal limite, Periodicidade periodicidade) {

    public RegraDeCategoria {
        Objects.requireNonNull(limite, "limite");
        Objects.requireNonNull(periodicidade, "periodicidade");
        if (limite.signum() < 0) {
            throw new IllegalArgumentException("limite não pode ser negativo");
        }
        try {
            limite = limite.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("limite deve ter no máximo duas casas decimais", e);
        }
    }

    /** Verdadeiro quando a categoria é reembolsável (limite maior que zero, AMB-026). */
    public boolean reembolsavel() {
        return limite.signum() > 0;
    }
}
