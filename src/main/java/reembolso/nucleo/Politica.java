package reembolso.nucleo;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Parâmetros de uma política de reembolso: regras por categoria, fator de viagem e limiar de nota
 * fiscal (plan.md, seção 4, DT-013; T-002, T-031).
 *
 * <p>Objeto imutável injetado no motor. A política deixou de ter três categorias fixas: ela guarda
 * um mapa categoria → {@link RegraDeCategoria} (nomes em minúsculas, RN-009). O limite efetivo de uma
 * despesa é o limite base, vezes o fator de viagem quando {@code em_viagem}, e, se a periodicidade
 * é {@link Periodicidade#DIARIA}, vezes a quantidade de diárias (RN-003, RN-006). Categoria com
 * limite 0,00 é não reembolsável (RN-009); categoria ausente do mapa também.
 *
 * <p>A política v3 é {@link #v3()}; o construtor de cinco valores e os métodos
 * {@code limiteAlimentacao}, {@code limiteTransporte} e {@code limiteHospedagem} existem para a
 * política v3 e para os testes do Desafio 1 (alimentação, transporte e hospedagem sempre declaradas).
 */
public record Politica(
        Map<String, RegraDeCategoria> regras,
        BigDecimal fatorViagem,
        BigDecimal limiarNotaFiscal) {

    private static final int ESCALA = 2;
    private static final String ALIMENTACAO = "alimentacao";
    private static final String TRANSPORTE = "transporte_urbano";
    private static final String HOSPEDAGEM = "hospedagem";

    /** Valida e normaliza: nomes em minúsculas, escala 2, hospedagem {@code diaria} e as demais {@code dia}. */
    public Politica {
        Objects.requireNonNull(regras, "regras");
        TreeMap<String, RegraDeCategoria> normalizadas = new TreeMap<>();
        for (Map.Entry<String, RegraDeCategoria> entrada : regras.entrySet()) {
            String nome = normalizar(Objects.requireNonNull(entrada.getKey(), "categoria"));
            RegraDeCategoria regra = Objects.requireNonNull(entrada.getValue(), "regra");
            if (normalizadas.put(nome, regra) != null) {
                throw new IllegalArgumentException("categoria repetida (só difere na caixa): " + nome);
            }
            Periodicidade esperada = HOSPEDAGEM.equals(nome) ? Periodicidade.DIARIA : Periodicidade.DIA;
            if (regra.periodicidade() != esperada) {
                throw new IllegalArgumentException("categoria '" + nome + "' deve ter periodicidade '"
                        + esperada.texto() + "'");
            }
        }
        regras = Collections.unmodifiableMap(normalizadas);
        fatorViagem = positivoEmEscala2(fatorViagem, "fatorViagem");
        limiarNotaFiscal = positivoEmEscala2(limiarNotaFiscal, "limiarNotaFiscal");
    }

    /**
     * Política de alimentação, transporte urbano e hospedagem (v3): os três limites devem ser
     * positivos.
     */
    public Politica(
            BigDecimal limiteAlimentacao,
            BigDecimal limiteTransporte,
            BigDecimal limiteHospedagemPorDiaria,
            BigDecimal fatorViagem,
            BigDecimal limiarNotaFiscal) {
        this(
                Map.of(
                        ALIMENTACAO, new RegraDeCategoria(positivo(limiteAlimentacao, "limiteAlimentacao"), Periodicidade.DIA),
                        TRANSPORTE, new RegraDeCategoria(positivo(limiteTransporte, "limiteTransporte"), Periodicidade.DIA),
                        HOSPEDAGEM,
                        new RegraDeCategoria(
                                positivo(limiteHospedagemPorDiaria, "limiteHospedagemPorDiaria"), Periodicidade.DIARIA)),
                fatorViagem,
                limiarNotaFiscal);
    }

    /** A política v3 do RH, com os valores da spec 1.4 (e o {@code padrao} do arquivo v4). */
    public static Politica v3() {
        return new Politica(
                new BigDecimal("60.00"),
                new BigDecimal("80.00"),
                new BigDecimal("250.00"),
                new BigDecimal("1.50"),
                new BigDecimal("100.00"));
    }

    /** A regra da categoria (nome sem distinção de caixa); vazio se a política não a declara. */
    public Optional<RegraDeCategoria> regra(String categoria) {
        return Optional.ofNullable(regras.get(normalizar(categoria)));
    }

    /** Verdadeiro se a categoria está declarada com limite maior que zero (RN-009, AMB-026). */
    public boolean reembolsa(String categoria) {
        return regra(categoria).map(RegraDeCategoria::reembolsavel).orElse(false);
    }

    /**
     * Limite de uma despesa, em escala 2: base, vezes o fator se em viagem, vezes a quantidade de
     * diárias se a categoria é por diária (RN-001 a RN-003, RN-006, RN-016). Não há teto para a
     * quantidade (plan.md, DT-011).
     *
     * @param quantidadeDiarias inteiro positivo, já validado pela RN-012 (ignorado se a regra é por dia)
     * @throws IllegalArgumentException se a categoria não está na política
     */
    public BigDecimal limite(String categoria, boolean emViagem, BigInteger quantidadeDiarias) {
        Objects.requireNonNull(quantidadeDiarias, "quantidadeDiarias");
        RegraDeCategoria regra = regra(categoria).orElseThrow(
                () -> new IllegalArgumentException("categoria fora da política: " + categoria));
        BigDecimal limite = aplicarViagem(regra.limite(), emViagem);
        if (regra.periodicidade() == Periodicidade.DIARIA) {
            if (quantidadeDiarias.signum() <= 0) {
                throw new IllegalArgumentException("quantidadeDiarias deve ser positiva");
            }
            limite = limite.multiply(new BigDecimal(quantidadeDiarias)).setScale(ESCALA, RoundingMode.HALF_UP);
        }
        return limite;
    }

    /** Limite base de alimentação (política v3 ou outra que a declare). */
    public BigDecimal limiteAlimentacao() {
        return base(ALIMENTACAO);
    }

    /** Limite base de transporte urbano. */
    public BigDecimal limiteTransporte() {
        return base(TRANSPORTE);
    }

    /** Limite base de hospedagem por diária. */
    public BigDecimal limiteHospedagemPorDiaria() {
        return base(HOSPEDAGEM);
    }

    /** Limite diário de alimentação: 60,00, ou 90,00 em viagem (RN-001, RN-006). */
    public BigDecimal limiteAlimentacao(boolean emViagem) {
        return limite(ALIMENTACAO, emViagem, BigInteger.ONE);
    }

    /** Limite diário de transporte urbano: 80,00, ou 120,00 em viagem (RN-002, RN-006). */
    public BigDecimal limiteTransporte(boolean emViagem) {
        return limite(TRANSPORTE, emViagem, BigInteger.ONE);
    }

    /** Limite de uma hospedagem: por diária, vezes a quantidade (RN-003, RN-006). */
    public BigDecimal limiteHospedagem(boolean emViagem, BigInteger quantidadeDiarias) {
        return limite(HOSPEDAGEM, emViagem, quantidadeDiarias);
    }

    /**
     * Nota fiscal é exigida quando o valor, já arredondado, é estritamente maior que o limiar
     * (RN-005). Usa {@code compareTo}, nunca {@code equals}, para ignorar diferença de escala.
     */
    public boolean exigeNotaFiscal(BigDecimal valorArredondado) {
        Objects.requireNonNull(valorArredondado, "valorArredondado");
        return valorArredondado.compareTo(limiarNotaFiscal) > 0;
    }

    /** Minúsculas com {@link Locale#ROOT}: a única normalização do nome da categoria (RN-009). */
    static String normalizar(String categoria) {
        return categoria.toLowerCase(Locale.ROOT);
    }

    private BigDecimal base(String categoria) {
        return regra(categoria)
                .orElseThrow(() -> new IllegalStateException("categoria não declarada: " + categoria))
                .limite();
    }

    private BigDecimal aplicarViagem(BigDecimal base, boolean emViagem) {
        return emViagem ? base.multiply(fatorViagem).setScale(ESCALA, RoundingMode.HALF_UP) : base;
    }

    private static BigDecimal positivo(BigDecimal valor, String nome) {
        Objects.requireNonNull(valor, nome);
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException(nome + " deve ser positivo");
        }
        return valor;
    }

    private static BigDecimal positivoEmEscala2(BigDecimal valor, String nome) {
        positivo(valor, nome);
        return valor.setScale(ESCALA, RoundingMode.UNNECESSARY);
    }
}
