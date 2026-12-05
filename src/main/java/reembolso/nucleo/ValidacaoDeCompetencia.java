package reembolso.nucleo;

/**
 * Passo 2a: a data da despesa precisa estar dentro do período (spec 1.3, seção 8, passo 2; RN-007,
 * AMB-010; T-013).
 *
 * <p>{@code inicio} e {@code fim} do período decidem, ambos inclusive; {@code competencia} é só um
 * rótulo (o aviso de inconsistência é da T-008). A data usada é sempre a data da despesa. Fora do
 * período a despesa é recusada com {@code FORA_DA_COMPETENCIA}, e esta etapa vem <b>antes</b> da
 * categoria (passo 2b): ela não olha a categoria, então uma despesa fora do período e de categoria
 * desconhecida é {@code FORA_DA_COMPETENCIA}. Sem estado e sem depender da ordem do arquivo.
 */
final class ValidacaoDeCompetencia {

    private ValidacaoDeCompetencia() {}

    static ResultadoDaValidacao validar(Despesa despesa, Periodo periodo) {
        boolean dentro = !despesa.data().isBefore(periodo.inicio()) && !despesa.data().isAfter(periodo.fim());
        if (dentro) {
            return new ResultadoDaValidacao.Valida(despesa);
        }
        String descricao = "Despesa na posição " + despesa.posicao() + ": data " + despesa.data()
                + " fora do período de " + periodo.inicio() + " a " + periodo.fim() + ".";
        return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.FORA_DA_COMPETENCIA, descricao));
    }
}
