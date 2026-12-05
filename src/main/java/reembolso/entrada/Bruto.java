package reembolso.entrada;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Valor bruto de um campo da entrada, como o leitor o classificou (plan.md, seção 3, e DT-002).
 *
 * <p>O leitor só classifica o tipo; quem decide se o valor é válido é o núcleo (RN-012).
 * {@link #AUSENTE} (chave inexistente) e {@link #NULO} ({@code null} explícito) são distintos
 * porque a spec os trata de forma diferente (RN-012, AMB-021). Independente de Jackson.
 */
public sealed interface Bruto {

    /** A chave não existe no objeto. */
    Ausente AUSENTE = new Ausente();

    /** A chave existe com o valor {@code null}. */
    Nulo NULO = new Nulo();

    /** Objeto ou lista JSON (conteúdo não interessa ao núcleo). */
    Outro OUTRO = new Outro();

    record Ausente() implements Bruto {}

    record Nulo() implements Bruto {}

    record Texto(String valor) implements Bruto {
        public Texto {
            Objects.requireNonNull(valor, "valor");
        }
    }

    /**
     * Número JSON.
     *
     * @param escritoComoInteiro verdadeiro só se escrito sem parte decimal nem expoente
     *     (existe para {@code quantidade_diarias}: {@code 2} vale, {@code 2.0} não; RN-003)
     */
    record Numero(BigDecimal valor, boolean escritoComoInteiro) implements Bruto {
        public Numero {
            Objects.requireNonNull(valor, "valor");
        }
    }

    record Booleano(boolean valor) implements Bruto {}

    record Outro() implements Bruto {}
}
