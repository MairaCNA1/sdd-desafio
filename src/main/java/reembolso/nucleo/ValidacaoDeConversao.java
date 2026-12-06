package reembolso.nucleo;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Passo 1, conversão para reais (spec 2.0, seção 8, passo 1; RN-015, AMB-029 a AMB-035; D-006;
 * plan.md, DT-014; T-036). Vem depois do valor zero (1c, que já arredondou o {@code valor} a duas
 * casas) e antes do estorno (1d).
 *
 * <p>Despesa em {@code BRL} segue intacta. Em outra moeda: procura a cotação da moeda na data da
 * despesa ou a mais recente anterior ({@link TabelaDeCambio}); sem cotação, recusa com
 * {@code COTACAO_INDISPONIVEL}. Com cotação, o valor em reais é o valor na moeda vezes a taxa,
 * arredondado de novo a duas casas (metade para cima, AMB-033), em {@link BigDecimal} exato; se der
 * zero, recusa com {@code DADOS_INVALIDOS}. O valor negativo (estorno) também é convertido, para que
 * o estorno ignorado seja registrado em reais (RN-010). Sem estado.
 */
final class ValidacaoDeConversao {

    private ValidacaoDeConversao() {}

    static ResultadoDaValidacao validar(Despesa despesa, TabelaDeCambio tabela) {
        if (!despesa.emMoedaEstrangeira()) {
            return new ResultadoDaValidacao.Valida(despesa);
        }
        Optional<TabelaDeCambio.Cotacao> cotacao = tabela.buscar(despesa.moeda(), despesa.data());
        if (cotacao.isEmpty()) {
            String descricao = TextosDeMotivo.cotacaoIndisponivel(despesa.posicao(), despesa.moeda(), despesa.data());
            return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.COTACAO_INDISPONIVEL, descricao));
        }
        BigDecimal valorNaMoeda = despesa.valor();
        BigDecimal taxa = cotacao.get().taxa();
        BigDecimal emReais = Dinheiro.arredondar(valorNaMoeda.multiply(taxa));
        if (emReais.signum() == 0) {
            String descricao = TextosDeMotivo.conversaoZero(despesa.posicao(), valorNaMoeda, despesa.moeda(), taxa);
            return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.DADOS_INVALIDOS, descricao));
        }
        Cambio cambio = new Cambio(despesa.moeda(), valorNaMoeda, taxa, cotacao.get().dataDaCotacao());
        return new ResultadoDaValidacao.Valida(despesa.convertida(cambio, emReais));
    }
}
