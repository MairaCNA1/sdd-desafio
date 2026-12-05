package reembolso.nucleo;

import java.math.BigDecimal;

/**
 * Passo 1c: o {@code valor} lido, depois de arredondado, não pode ser zero (spec 1.3, seção 8,
 * passo 1; RN-011, RN-012; D-002, confirmação 4; T-011).
 *
 * <p>Recebe a despesa que já passou nos campos e tipos (passo 1a, {@link ValidacaoDeCampos}).
 * Aquele passo já recusou o {@code valor} ausente, {@code null}, não numérico ou de tamanho
 * extremo (AMB-020, AMB-022), de modo que aqui o valor é um número dentro dos limites de tamanho,
 * e arredondá-lo é seguro. Arredonda uma única vez, para duas casas, metade para cima
 * ({@link Dinheiro}); {@code 0,004} e {@code -0,004} viram {@code 0,00} e a despesa é recusada
 * com {@code DADOS_INVALIDOS}. Valor negativo que não vira zero segue: a recusa como estorno é do
 * passo 1d (T-012). Devolve a despesa com o valor já arredondado.
 */
final class ValidacaoDoValor {

    private ValidacaoDoValor() {}

    static ResultadoDaValidacao validar(Despesa despesa) {
        BigDecimal arredondado = Dinheiro.arredondar(despesa.valor());
        if (arredondado.signum() == 0) {
            String descricao = "Despesa na posição " + despesa.posicao()
                    + ": campo 'valor' inválido; o valor é zero depois de arredondado a duas casas"
                    + " (encontrado número " + Formatos.numero(despesa.valor()) + ").";
            return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.DADOS_INVALIDOS, descricao));
        }
        return new ResultadoDaValidacao.Valida(despesa.comValor(arredondado));
    }
}
