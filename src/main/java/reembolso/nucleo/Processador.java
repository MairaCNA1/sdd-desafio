package reembolso.nucleo;

import java.util.List;
import java.util.Objects;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;

/**
 * Ponto de entrada do núcleo (T-007, T-022; plan.md, seção 2 e DT-001): recebe a entrada bruta e
 * devolve o resultado. Só usa a biblioteca padrão do Java.
 *
 * <p>Ordem (spec, seção 8): primeiro a validação do arquivo inteiro ({@link ValidadorDeArquivo});
 * se falhar, lança {@link ErroDeEntrada} e <b>nenhuma despesa é examinada</b>. Depois vêm as três
 * passagens sobre as despesas, e por fim o registro:
 *
 * <ol>
 *   <li>{@link PassagemA}: elegibilidade (passos 1 a 4, a ordem da seção 8 em um só lugar);
 *   <li>{@link PassagemB}: consistência da condição de viagem (passo 5, primeira metade);
 *   <li>{@link PassagemC}: limite e saldo (passo 5, segunda metade, e passo 6);
 *   <li>{@link MontadorDeResultado}: um resultado por despesa, na posição original, e os totais
 *       (passo 7).
 * </ol>
 *
 * <p>Os avisos de competência ({@link AvisoDeCompetencia}, RN-007) são calculados a partir do
 * período, depois da validação do arquivo. Com a lista de despesas vazia as passagens não têm o
 * que percorrer: o resultado sai vazio e os totais saem zerados (PD-7). Cada chamada cria os seus
 * próprios registros e saldos, então o resultado só depende da entrada (RN-013).
 */
public final class Processador {

    private final Politica politica;

    public Processador(Politica politica) {
        this.politica = Objects.requireNonNull(politica, "politica");
    }

    public ResultadoGeral processar(EntradaBruta bruta) {
        Entrada entrada = ValidadorDeArquivo.validar(bruta);

        List<AvaliacaoDaDespesa> daPassagemA = new PassagemA(entrada.periodo(), politica).avaliar(entrada.despesas());
        List<AvaliacaoDaDespesa> daPassagemB = new PassagemB().avaliar(daPassagemA);
        List<Desfecho> desfechos = new PassagemC(politica).avaliar(daPassagemB);
        List<ResultadoDespesa> resultados = MontadorDeResultado.montar(entrada.despesas(), desfechos);

        List<Aviso> avisos = AvisoDeCompetencia.avaliar(entrada.periodo()).map(List::of).orElse(List.of());
        return new ResultadoGeral(
                entrada.colaboradorId(),
                entrada.periodo(),
                avisos,
                resultados,
                MontadorDeResultado.totais(resultados));
    }
}
