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

    /** Número bem formado que passa de um limite de tamanho da RN-012 (D-003, AMB-022). */
    NumeroExtremo NUMERO_EXTREMO = new NumeroExtremo();

    record Ausente() implements Bruto {}

    record Nulo() implements Bruto {}

    record Texto(String valor) implements Bruto {
        public Texto {
            Objects.requireNonNull(valor, "valor");
        }
    }

    /**
     * Número JSON dentro dos limites de tamanho da RN-012. O leitor só cria {@code Numero} depois
     * de conferir esses limites pelo texto, então arredondar o valor é seguro (D-003, DT-012).
     *
     * @param escritoComoInteiro verdadeiro só se escrito sem parte decimal nem expoente
     *     (existe para {@code quantidade_diarias}: {@code 2} vale, {@code 2.0} não; RN-003)
     */
    record Numero(BigDecimal valor, boolean escritoComoInteiro) implements Bruto {
        public Numero {
            Objects.requireNonNull(valor, "valor");
        }
    }

    /**
     * Número JSON bem formado de tamanho extremo: mais de 1.000 dígitos de coeficiente, expoente
     * escrito fora de −1.000 a +1.000, ou mais de 1.000 dígitos na parte inteira (RN-012, AMB-022).
     * Não carrega valor: criar um {@link BigDecimal} dele é o risco que a regra evita. Para o
     * núcleo é "um número que não pôde ser lido".
     */
    record NumeroExtremo() implements Bruto {}

    record Booleano(boolean valor) implements Bruto {}

    record Outro() implements Bruto {}
}
