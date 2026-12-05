package reembolso.nucleo;

import java.math.BigDecimal;

/**
 * Passo 3: nota fiscal obrigatória acima do limiar (spec 1.3, seção 8, passo 3; RN-005, AMB-005,
 * AMB-006; T-015).
 *
 * <p>A exigência vale quando o valor, <b>já arredondado</b> (RN-011), é estritamente maior que o
 * limiar da {@link Politica} (100,00). A etapa arredonda por conta própria (a operação é
 * idempotente), para não depender de quem montou a despesa. Sem nota, a despesa é recusada
 * integralmente com {@code NOTA_FISCAL_AUSENTE}; a recusa não depende de viagem, de categoria nem
 * de limite. Vem antes de duplicata e de limite (a ordem é declarada na T-017). Sem estado.
 */
final class ValidacaoDeNotaFiscal {

    private ValidacaoDeNotaFiscal() {}

    static ResultadoDaValidacao validar(Despesa despesa, Politica politica) {
        BigDecimal valor = Dinheiro.arredondar(despesa.valor());
        if (!politica.exigeNotaFiscal(valor) || despesa.temNotaFiscal()) {
            return new ResultadoDaValidacao.Valida(despesa);
        }
        String descricao = "Despesa na posição " + despesa.posicao() + ": valor " + valor.toPlainString()
                + " acima de " + politica.limiarNotaFiscal().toPlainString() + " exige nota fiscal.";
        return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.NOTA_FISCAL_AUSENTE, descricao));
    }
}
