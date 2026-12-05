package reembolso.nucleo;

import java.util.Objects;
import java.util.Optional;
import reembolso.entrada.DespesaBruta;

/**
 * O que a passagem A (elegibilidade, passos 1 a 4 da seção 8 da spec) conclui sobre uma despesa:
 * ela segue para as passagens seguintes ({@link Elegivel}) ou foi recusada com exatamente um motivo
 * ({@link Recusada}); o motivo é o da primeira etapa que recusou (AMB-019). É só dado: montar o
 * resultado de cada despesa é do passo 7 (T-022).
 */
sealed interface AvaliacaoDaDespesa {

    /** Posição da despesa na entrada, a partir de 1. */
    int posicao();

    /**
     * A despesa passou nos passos 1 a 4: tem campos válidos, valor arredondado e categoria
     * normalizada. Guarda também a despesa bruta, para que uma recusa posterior (passagem B)
     * possa montar a {@link Recusada}.
     */
    record Elegivel(DespesaBruta bruta, Despesa despesa) implements AvaliacaoDaDespesa {
        public Elegivel {
            Objects.requireNonNull(bruta, "bruta");
            Objects.requireNonNull(despesa, "despesa");
        }

        @Override
        public int posicao() {
            return despesa.posicao();
        }
    }

    /**
     * A despesa foi recusada. {@code lida} é a despesa até onde a validação de campos chegou: vazia
     * se a recusa veio do {@code id} repetido ou dos campos e tipos (passos 1a e 1b), presente nas
     * recusas seguintes (com o valor já arredondado quando o passo 1c rodou).
     */
    record Recusada(DespesaBruta bruta, Optional<Despesa> lida, Motivo motivo) implements AvaliacaoDaDespesa {
        public Recusada {
            Objects.requireNonNull(bruta, "bruta");
            Objects.requireNonNull(lida, "lida");
            Objects.requireNonNull(motivo, "motivo");
        }

        @Override
        public int posicao() {
            return bruta.posicao();
        }
    }
}
