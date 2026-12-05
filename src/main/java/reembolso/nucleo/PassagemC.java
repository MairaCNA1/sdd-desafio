package reembolso.nucleo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Passagem C: limite e saldo (spec 1.3, seção 8, passos 5 segunda metade e 6; RN-001, RN-003,
 * RN-004, RN-006; plan.md, DT-001; T-019, T-020).
 *
 * <p>Percorre, na ordem do arquivo, o resultado da passagem B. As despesas já recusadas passam
 * intactas ({@link Desfecho.JaRecusada}) e nunca tocam em saldo. Cada despesa elegível é decidida
 * pela categoria:
 *
 * <ul>
 *   <li>hospedagem: despesa a despesa contra o seu teto, sem saldo compartilhado
 *       ({@link ReembolsoDeHospedagem}, T-019);
 *   <li>alimentação: saldo diário compartilhado por data, no teto de 60,00 (90,00 em viagem), com
 *       aprovação parcial e {@code SALDO_DIARIO_ESGOTADO} ({@link SaldoDiario}, T-020);
 *   <li>transporte urbano: o mesmo mecanismo, com o seu teto, é da T-021; até lá uma despesa de
 *       transporte elegível lança {@link UnsupportedOperationException}.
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
        Categoria categoria = Categoria.de(despesa.categoria())
                .orElseThrow(() -> new IllegalArgumentException("categoria fora da política: " + despesa.categoria()));
        return switch (categoria) {
            case HOSPEDAGEM -> ReembolsoDeHospedagem.aplicar(despesa, politica);
            case ALIMENTACAO -> saldo.aplicar(despesa, LimiteDaDespesa.de(despesa, politica));
            case TRANSPORTE_URBANO -> throw new UnsupportedOperationException(
                    "Saldo diário de transporte urbano ainda não implementado (T-021).");
        };
    }
}
