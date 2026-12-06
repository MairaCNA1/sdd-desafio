package reembolso.entrada;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Entrada como o leitor a entrega ao núcleo, antes de qualquer validação (plan.md, seção 3).
 *
 * <p>{@code colaborador.nome} não é lido (informativo). {@code colaborador.centro_custo} é lido como
 * valor bruto (spec 2.0, RN-014): escolhe a tabela da política, e nunca invalida o arquivo, por isso
 * o núcleo o interpreta (ausente, nulo, vazio ou de outro tipo valem "não informado"). Se
 * {@code colaborador} ou {@code periodo} não for um objeto, o leitor entrega {@link Bruto#AUSENTE}
 * nos campos internos correspondentes; a validação do arquivo é do núcleo (RN-012, T-007).
 *
 * @param centroCusto {@code colaborador.centro_custo} bruto
 * @param despesas as despesas, ou vazio quando a chave {@code despesas} está ausente, é
 *     {@code null} ou não é uma lista (erro de arquivo, decidido pelo núcleo). Uma lista JSON vazia
 *     é {@code Optional.of(lista vazia)}, que é válida (PD-7).
 */
public record EntradaBruta(
        Bruto colaboradorId,
        Bruto centroCusto,
        Bruto competencia,
        Bruto inicio,
        Bruto fim,
        Optional<List<DespesaBruta>> despesas) {

    public EntradaBruta {
        Objects.requireNonNull(colaboradorId, "colaboradorId");
        Objects.requireNonNull(centroCusto, "centroCusto");
        Objects.requireNonNull(competencia, "competencia");
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
        Objects.requireNonNull(despesas, "despesas");
        despesas = despesas.map(List::copyOf);
    }

    /** Entrada sem {@code centro_custo} (o formato da spec 1.4). */
    public EntradaBruta(
            Bruto colaboradorId, Bruto competencia, Bruto inicio, Bruto fim, Optional<List<DespesaBruta>> despesas) {
        this(colaboradorId, Bruto.AUSENTE, competencia, inicio, fim, despesas);
    }
}
