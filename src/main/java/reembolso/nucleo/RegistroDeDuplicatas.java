package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Passo 4: duplicatas (spec 1.4, seção 8, passo 4; RN-008, AMB-011, D-001; T-016).
 *
 * <p>Mantém as chaves já preservadas na execução, na ordem do arquivo. A chave é {@code data},
 * categoria (já normalizada por caixa), {@code fornecedor} e {@code descricao} (texto exato, sem
 * aparar espaços nem ignorar caixa; ausente vale vazio) e {@code valor} arredondado a duas casas.
 * {@code tem_nota_fiscal}, {@code em_viagem}, {@code quantidade_diarias} e {@code id} ficam fora.
 *
 * <p>A primeira despesa com uma chave a reserva e segue; as seguintes são recusadas com
 * {@code DUPLICATA}, citando o {@code id} e a posição da preservada, e quem chama não consome saldo
 * delas. <b>Só deve receber despesas que já passaram nos passos 1 a 3</b> (a ordem é declarada
 * na passagem A, T-017): é isso que faz uma despesa recusada por falta de nota nunca ser a
 * ocorrência preservada. Esta classe tem estado: uma instância por processamento, usada em uma só
 * passagem.
 */
final class RegistroDeDuplicatas {

    /** O valor entra como texto em escala 2, para comparar por valor e nunca por escala. */
    private record Chave(LocalDate data, String categoria, String fornecedor, String descricao, String moeda, String valor) {}

    private record Preservada(String id, int posicao) {}

    private final Map<Chave, Preservada> preservadas = new HashMap<>();

    /**
     * Registra a despesa. Devolve o motivo de recusa se já havia uma despesa preservada com a mesma
     * chave; senão reserva a chave para esta despesa e devolve vazio.
     */
    Optional<Motivo> registrar(Despesa despesa) {
        // A duplicata compara a moeda e o valor NA MOEDA da despesa (RN-008, AMB-034).
        BigDecimal valorDaChave = despesa.cambio() == null ? despesa.valor() : despesa.cambio().valorNaMoeda();
        Chave chave = new Chave(
                despesa.data(),
                Categoria.normalizar(despesa.categoria()),
                despesa.fornecedor(),
                despesa.descricao(),
                despesa.moeda(),
                Dinheiro.arredondar(valorDaChave).toPlainString());
        Preservada anterior = preservadas.putIfAbsent(chave, new Preservada(despesa.id(), despesa.posicao()));
        if (anterior == null) {
            return Optional.empty();
        }
        String descricao = TextosDeMotivo.duplicata(despesa.posicao(), anterior.id(), anterior.posicao());
        return Optional.of(new Motivo(Codigo.DUPLICATA, descricao));
    }
}
