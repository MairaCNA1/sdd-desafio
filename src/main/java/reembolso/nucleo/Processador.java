package reembolso.nucleo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import reembolso.entrada.Bruto;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;

/**
 * Ponto de entrada do núcleo (T-007, T-022, T-033; plan.md, seção 2, DT-001 e DT-013): recebe a
 * entrada bruta e devolve o resultado. Só usa a biblioteca padrão do Java.
 *
 * <p>Ordem (spec, seção 8): primeiro a validação do arquivo inteiro ({@link ValidadorDeArquivo});
 * se falhar, lança {@link ErroDeEntrada} e <b>nenhuma despesa é examinada</b>. Depois vem a escolha
 * da política aplicada ao arquivo inteiro, pelo {@code colaborador.centro_custo} (RN-014), e as três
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
 * <p>Os avisos são o de competência ({@link AvisoDeCompetencia}, RN-007) e o de centro de custo sem
 * política (RN-014), nessa ordem. Com a lista de despesas vazia as passagens não têm o que percorrer:
 * o resultado sai vazio e os totais saem zerados (PD-7). Cada chamada cria os seus próprios registros
 * e saldos, então o resultado só depende da entrada (RN-013).
 */
public final class Processador {

    private final PoliticaDeReembolso politicas;
    private final TabelaDeCambio cambio;

    /** Com uma única política, sem centros de custo (a v3 e os testes do Desafio 1). */
    public Processador(Politica politica) {
        this(PoliticaDeReembolso.de(Objects.requireNonNull(politica, "politica")), TabelaDeCambio.vazia());
    }

    private Processador(PoliticaDeReembolso politicas, TabelaDeCambio cambio) {
        this.politicas = Objects.requireNonNull(politicas, "politicas");
        this.cambio = Objects.requireNonNull(cambio, "cambio");
    }

    /** Com a política padrão e as tabelas por centro de custo (RN-014). */
    public static Processador de(PoliticaDeReembolso politicas) {
        return new Processador(politicas, TabelaDeCambio.vazia());
    }

    /** Com a política e a tabela de câmbio: despesas em moeda estrangeira são convertidas (RN-015). */
    public static Processador de(PoliticaDeReembolso politicas, TabelaDeCambio cambio) {
        return new Processador(politicas, cambio);
    }

    public ResultadoGeral processar(EntradaBruta bruta) {
        Entrada entrada = ValidadorDeArquivo.validar(bruta);

        Optional<Politica> doCentro = centroCadastrado(bruta.centroCusto());
        Politica politica = doCentro.orElse(politicas.padrao());
        List<AvaliacaoDaDespesa> daPassagemA = new PassagemA(entrada.periodo(), politica, cambio).avaliar(entrada.despesas());
        List<AvaliacaoDaDespesa> daPassagemB = new PassagemB().avaliar(daPassagemA);
        List<Desfecho> desfechos = new PassagemC(politica).avaliar(daPassagemB);
        List<ResultadoDespesa> resultados = MontadorDeResultado.montar(entrada.despesas(), desfechos);

        List<Aviso> avisos = new ArrayList<>();
        AvisoDeCompetencia.avaliar(entrada.periodo()).ifPresent(avisos::add);
        if (politicas.temCentros() && doCentro.isEmpty()) {
            avisos.add(new Aviso(Codigo.CENTRO_CUSTO_SEM_POLITICA, TextosDeMotivo.centroSemPolitica(bruta.centroCusto())));
        }
        return new ResultadoGeral(
                entrada.colaboradorId(),
                entrada.periodo(),
                List.copyOf(avisos),
                resultados,
                MontadorDeResultado.totais(resultados));
    }

    /**
     * A política do centro, só se o valor é um texto não vazio e não em branco igual a um centro cadastrado; ausente,
     * nulo, vazio, só com espaços ou de outro tipo valem "não informado" e nunca casam, mesmo que o arquivo cadastre
     * um centro de nome vazio ou em branco (RN-014, AMB-023, AMB-024).
     */
    private Optional<Politica> centroCadastrado(Bruto centroCusto) {
        if (centroCusto instanceof Bruto.Texto t && !t.valor().isBlank()) {
            return politicas.doCentro(t.valor());
        }
        return Optional.empty();
    }
}
