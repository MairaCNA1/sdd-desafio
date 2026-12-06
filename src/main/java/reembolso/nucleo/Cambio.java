package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * O que a saída mostra de uma despesa em moeda estrangeira (spec 2.0, seção 4.2, RN-015, AMB-035;
 * D-006; plan.md, DT-014; T-036): a moeda em maiúsculas, o valor arredondado na moeda da despesa, a
 * taxa usada e a data da cotação. Despesa em BRL não tem {@code Cambio}.
 *
 * @param moeda três letras maiúsculas, diferente de BRL
 * @param valorNaMoeda o {@code valor} arredondado a duas casas na moeda da despesa; nulo se o
 *     {@code valor} não pôde ser lido
 * @param taxa a taxa do arquivo de câmbio, como está lá; nula se não houve conversão
 * @param dataCotacao a data da cotação usada; nula se não houve conversão
 */
public record Cambio(String moeda, BigDecimal valorNaMoeda, BigDecimal taxa, LocalDate dataCotacao) {

    public Cambio {
        Objects.requireNonNull(moeda, "moeda");
        if ((taxa == null) != (dataCotacao == null)) {
            throw new IllegalArgumentException("taxa e dataCotacao existem juntas ou não existem");
        }
    }

    /** Verdadeiro se houve conversão (há taxa e data de cotação). */
    public boolean convertido() {
        return taxa != null;
    }
}
