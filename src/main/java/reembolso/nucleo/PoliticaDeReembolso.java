package reembolso.nucleo;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * A política `padrao` mais as tabelas por centro de custo (spec 2.0, seção 4.3 e RN-014; plan.md,
 * DT-013; T-031).
 *
 * <p>Cada centro cadastrado vira uma {@link Politica} já mesclada: as categorias que a tabela do
 * centro declara (inclusive com limite 0,00) valem no lugar das do {@code padrao}, e as que ela não
 * declara caem no {@code padrao} (AMB-025). Fator de viagem e limiar de nota fiscal são únicos, do
 * arquivo (AMB-037). A busca do centro é exata: distingue maiúsculas e minúsculas e não aparta
 * espaços (AMB-024). Sem centros, a política é só o {@code padrao} (v3 embutida). Imutável.
 */
public final class PoliticaDeReembolso {

    private final Politica padrao;
    private final Map<String, Politica> centros;

    private PoliticaDeReembolso(Politica padrao, Map<String, Politica> centros) {
        this.padrao = Objects.requireNonNull(padrao, "padrao");
        this.centros = Collections.unmodifiableMap(new LinkedHashMap<>(centros));
    }

    /** A política v3 embutida: um único conjunto de limites, sem centros de custo. */
    public static PoliticaDeReembolso v3() {
        return de(Politica.v3());
    }

    /** Uma política sem centros de custo (nunca emite o aviso de centro sem política). */
    public static PoliticaDeReembolso de(Politica padrao) {
        return new PoliticaDeReembolso(padrao, Map.of());
    }

    /**
     * Política com centros de custo.
     *
     * @param regrasDoPadrao categoria → regra do {@code padrao}
     * @param regrasPorCentro centro → (categoria → regra declarada pelo centro)
     * @throws IllegalArgumentException se um bloco tem duas categorias que só diferem na caixa
     */
    public static PoliticaDeReembolso de(
            Map<String, RegraDeCategoria> regrasDoPadrao,
            Map<String, Map<String, RegraDeCategoria>> regrasPorCentro,
            BigDecimal fatorViagem,
            BigDecimal limiarNotaFiscal) {
        Politica padrao = new Politica(regrasDoPadrao, fatorViagem, limiarNotaFiscal);
        Map<String, Politica> centros = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, RegraDeCategoria>> centro : regrasPorCentro.entrySet()) {
            Map<String, RegraDeCategoria> mescladas = new TreeMap<>(padrao.regras());
            Map<String, RegraDeCategoria> doCentro = new TreeMap<>();
            for (Map.Entry<String, RegraDeCategoria> regra : centro.getValue().entrySet()) {
                String nome = Politica.normalizar(regra.getKey());
                if (doCentro.put(nome, regra.getValue()) != null) {
                    throw new IllegalArgumentException("centro '" + centro.getKey()
                            + "': categoria repetida (só difere na caixa): " + nome);
                }
            }
            mescladas.putAll(doCentro);
            centros.put(centro.getKey(), new Politica(mescladas, fatorViagem, limiarNotaFiscal));
        }
        return new PoliticaDeReembolso(padrao, centros);
    }

    /** O {@code padrao}: vale para centro não cadastrado, ausente ou inválido. */
    public Politica padrao() {
        return padrao;
    }

    /** Verdadeiro se há ao menos um centro cadastrado (condição do aviso, RN-014). */
    public boolean temCentros() {
        return !centros.isEmpty();
    }

    /**
     * A política aplicada a um centro: a mesclada se cadastrado (busca exata), senão o
     * {@code padrao} (AMB-023); {@code null} ou centro desconhecido valem o padrão.
     */
    public Politica paraCentro(String centroDeCusto) {
        return centroDeCusto == null ? padrao : doCentro(centroDeCusto).orElse(padrao);
    }

    /** A política mesclada de um centro cadastrado (busca exata); vazio se não cadastrado. */
    public Optional<Politica> doCentro(String centroDeCusto) {
        return Optional.ofNullable(centros.get(centroDeCusto));
    }
}
