package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Tabela de câmbio: por moeda, a taxa (reais por uma unidade) de cada data (spec 2.0, seção 4.3 e
 * RN-015; D-006; plan.md, DT-014; T-035). Imutável.
 *
 * <p>A busca é por moeda: devolve a cotação da data ou, se a moeda não tem cotação nessa data, a
 * mais recente anterior, de qualquer idade (AMB-030). Não existe cotação posterior à data, nem de
 * outra moeda, que sirva (AMB-031). A taxa não é arredondada aqui: a conversão e seus dois
 * arredondamentos são da RN-015.
 */
public final class TabelaDeCambio {

    private static final TabelaDeCambio VAZIA = new TabelaDeCambio(Map.of());

    /** A taxa escolhida e a data da cotação de onde ela veio (campo {@code data_cotacao}). */
    public record Cotacao(BigDecimal taxa, LocalDate dataDaCotacao) {
        public Cotacao {
            Objects.requireNonNull(taxa, "taxa");
            Objects.requireNonNull(dataDaCotacao, "dataDaCotacao");
        }
    }

    private final Map<String, TreeMap<LocalDate, BigDecimal>> taxas;

    private TabelaDeCambio(Map<String, TreeMap<LocalDate, BigDecimal>> taxas) {
        this.taxas = taxas;
    }

    /** Sem nenhuma taxa: só despesas em BRL são calculadas (RN-015, seção 4.3). */
    public static TabelaDeCambio vazia() {
        return VAZIA;
    }

    /**
     * @param taxasPorData data → (moeda em maiúsculas → taxa maior que zero)
     * @throws IllegalArgumentException se uma taxa não é maior que zero
     */
    public static TabelaDeCambio de(Map<LocalDate, Map<String, BigDecimal>> taxasPorData) {
        Map<String, TreeMap<LocalDate, BigDecimal>> porMoeda = new HashMap<>();
        for (Map.Entry<LocalDate, Map<String, BigDecimal>> dia : taxasPorData.entrySet()) {
            for (Map.Entry<String, BigDecimal> moeda : dia.getValue().entrySet()) {
                BigDecimal taxa = Objects.requireNonNull(moeda.getValue(), "taxa");
                if (taxa.signum() <= 0) {
                    throw new IllegalArgumentException(
                            "taxa de " + moeda.getKey() + " em " + dia.getKey() + " deve ser maior que zero");
                }
                porMoeda.computeIfAbsent(moeda.getKey(), m -> new TreeMap<>()).put(dia.getKey(), taxa);
            }
        }
        return new TabelaDeCambio(Collections.unmodifiableMap(porMoeda));
    }

    /** A cotação da moeda (maiúsculas) na data ou a mais recente anterior; vazio se não há. */
    public Optional<Cotacao> buscar(String moeda, LocalDate data) {
        TreeMap<LocalDate, BigDecimal> datas = taxas.get(moeda);
        if (datas == null) {
            return Optional.empty();
        }
        Map.Entry<LocalDate, BigDecimal> entrada = datas.floorEntry(data);
        return entrada == null
                ? Optional.empty()
                : Optional.of(new Cotacao(entrada.getValue(), entrada.getKey()));
    }
}
