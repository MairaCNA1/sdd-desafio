package reembolso.nucleo;

import java.util.List;
import java.util.Objects;
import reembolso.entrada.DespesaBruta;

/**
 * Entrada que passou na validação do arquivo (RN-012; plan.md, seção 3): colaborador, período
 * válido e a lista de despesas, cada uma ainda bruta. A validação de cada despesa é dos passos
 * seguintes (T-009 em diante).
 */
public record Entrada(String colaboradorId, Periodo periodo, List<DespesaBruta> despesas) {

    public Entrada {
        Objects.requireNonNull(colaboradorId, "colaboradorId");
        Objects.requireNonNull(periodo, "periodo");
        Objects.requireNonNull(despesas, "despesas");
        despesas = List.copyOf(despesas);
    }
}
