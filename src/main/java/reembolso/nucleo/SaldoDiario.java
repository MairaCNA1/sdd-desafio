package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Saldo diário compartilhado por categoria e data (spec 1.3, seção 8, passo 6; RN-001, RN-004,
 * RN-006, AMB-001, AMB-002, AMB-003; T-020). O mecanismo é genérico: o saldo de cada par
 * (categoria, data) começa no teto do dia e as despesas, na ordem em que chegam, consomem dele até
 * o menor entre o seu valor e o saldo restante. O saldo de um dia não acumula para o seguinte, e o
 * saldo de uma categoria é independente do de outra.
 *
 * <ul>
 *   <li>Coube inteira: aprovada integral, sem motivo.
 *   <li>Coube parte e o saldo do dia ainda não estava zerado: aprovação parcial com
 *       {@code LIMITE_EXCEDIDO}.
 *   <li>O saldo do dia já estava zerado por despesas anteriores: recusada com
 *       {@code SALDO_DIARIO_ESGOTADO}, aprovado 0,00.
 * </ul>
 *
 * <p>Só despesas elegíveis devem ser aplicadas aqui (quem chama é a {@link PassagemC}): uma despesa
 * recusada em qualquer passo anterior nunca chega e portanto não consome saldo. O teto do dia vem
 * de {@link LimiteDaDespesa}; como a passagem B garante a mesma condição de viagem dentro de
 * (categoria, data), o teto é o mesmo para todas as despesas do par, e vale o da primeira. Esta
 * classe tem estado: uma instância por processamento, usada em uma só passagem.
 */
final class SaldoDiario {

    private record Dia(String categoria, LocalDate data) {}

    private final Map<Dia, BigDecimal> restante = new HashMap<>();

    /** Consome o saldo do dia da despesa e devolve a decisão. {@code tetoDoDia} em escala 2. */
    Decisao aplicar(Despesa despesa, BigDecimal tetoDoDia) {
        Dia dia = new Dia(Categoria.normalizar(despesa.categoria()), despesa.data());
        BigDecimal saldo = restante.getOrDefault(dia, tetoDoDia);
        BigDecimal valor = despesa.valor();
        BigDecimal aprovado = valor.min(saldo);
        restante.put(dia, saldo.subtract(aprovado));

        if (aprovado.compareTo(valor) == 0) {
            return new Decisao(despesa, tetoDoDia, aprovado, Optional.empty());
        }
        Motivo motivo = saldo.signum() == 0 ? esgotado(despesa, tetoDoDia) : excedido(despesa, tetoDoDia, saldo, aprovado);
        return new Decisao(despesa, tetoDoDia, aprovado, Optional.of(motivo));
    }

    private static Motivo esgotado(Despesa despesa, BigDecimal teto) {
        String descricao = "Despesa na posição " + despesa.posicao() + ": o saldo diário de " + despesa.categoria()
                + " em " + despesa.data() + " (" + teto.toPlainString()
                + ") já foi totalmente consumido por despesas anteriores.";
        return new Motivo(Codigo.SALDO_DIARIO_ESGOTADO, descricao);
    }

    private static Motivo excedido(Despesa despesa, BigDecimal teto, BigDecimal saldo, BigDecimal aprovado) {
        String descricao = "Despesa na posição " + despesa.posicao() + ": valor " + despesa.valor().toPlainString()
                + " passa do saldo restante de " + saldo.toPlainString() + " do dia " + despesa.data()
                + " (teto " + teto.toPlainString() + "); aprovado " + aprovado.toPlainString() + " e recusado "
                + despesa.valor().subtract(aprovado).toPlainString() + ".";
        return new Motivo(Codigo.LIMITE_EXCEDIDO, descricao);
    }
}
