package reembolso.nucleo;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;

/**
 * Passo 1b: {@code id} repetido (spec 1.2, seção 8, passo 1; RN-012, AMB-018, D-001; T-009/T-010).
 *
 * <p>Mantém os {@code id} já vistos na execução, na ordem do arquivo. A primeira ocorrência
 * reserva o {@code id} mesmo que seja recusada depois por outro motivo (a recusa não libera o
 * {@code id}). As seguintes são recusadas com {@code DADOS_INVALIDOS}, qualquer que seja o
 * conteúdo (nunca {@code DUPLICATA}), e a descrição cita a posição da primeira. Quem chama não
 * consome saldo de uma despesa recusada aqui.
 *
 * <p>A comparação é exata, texto contra texto, sem aparar espaços nem ignorar caixa: a spec trata o
 * {@code id} como identificador opaco. Um {@code id} ausente ou que não é texto não reserva nada;
 * essa despesa é recusada pela validação de campos (T-009). Esta classe tem estado: uma instância
 * por processamento, usada em uma só passagem.
 */
final class RegistroDeIds {

    private final Map<String, Integer> primeiraPosicao = new HashMap<>();

    /**
     * Registra o {@code id} da despesa. Devolve o motivo de recusa se o {@code id} já tinha sido
     * visto; senão reserva o {@code id} e devolve vazio.
     */
    Optional<Motivo> registrar(DespesaBruta despesa) {
        if (!(despesa.id() instanceof Bruto.Texto texto)) {
            return Optional.empty();
        }
        Integer primeira = primeiraPosicao.putIfAbsent(texto.valor(), despesa.posicao());
        if (primeira == null) {
            return Optional.empty();
        }
        String descricao = "Despesa na posição " + despesa.posicao() + ": id '" + texto.valor()
                + "' repetido; já usado pela despesa na posição " + primeira + ".";
        return Optional.of(new Motivo(Codigo.DADOS_INVALIDOS, descricao));
    }
}
