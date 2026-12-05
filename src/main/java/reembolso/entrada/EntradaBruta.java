package reembolso.entrada;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Entrada como o leitor a entrega ao núcleo, antes de qualquer validação (plan.md, seção 3).
 *
 * <p>{@code colaborador.nome} e {@code colaborador.centro_custo} não são lidos: são informativos
 * (D-002, confirmação 2). Se {@code colaborador} ou {@code periodo} não for um objeto, o leitor
 * entrega {@link Bruto#AUSENTE} nos campos internos correspondentes; a validação do arquivo é do
 * núcleo (RN-012, T-007).
 *
 * @param despesas as despesas, ou vazio quando a chave {@code despesas} está ausente, é
 *     {@code null} ou não é uma lista (erro de arquivo, decidido pelo núcleo). Uma lista JSON vazia
 *     é {@code Optional.of(lista vazia)}, que é válida (PD-7).
 */
public record EntradaBruta(
        Bruto colaboradorId,
        Bruto competencia,
        Bruto inicio,
        Bruto fim,
        Optional<List<DespesaBruta>> despesas) {

    public EntradaBruta {
        Objects.requireNonNull(colaboradorId, "colaboradorId");
        Objects.requireNonNull(competencia, "competencia");
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fim, "fim");
        Objects.requireNonNull(despesas, "despesas");
        despesas = despesas.map(List::copyOf);
    }
}
