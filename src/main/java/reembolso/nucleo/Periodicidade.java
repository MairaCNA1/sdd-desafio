package reembolso.nucleo;

import java.util.Locale;
import java.util.Optional;

/**
 * Como o limite de uma categoria vale (spec 2.0, seção 4.3, AMB-028; plan.md, DT-013; T-031).
 *
 * <ul>
 *   <li>{@link #DIA}: saldo diário compartilhado por data (RN-001, RN-002, RN-016);
 *   <li>{@link #DIARIA}: limite por despesa multiplicado por {@code quantidade_diarias} (RN-003).
 * </ul>
 */
public enum Periodicidade {
    DIA("dia"),
    DIARIA("diaria");

    private final String texto;

    Periodicidade(String texto) {
        this.texto = texto;
    }

    /** O texto como o arquivo de política o escreve. */
    public String texto() {
        return texto;
    }

    /** A periodicidade do texto do arquivo, sem distinção de caixa; vazio se desconhecida. */
    public static Optional<Periodicidade> de(String valor) {
        String normalizado = valor.toLowerCase(Locale.ROOT);
        for (Periodicidade periodicidade : values()) {
            if (periodicidade.texto.equals(normalizado)) {
                return Optional.of(periodicidade);
            }
        }
        return Optional.empty();
    }
}
