package reembolso.nucleo;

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

    /** Descreve o que foi encontrado, para a mensagem de erro ser útil. */
    static String encontrado(Bruto valor) {
        return switch (valor) {
            case Bruto.Ausente a -> " (ausente)";
            case Bruto.Nulo n -> " (encontrado null)";
            case Bruto.Texto t -> " (encontrado \"" + t.valor() + "\")";
            case Bruto.Numero n -> " (encontrado número " + n.valor().toPlainString() + ")";
            case Bruto.Booleano b -> " (encontrado " + b.valor() + ")";
            case Bruto.Outro o -> " (encontrado objeto ou lista)";
        };
    }
}
