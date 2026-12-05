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
 * @param posicao posição na entrada, a partir de 1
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
        String fornecedor) {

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
    }

    /** A mesma despesa com outro valor (usado quando o valor é arredondado, RN-011). */
    public Despesa comValor(BigDecimal novoValor) {
        return new Despesa(posicao, id, data, categoria, novoValor, temNotaFiscal, emViagem,
                quantidadeDiarias, descricao, fornecedor);
    }
}
