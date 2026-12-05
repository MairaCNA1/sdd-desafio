package reembolso.nucleo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Passagem B: consistência da condição de viagem (spec 1.3, seção 8, passo 5, primeira metade;
 * RN-006, AMB-007, AMB-009; plan.md, DT-001; T-018).
 *
 * <p>Agrupa por categoria e data as despesas que <b>sobreviveram à passagem A</b> (as
 * {@link AvaliacaoDaDespesa.Elegivel}); as já recusadas não participam e nunca geram conflito nas
 * demais. Se {@code em_viagem} diverge dentro de um grupo, <b>todas</b> as despesas do grupo viram
 * {@link AvaliacaoDaDespesa.Recusada} com {@code VIAGEM_INCONSISTENTE}, qualquer que seja a posição
 * de cada uma no arquivo (a divergente pode vir depois). A passagem olha o grupo inteiro antes de
 * qualquer saldo ser consumido: ela não toca em saldo nem em limite (passagem C).
 *
 * <p>A descrição do motivo cita os {@code id} de todas as despesas do grupo. Categorias ou datas
 * diferentes nunca conflitam. Sem estado: o resultado só depende da lista recebida, que sai com o
 * mesmo tamanho e a mesma ordem.
 */
final class PassagemB {

    /** Categoria já normalizada e data: a chave do grupo da AMB-009. */
    private record Grupo(String categoria, LocalDate data) {}

    PassagemB() {}

    List<AvaliacaoDaDespesa> avaliar(List<AvaliacaoDaDespesa> daPassagemA) {
        Map<Grupo, List<AvaliacaoDaDespesa.Elegivel>> grupos = new LinkedHashMap<>();
        for (AvaliacaoDaDespesa a : daPassagemA) {
            if (a instanceof AvaliacaoDaDespesa.Elegivel e) {
                Grupo chave = new Grupo(e.despesa().categoria(), e.despesa().data());
                grupos.computeIfAbsent(chave, g -> new ArrayList<>()).add(e);
            }
        }
        Map<AvaliacaoDaDespesa.Elegivel, Motivo> recusadas = new LinkedHashMap<>();
        for (Map.Entry<Grupo, List<AvaliacaoDaDespesa.Elegivel>> grupo : grupos.entrySet()) {
            inconsistencia(grupo.getKey(), grupo.getValue())
                    .ifPresent(motivo -> grupo.getValue().forEach(e -> recusadas.put(e, motivo)));
        }

        List<AvaliacaoDaDespesa> saida = new ArrayList<>(daPassagemA.size());
        for (AvaliacaoDaDespesa a : daPassagemA) {
            if (a instanceof AvaliacaoDaDespesa.Elegivel e && recusadas.containsKey(e)) {
                saida.add(new AvaliacaoDaDespesa.Recusada(e.bruta(), Optional.of(e.despesa()), recusadas.get(e)));
            } else {
                saida.add(a);
            }
        }
        return List.copyOf(saida);
    }

    /** O motivo do grupo se a condição de viagem diverge entre as suas despesas; senão vazio. */
    private static Optional<Motivo> inconsistencia(Grupo grupo, List<AvaliacaoDaDespesa.Elegivel> despesas) {
        Set<Boolean> condicoes = despesas.stream().map(e -> e.despesa().emViagem()).collect(Collectors.toSet());
        if (condicoes.size() < 2) {
            return Optional.empty();
        }
        String ids = despesas.stream()
                .map(e -> "'" + e.despesa().id() + "' (em_viagem " + (e.despesa().emViagem() ? "verdadeiro" : "falso") + ")")
                .collect(Collectors.joining(", "));
        String descricao = "Despesas de " + grupo.categoria() + " em " + grupo.data()
                + " com condição de viagem divergente: " + ids + "; corrija a entrada.";
        return Optional.of(new Motivo(Codigo.VIAGEM_INCONSISTENTE, descricao));
    }
}
