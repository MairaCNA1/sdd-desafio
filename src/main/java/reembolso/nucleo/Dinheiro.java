package reembolso.nucleo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Arredondamento monetário único do núcleo (T-004; RN-011, AMB-014, PD-6; plan.md, DT-004).
 *
 * <p>Todo valor monetário da entrada passa por {@link #arredondar(BigDecimal)} uma vez, no
 * passo 1, antes de qualquer outra regra. Só {@link BigDecimal}: nunca {@code double} nem
 * {@code float}.
 */
public final class Dinheiro {

    /** Casas decimais de todo valor monetário. */
    public static final int ESCALA = 2;

    private Dinheiro() {}

    /**
     * Arredonda para duas casas decimais, metade para cima ({@link RoundingMode#HALF_UP}).
     *
     * <p>Em valor negativo o empate se afasta do zero, porque o {@code HALF_UP} do
     * {@link BigDecimal} se aplica ao valor absoluto: −0,005 vira −0,01 e −33,335 vira −33,34. O
     * sinal é preservado; valor que arredonda para zero vira 0,00 (a recusa por valor zero é
     * regra posterior, RN-012). Ignora a escala de entrada: {@code 60}, {@code 6E+1} e
     * {@code 60.000} dão 60,00.
     *
     * @return valor equivalente, sempre com escala 2
     */
    public static BigDecimal arredondar(BigDecimal valor) {
        Objects.requireNonNull(valor, "valor");
        return valor.setScale(ESCALA, RoundingMode.HALF_UP);
    }
}
