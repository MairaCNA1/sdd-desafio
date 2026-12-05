package reembolso.nucleo;

/**
 * Passo 2b: só as categorias {@code alimentacao}, {@code transporte_urbano} e {@code hospedagem}
 * são reembolsáveis (spec 1.3, seção 8, passo 2; RN-009, AMB-012; T-014). As demais são recusadas
 * com {@code CATEGORIA_NAO_REEMBOLSAVEL}.
 *
 * <p>Vem depois da competência (passo 2a, {@link ValidacaoDeCompetencia}): a ordem entre as duas
 * é declarada na passagem A (T-017), não aqui. A comparação ignora só a caixa ({@link Categoria}).
 * Sem estado; devolve a mesma despesa quando ela segue.
 */
final class ValidacaoDeCategoria {

    private ValidacaoDeCategoria() {}

    static ResultadoDaValidacao validar(Despesa despesa) {
        if (Categoria.de(despesa.categoria()).isPresent()) {
            return new ResultadoDaValidacao.Valida(despesa);
        }
        String descricao = "Despesa na posição " + despesa.posicao() + ": categoria '" + despesa.categoria()
                + "' não é reembolsável; as categorias aceitas são " + Categoria.ALIMENTACAO.nome() + ", "
                + Categoria.TRANSPORTE_URBANO.nome() + " e " + Categoria.HOSPEDAGEM.nome() + ".";
        return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, descricao));
    }
}
