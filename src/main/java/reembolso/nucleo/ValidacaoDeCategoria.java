package reembolso.nucleo;

/**
 * Passo 2b: só são reembolsáveis as categorias que a política aplicada declara com limite maior que
 * zero (spec 2.0, seção 8, passo 2; RN-009, RN-014, RN-016, AMB-012, AMB-026; T-014, T-031). As
 * demais, inclusive a declarada com limite 0,00, são recusadas com {@code CATEGORIA_NAO_REEMBOLSAVEL}.
 *
 * <p>Vem depois da competência (passo 2a, {@link ValidacaoDeCompetencia}): a ordem entre as duas
 * é declarada na passagem A (T-017), não aqui. A comparação ignora só a caixa ({@link Politica}).
 * Sem estado; devolve a mesma despesa quando ela segue.
 */
final class ValidacaoDeCategoria {

    private ValidacaoDeCategoria() {}

    /** Com a política v3 embutida (alimentação, transporte urbano e hospedagem). */
    static ResultadoDaValidacao validar(Despesa despesa) {
        return validar(despesa, Politica.v3());
    }

    static ResultadoDaValidacao validar(Despesa despesa, Politica politica) {
        if (politica.reembolsa(despesa.categoria())) {
            return new ResultadoDaValidacao.Valida(despesa);
        }
        String descricao = TextosDeMotivo.categoriaNaoReembolsavel(despesa.posicao(), despesa.categoria(), politica);
        return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, descricao));
    }
}
