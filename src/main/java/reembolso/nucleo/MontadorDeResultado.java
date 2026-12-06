package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;

/**
 * Passo 7: registro (spec 2.0, seção 8, passo 7; seção 4.2; RN-013, RN-004, AMB-019; T-022). Monta um
 * {@link ResultadoDespesa} por despesa, na posição original, e calcula as contagens e os totais.
 *
 * <ul>
 *   <li>Despesa decidida pela passagem C: valor original arredondado, aprovado e recusado da
 *       {@link Decisao}, o status derivado delas, {@code limite_aplicado} (o teto que valeu), a
 *       condição de viagem e, se não for integral, o único motivo.
 *   <li>Despesa já recusada (passagens A e B): status {@code recusada}, aprovado 0,00, um só motivo,
 *       {@code limite_aplicado} nulo, e valores de {@link ValoresDeRecusa} (valor lido: original
 *       arredondado e recusado igual ao original positivo; valor não lido: original nulo e 0,00).
 *       Id, data, categoria e {@code em_viagem} saem do que foi possível ler (RN-012): campo
 *       ilegível sai nulo; {@code em_viagem} ausente sai falso.
 * </ul>
 *
 * <p>{@code total_estornos_ignorados} soma só o valor das despesas recusadas com
 * {@code VALOR_NEGATIVO} (RN-010). Sem estado: a mesma entrada dá o mesmo resultado (RN-013).
 */
final class MontadorDeResultado {

    private static final BigDecimal ZERO = Dinheiro.arredondar(BigDecimal.ZERO);

    private MontadorDeResultado() {}

    /**
     * Um resultado por despesa. {@code brutas} e {@code desfechos} têm o mesmo tamanho e a mesma
     * ordem (a passagem C devolve um desfecho por despesa recebida).
     */
    static List<ResultadoDespesa> montar(List<DespesaBruta> brutas, List<Desfecho> desfechos) {
        if (brutas.size() != desfechos.size()) {
            throw new IllegalArgumentException("deve haver um desfecho por despesa da entrada");
        }
        List<ResultadoDespesa> resultados = new ArrayList<>(desfechos.size());
        for (Desfecho desfecho : desfechos) {
            resultados.add(switch (desfecho) {
                case Desfecho.Decidida d -> deDecisao(d.decisao());
                case Desfecho.JaRecusada r -> deRecusa(r.recusada());
            });
        }
        return List.copyOf(resultados);
    }

    private static ResultadoDespesa deDecisao(Decisao decisao) {
        Despesa d = decisao.despesa();
        return new ResultadoDespesa(
                d.posicao(), d.id(), d.data(), d.categoria(), d.valor(),
                decisao.valorAprovado(), decisao.valorRecusado(), decisao.status(),
                d.emViagem(), decisao.limiteAplicado(), decisao.motivo().stream().toList(), d.cambio());
    }

    private static ResultadoDespesa deRecusa(AvaliacaoDaDespesa.Recusada recusada) {
        DespesaBruta b = recusada.bruta();
        Optional<String> estrangeira = ValidacaoDeCampos.moeda(b.moeda()).filter(m -> !Despesa.BRL.equals(m));
        Despesa convertida = recusada.lida().filter(l -> l.cambio() != null).orElse(null);
        ValoresDeRecusa valores = estrangeira.isEmpty()
                ? ValoresDeRecusa.de(b.valor())
                : convertida != null ? ValoresDeRecusa.deReais(convertida.valor()) : ValoresDeRecusa.semConversao();
        return new ResultadoDespesa(
                b.posicao(), textoOuNulo(b.id()), dataOuNula(b.data()), categoriaOuNula(b.categoria()),
                valores.valorOriginal(), valores.valorAprovado(), valores.valorRecusado(), Status.RECUSADA,
                emViagemOuNulo(b.emViagem()), null, List.of(recusada.motivo()),
                estrangeira.isEmpty() ? null : cambioDaRecusa(estrangeira.get(), b, convertida));
    }

    /** Campos de câmbio de uma despesa de moeda estrangeira recusada (AMB-035). */
    private static Cambio cambioDaRecusa(String moeda, DespesaBruta b, Despesa convertida) {
        if (convertida != null) {
            return convertida.cambio();
        }
        BigDecimal valorNaMoeda = b.valor() instanceof Bruto.Numero n ? Dinheiro.arredondar(n.valor()) : null;
        return new Cambio(moeda, valorNaMoeda, null, null);
    }

    private static String textoOuNulo(Bruto bruto) {
        return bruto instanceof Bruto.Texto t ? t.valor() : null;
    }

    private static LocalDate dataOuNula(Bruto bruto) {
        return bruto instanceof Bruto.Texto t ? Formatos.data(t.valor()).orElse(null) : null;
    }

    private static String categoriaOuNula(Bruto bruto) {
        return bruto instanceof Bruto.Texto t ? Categoria.normalizar(t.valor()) : null;
    }

    private static Boolean emViagemOuNulo(Bruto bruto) {
        return switch (bruto) {
            case Bruto.Booleano b -> b.valor();
            case Bruto.Ausente a -> Boolean.FALSE;
            default -> null;
        };
    }

    /** Contagens e totais, somados a partir das linhas (RN-013). */
    static Totais totais(List<ResultadoDespesa> resultados) {
        int integrais = 0;
        int parciais = 0;
        int recusadas = 0;
        BigDecimal aprovado = ZERO;
        BigDecimal recusado = ZERO;
        BigDecimal estornos = ZERO;
        for (ResultadoDespesa r : resultados) {
            switch (r.status()) {
                case APROVADA_INTEGRAL -> integrais++;
                case APROVADA_PARCIAL -> parciais++;
                case RECUSADA -> recusadas++;
            }
            aprovado = aprovado.add(r.valorAprovado());
            recusado = recusado.add(r.valorRecusado());
            if (ehEstorno(r)) {
                estornos = estornos.add(r.valorOriginal());
            }
        }
        return new Totais(resultados.size(), integrais, parciais, recusadas, aprovado, recusado, estornos);
    }

    private static boolean ehEstorno(ResultadoDespesa r) {
        Optional<Motivo> motivo = r.motivos().stream().findFirst();
        return motivo.isPresent() && motivo.get().codigo() == Codigo.VALOR_NEGATIVO && r.valorOriginal() != null;
    }
}
