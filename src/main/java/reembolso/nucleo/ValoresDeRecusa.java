package reembolso.nucleo;

import java.math.BigDecimal;
import reembolso.entrada.Bruto;

/**
 * Valores que saem no resultado de uma despesa recusada por dados inválidos (spec 1.4, RN-012,
 * AMB-020, AMB-022, seção 4.2; plan.md, DT-011 "Nulo versus zero"; T-011).
 *
 * <ul>
 *   <li>{@code valor} não lido ({@code Ausente}, {@code Nulo}, texto, booleano, objeto ou lista, ou
 *       número de tamanho extremo): {@code valorOriginal} nulo, aprovado e recusado 0,00; a
 *       despesa não contribui com valor monetário para os totais (conta só em {@code recusadas}).
 *   <li>{@code valor} lido: {@code valorOriginal} é o valor arredondado (RN-011); aprovado 0,00;
 *       recusado é o próprio valor original quando positivo, e 0,00 quando zero ou negativo. Numa
 *       despesa recusada por dados inválidos esse valor não é estorno: só a despesa recusada com
 *       {@code VALOR_NEGATIVO} entra em {@code total_estornos_ignorados}.
 * </ul>
 *
 * <p>Vale para o {@code valor} de uma despesa já recusada por dados inválidos, qualquer que seja o
 * campo inválido (por exemplo, {@code id} repetido), e também para o estorno (RN-010, T-012:
 * original negativo, aprovado e recusado 0,00). Nunca lança exceção: um {@code Numero} só
 * chega aqui dentro dos limites de tamanho da D-003, garantidos pelo leitor.
 *
 * @param valorOriginal nulo quando o {@code valor} não pôde ser lido
 */
record ValoresDeRecusa(BigDecimal valorOriginal, BigDecimal valorAprovado, BigDecimal valorRecusado) {

    private static final BigDecimal ZERO = Dinheiro.arredondar(BigDecimal.ZERO);

    /**
     * Despesa de moeda estrangeira já convertida e recusada depois (nota fiscal, estorno, duplicata
     * ...): o original é o valor em reais, que para estorno é negativo (RN-010, RN-015).
     */
    static ValoresDeRecusa deReais(BigDecimal valorEmReais) {
        return new ValoresDeRecusa(valorEmReais, ZERO, valorEmReais.signum() > 0 ? valorEmReais : ZERO);
    }

    /** Despesa de moeda estrangeira recusada antes da conversão: o valor em reais é desconhecido (AMB-035). */
    static ValoresDeRecusa semConversao() {
        return new ValoresDeRecusa(null, ZERO, ZERO);
    }

    static ValoresDeRecusa de(Bruto valor) {
        if (valor instanceof Bruto.Numero numero) {
            BigDecimal original = Dinheiro.arredondar(numero.valor());
            return new ValoresDeRecusa(original, ZERO, original.signum() > 0 ? original : ZERO);
        }
        return new ValoresDeRecusa(null, ZERO, ZERO);
    }
}
