package reembolso.nucleo;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Passo 1d: valor negativo depois de arredondado é estorno e é recusado (spec 1.3, seção 8, passo
 * 1; RN-010, RN-011; AMB-013, AMB-014, PD-6; T-012).
 *
 * <p>Uma despesa de valor negativo recebe o motivo {@code VALOR_NEGATIVO}; os valores de saída são
 * os de {@link ValoresDeRecusa} (original negativo, aprovado e recusado 0,00). A etapa não tem
 * estado: não cria, consome nem abate saldo, e não altera nenhuma outra despesa (a entrada não
 * permite vincular o estorno a uma despesa original). O valor do estorno, para
 * {@code total_estornos_ignorados}, vem de {@link #valorDoEstorno(Despesa)}.
 *
 * <p>Só chega aqui a despesa que passou nos passos 1a a 1c: o valor foi lido, está dentro dos
 * limites de tamanho (D-003) e não é zero depois de arredondado. Por isso valor não lido, número
 * de tamanho extremo (mesmo negativo) e zero nunca são estorno: já foram recusados como
 * {@code DADOS_INVALIDOS}.
 */
final class ValidacaoDeEstorno {

    private ValidacaoDeEstorno() {}

    /** Recusa o estorno com {@code VALOR_NEGATIVO}; qualquer outro valor segue sem alteração. */
    static ResultadoDaValidacao validar(Despesa despesa) {
        Optional<BigDecimal> estorno = valorDoEstorno(despesa);
        if (estorno.isEmpty()) {
            return new ResultadoDaValidacao.Valida(despesa);
        }
        String descricao = "Despesa na posição " + despesa.posicao() + ": estorno de "
                + Formatos.numero(estorno.get()) + " ignorado; não é reembolsável e não abate saldo"
                + " nem outras despesas.";
        return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.VALOR_NEGATIVO, descricao));
    }

    /**
     * O valor do estorno, arredondado a duas casas (negativo), ou vazio se a despesa não é estorno
     * (valor zero ou positivo). É o que se soma em {@code total_estornos_ignorados} (RN-010).
     */
    static Optional<BigDecimal> valorDoEstorno(Despesa despesa) {
        BigDecimal arredondado = Dinheiro.arredondar(despesa.valor());
        return arredondado.signum() < 0 ? Optional.of(arredondado) : Optional.empty();
    }
}
