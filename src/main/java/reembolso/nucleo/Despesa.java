package reembolso.nucleo;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Despesa com campos e tipos válidos (passo 1a; RN-012). Imutável.
 *
 * <p>{@code categoria} está normalizada por caixa (minúsculas, {@code Locale.ROOT}), mas ainda
 * pode ser uma categoria fora da política: essa recusa é do passo 2 (RN-009). {@code valor} é o
 * valor lido, <b>ainda sem arredondar</b>: o arredondamento (RN-011), o valor zero e o estorno são
 * dos passos 1c e 1d (T-011 e T-012); {@link #comValor(BigDecimal)} devolve a despesa com o valor
 * já arredondado. Os opcionais ausentes já vêm com o padrão ({@code descricao} e
 * {@code fornecedor} vazios, {@code emViagem} falso, {@code quantidadeDiarias} 1).
 * {@code quantidadeDiarias} só é lida em hospedagem; nas demais categorias vale 1 e não é usada.
 *
 * <p>{@code moeda} está em maiúsculas ({@code BRL} quando o campo falta). Depois da conversão
 * (RN-015, T-036) de uma despesa em moeda estrangeira, {@code valor} passa a ser o valor <b>em
 * reais</b> e {@code cambio} guarda a moeda, o valor na moeda, a taxa e a data da cotação; em
 * {@code BRL} o {@code cambio} é nulo e {@code valor} nunca muda de moeda.
 *
 * @param posicao posição na entrada, a partir de 1
 * @param cambio nulo em BRL e antes da conversão
 */
public record Despesa(
        int posicao,
        String id,
        LocalDate data,
        String categoria,
        BigDecimal valor,
        boolean temNotaFiscal,
        boolean emViagem,
        BigInteger quantidadeDiarias,
        String descricao,
        String fornecedor,
        String moeda,
        Cambio cambio) {

    /** Código da moeda das despesas sem conversão (RN-015). */
    public static final String BRL = "BRL";

    public Despesa {
        if (posicao < 1) {
            throw new IllegalArgumentException("posicao deve começar em 1");
        }
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(categoria, "categoria");
        Objects.requireNonNull(valor, "valor");
        Objects.requireNonNull(quantidadeDiarias, "quantidadeDiarias");
        Objects.requireNonNull(descricao, "descricao");
        Objects.requireNonNull(fornecedor, "fornecedor");
        Objects.requireNonNull(moeda, "moeda");
    }

    /** Despesa em reais (o formato da spec 1.4). */
    public Despesa(
            int posicao,
            String id,
            LocalDate data,
            String categoria,
            BigDecimal valor,
            boolean temNotaFiscal,
            boolean emViagem,
            BigInteger quantidadeDiarias,
            String descricao,
            String fornecedor) {
        this(posicao, id, data, categoria, valor, temNotaFiscal, emViagem, quantidadeDiarias, descricao,
                fornecedor, BRL, null);
    }

    /** Verdadeiro se a moeda não é BRL. */
    public boolean emMoedaEstrangeira() {
        return !BRL.equals(moeda);
    }

    /** A mesma despesa com outro valor (usado quando o valor é arredondado, RN-011). */
    public Despesa comValor(BigDecimal novoValor) {
        return new Despesa(posicao, id, data, categoria, novoValor, temNotaFiscal, emViagem,
                quantidadeDiarias, descricao, fornecedor, moeda, cambio);
    }

    /** A despesa já convertida: {@code valorEmReais} vira o {@code valor} e o câmbio fica registrado (RN-015). */
    public Despesa convertida(Cambio novoCambio, BigDecimal valorEmReais) {
        return new Despesa(posicao, id, data, categoria, valorEmReais, temNotaFiscal, emViagem,
                quantidadeDiarias, descricao, fornecedor, moeda, novoCambio);
    }
}
