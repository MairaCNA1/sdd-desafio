package reembolso.nucleo;

import java.util.Objects;

/**
 * O que a passagem C (limite e saldo, passos 5 e 6 da seção 8) devolve para cada despesa: uma
 * recusa já definida antes ({@link JaRecusada}, vinda das passagens A e B, intacta) ou a
 * {@link Decidida} pelo limite ou pelo saldo. É só dado: montar o resultado de cada despesa é do
 * passo 7 (T-022).
 */
sealed interface Desfecho {

    /** Posição da despesa na entrada, a partir de 1. */
    int posicao();

    record JaRecusada(AvaliacaoDaDespesa.Recusada recusada) implements Desfecho {
        public JaRecusada {
            Objects.requireNonNull(recusada, "recusada");
        }

        @Override
        public int posicao() {
            return recusada.posicao();
        }
    }

    record Decidida(Decisao decisao) implements Desfecho {
        public Decidida {
            Objects.requireNonNull(decisao, "decisao");
        }

        @Override
        public int posicao() {
            return decisao.despesa().posicao();
        }
    }
}
