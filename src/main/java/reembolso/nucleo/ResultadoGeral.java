package reembolso.nucleo;

import java.util.List;
import java.util.Objects;

/**
 * Resultado de uma execução: o que o núcleo entrega ao escritor de saída (plan.md, seção 3).
 *
 * @param resultados um por despesa da entrada, na mesma ordem (RN-013)
 */
public record ResultadoGeral(
        String colaboradorId,
        Periodo periodo,
        List<Aviso> avisos,
        List<ResultadoDespesa> resultados,
        Totais totais) {

    public ResultadoGeral {
        Objects.requireNonNull(colaboradorId, "colaboradorId");
        Objects.requireNonNull(periodo, "periodo");
        Objects.requireNonNull(avisos, "avisos");
        Objects.requireNonNull(resultados, "resultados");
        Objects.requireNonNull(totais, "totais");
        avisos = List.copyOf(avisos);
        resultados = List.copyOf(resultados);
    }
}
