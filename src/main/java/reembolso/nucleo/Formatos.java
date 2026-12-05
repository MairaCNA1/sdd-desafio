package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.regex.Pattern;
import reembolso.entrada.Bruto;

/**
 * Leitura estrita de datas e competência, e descrição de valores brutos para mensagens de erro.
 * Compartilhado pela validação do arquivo (T-007) e pela validação da despesa (T-009).
 */
final class Formatos {

    private static final Pattern COMPETENCIA = Pattern.compile("\\d{4}-(0[1-9]|1[0-2])");
    private static final Pattern DATA = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private Formatos() {}

    /** {@code AAAA-MM} com mês de 01 a 12; qualquer outra forma é vazia. */
    static Optional<YearMonth> competencia(String texto) {
        return COMPETENCIA.matcher(texto).matches()
                ? Optional.of(YearMonth.parse(texto))
                : Optional.empty();
    }

    /** {@code AAAA-MM-DD} com data de calendário existente; qualquer outra forma é vazia. */
    static Optional<LocalDate> data(String texto) {
        if (!DATA.matcher(texto).matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(texto));
        } catch (DateTimeException e) {
            return Optional.empty(); // data inexistente, como 2026-02-30
        }
    }

    /**
     * Número para mensagens de erro: por extenso quando é curto; em notação científica quando o
     * valor por extenso teria centenas de dígitos ({@code 1E+999}), para a descrição que vai ao
     * resultado continuar legível.
     */
    static String numero(BigDecimal valor) {
        boolean curto = valor.precision() <= 40 && Math.abs((long) valor.scale()) <= 40;
        return curto ? valor.toPlainString() : valor.toString();
    }

    /** Descreve o que foi encontrado, para a mensagem de erro ser útil. */
    static String encontrado(Bruto valor) {
        return switch (valor) {
            case Bruto.Ausente a -> " (ausente)";
            case Bruto.Nulo n -> " (encontrado null)";
            case Bruto.Texto t -> " (encontrado \"" + t.valor() + "\")";
            case Bruto.Numero n -> " (encontrado número " + numero(n.valor()) + ")";
            case Bruto.NumeroExtremo e -> " (encontrado número de tamanho extremo)";
            case Bruto.Booleano b -> " (encontrado " + b.valor() + ")";
            case Bruto.Outro o -> " (encontrado objeto ou lista)";
        };
    }
}
