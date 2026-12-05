package reembolso.nucleo;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

/**
 * O que o limite (e, nas tasks seguintes, o saldo) decide sobre uma despesa elegível: o limite que
 * valeu, quanto foi aprovado e, se não foi tudo, o único motivo (RN-004, AMB-019). O recusado é o
 * que sobra do valor; o status é derivado: integral se aprovado igual ao valor, recusada se zero,
 * parcial no meio. É só dado: montar o resultado de cada despesa é do passo 7 (T-022).
 *
 * @param despesa a despesa elegível, com o valor já arredondado
 * @param limiteAplicado o teto que valeu, em escala 2 (RN-006 incluída)
 * @param valorAprovado entre 0,00 e o valor da despesa, em escala 2
 * @param motivo vazio se e só se o aprovado é igual ao valor
 */
record Decisao(Despesa despesa, BigDecimal limiteAplicado, BigDecimal valorAprovado, Optional<Motivo> motivo) {

    Decisao {
        Objects.requireNonNull(despesa, "despesa");
        Objects.requireNonNull(limiteAplicado, "limiteAplicado");
        Objects.requireNonNull(valorAprovado, "valorAprovado");
        Objects.requireNonNull(motivo, "motivo");
        if (valorAprovado.signum() < 0 || valorAprovado.compareTo(despesa.valor()) > 0) {
            throw new IllegalArgumentException("valorAprovado deve estar entre zero e o valor da despesa");
        }
        boolean integral = valorAprovado.compareTo(despesa.valor()) == 0;
        if (integral == motivo.isPresent()) {
            throw new IllegalArgumentException("há motivo se e só se o aprovado é menor que o valor");
        }
    }

    BigDecimal valorRecusado() {
        return despesa.valor().subtract(valorAprovado);
    }

    Status status() {
        if (valorAprovado.compareTo(despesa.valor()) == 0) {
            return Status.APROVADA_INTEGRAL;
        }
        return valorAprovado.signum() == 0 ? Status.RECUSADA : Status.APROVADA_PARCIAL;
    }
}
