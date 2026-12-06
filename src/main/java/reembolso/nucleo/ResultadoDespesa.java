package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Resultado de uma despesa (spec 2.0, seção 4.2).
 *
 * <p>Campos que a spec manda sair nulos quando não puderam ser lidos (RN-012) são anuláveis:
 * {@code id}, {@code data}, {@code categoria}, {@code valorOriginal}, {@code emViagem} e
 * {@code limiteAplicado}. {@code valorAprovado} e {@code valorRecusado} nunca são nulos (valem
 * 0,00 quando o valor não pôde ser lido). A lista de motivos tem zero ou um elemento (AMB-019).
 *
 * @param posicao posição da despesa na entrada, a partir de 1
 * @param cambio campos de câmbio (RN-015, AMB-035): só em despesa de moeda estrangeira, nulo nas demais
 */
public record ResultadoDespesa(
        int posicao,
        String id,
        LocalDate data,
        String categoria,
        BigDecimal valorOriginal,
        BigDecimal valorAprovado,
        BigDecimal valorRecusado,
        Status status,
        Boolean emViagem,
        BigDecimal limiteAplicado,
        List<Motivo> motivos,
        Cambio cambio) {

    public ResultadoDespesa {
        if (posicao < 1) {
            throw new IllegalArgumentException("posicao deve começar em 1");
        }
        Objects.requireNonNull(valorAprovado, "valorAprovado");
        Objects.requireNonNull(valorRecusado, "valorRecusado");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(motivos, "motivos");
        motivos = List.copyOf(motivos);
        if (motivos.size() > 1) {
            throw new IllegalArgumentException("uma despesa tem no máximo um motivo");
        }
    }

    /** Resultado de despesa em reais, sem campos de câmbio (o formato da spec 1.4). */
    public ResultadoDespesa(
            int posicao,
            String id,
            LocalDate data,
            String categoria,
            BigDecimal valorOriginal,
            BigDecimal valorAprovado,
            BigDecimal valorRecusado,
            Status status,
            Boolean emViagem,
            BigDecimal limiteAplicado,
            List<Motivo> motivos) {
        this(posicao, id, data, categoria, valorOriginal, valorAprovado, valorRecusado, status, emViagem,
                limiteAplicado, motivos, null);
    }
}
