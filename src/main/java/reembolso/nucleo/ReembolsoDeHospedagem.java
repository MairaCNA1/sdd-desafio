package reembolso.nucleo;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Passo 6 para hospedagem: cada despesa é limitada sozinha ao seu teto, sem saldo compartilhado
 * (spec 1.3, seção 8, passo 6; RN-003, RN-004, RN-006, AMB-003, AMB-017; T-019).
 *
 * <p>O aprovado é o menor entre o valor e o limite ({@link LimiteDaDespesa}); o excedente é
 * recusado, e a despesa só não é recusada por inteiro se o limite é maior que zero, o que a
 * política garante. Passou do limite: motivo {@code LIMITE_EXCEDIDO}. Sem estado, sem depender da
 * ordem do arquivo nem de outras despesas.
 */
final class ReembolsoDeHospedagem {

    private ReembolsoDeHospedagem() {}

    static Decisao aplicar(Despesa despesa, Politica politica) {
        BigDecimal limite = LimiteDaDespesa.de(despesa, politica);
        BigDecimal valor = despesa.valor();
        if (valor.compareTo(limite) <= 0) {
            return new Decisao(despesa, limite, valor, Optional.empty());
        }
        String descricao = "Despesa na posição " + despesa.posicao() + ": valor " + valor.toPlainString()
                + " passa do limite de " + limite.toPlainString() + "; aprovado " + limite.toPlainString()
                + " e recusado " + valor.subtract(limite).toPlainString() + ".";
        return new Decisao(despesa, limite, limite, Optional.of(new Motivo(Codigo.LIMITE_EXCEDIDO, descricao)));
    }
}
