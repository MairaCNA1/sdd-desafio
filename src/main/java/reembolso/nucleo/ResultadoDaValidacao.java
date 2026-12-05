package reembolso.nucleo;

import java.util.Objects;

/**
 * Resultado de uma etapa de validação de uma despesa: segue com a despesa ({@link Valida}) ou é
 * recusada com um motivo ({@link Invalida}). A primeira recusa define o único motivo da despesa
 * (spec, seção 8; AMB-019).
 */
sealed interface ResultadoDaValidacao {

    record Valida(Despesa despesa) implements ResultadoDaValidacao {
        public Valida {
            Objects.requireNonNull(despesa, "despesa");
        }
    }

    record Invalida(Motivo motivo) implements ResultadoDaValidacao {
        public Invalida {
            Objects.requireNonNull(motivo, "motivo");
        }
    }
}
