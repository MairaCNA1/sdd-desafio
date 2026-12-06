package reembolso.nucleo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Passagem C: limite e saldo (spec 2.0, seção 8, passos 5 segunda metade e 6; RN-001, RN-003,
 * RN-004, RN-006, RN-016; plan.md, DT-001, DT-013; T-019, T-020, T-031).
 *
 * <p>Percorre, na ordem do arquivo, o resultado da passagem B. As despesas já recusadas passam
 * intactas ({@link Desfecho.JaRecusada}) e nunca tocam em saldo. Cada despesa elegível é decidida
 * pela {@link Periodicidade} da regra da sua categoria na {@link Politica} (limites vêm dela):
 *
 * <ul>
 *   <li>{@code DIARIA} (hospedagem): despesa a despesa contra o seu teto, sem saldo compartilhado
 *       ({@link ReembolsoDeHospedagem}, T-019);
 *   <li>{@code DIA} (alimentação, transporte urbano, representação e outras): saldo diário
 *       compartilhado por (categoria, data), com aprovação parcial e {@code SALDO_DIARIO_ESGOTADO}
 *       ({@link SaldoDiario}, T-020, T-021); o saldo de uma categoria é independente do de outra.
 * </ul>
 *
 * <p>Os saldos nascem a cada chamada de {@link #avaliar}: a mesma instância pode ser reutilizada e
 * o resultado só depende da entrada, inclusive da ordem das despesas (RN-001).
 */
final class PassagemC {

    private final Politica politica;

    PassagemC(Politica politica) {
        this.politica = Objects.requireNonNull(politica, "politica");
    }

    /** Um desfecho por despesa, na mesma ordem e com o mesmo tamanho da lista recebida. */
    List<Desfecho> avaliar(List<AvaliacaoDaDespesa> daPassagemB) {
        SaldoDiario saldo = new SaldoDiario();
        List<Desfecho> desfechos = new ArrayList<>(daPassagemB.size());
        for (AvaliacaoDaDespesa avaliacao : daPassagemB) {
            switch (avaliacao) {
                case AvaliacaoDaDespesa.Recusada r -> desfechos.add(new Desfecho.JaRecusada(r));
                case AvaliacaoDaDespesa.Elegivel e -> desfechos.add(new Desfecho.Decidida(decidir(e.despesa(), saldo)));
            }
        }
        return List.copyOf(desfechos);
    }

    private Decisao decidir(Despesa despesa, SaldoDiario saldo) {
        RegraDeCategoria regra = politica.regra(despesa.categoria())
                .orElseThrow(() -> new IllegalArgumentException("categoria fora da política: " + despesa.categoria()));
        return switch (regra.periodicidade()) {
            case DIARIA -> ReembolsoDeHospedagem.aplicar(despesa, politica);
            case DIA -> saldo.aplicar(despesa, LimiteDaDespesa.de(despesa, politica));
        };
    }
}
