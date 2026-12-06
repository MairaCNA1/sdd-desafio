package reembolso.entrada;

import java.util.Objects;

/**
 * Uma despesa da entrada, com cada campo ainda bruto (plan.md, seção 3).
 *
 * @param posicao posição na lista {@code despesas}, a partir de 1
 */
public record DespesaBruta(
        int posicao,
        Bruto id,
        Bruto data,
        Bruto categoria,
        Bruto descricao,
        Bruto fornecedor,
        Bruto valor,
        Bruto temNotaFiscal,
        Bruto emViagem,
        Bruto quantidadeDiarias,
        Bruto moeda) {

    public DespesaBruta {
        if (posicao < 1) {
            throw new IllegalArgumentException("posicao deve começar em 1");
        }
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(categoria, "categoria");
        Objects.requireNonNull(descricao, "descricao");
        Objects.requireNonNull(fornecedor, "fornecedor");
        Objects.requireNonNull(valor, "valor");
        Objects.requireNonNull(temNotaFiscal, "temNotaFiscal");
        Objects.requireNonNull(emViagem, "emViagem");
        Objects.requireNonNull(quantidadeDiarias, "quantidadeDiarias");
        Objects.requireNonNull(moeda, "moeda");
    }

    /** Despesa sem o campo {@code moeda} (o formato da spec 1.4: vale BRL). */
    public DespesaBruta(
            int posicao,
            Bruto id,
            Bruto data,
            Bruto categoria,
            Bruto descricao,
            Bruto fornecedor,
            Bruto valor,
            Bruto temNotaFiscal,
            Bruto emViagem,
            Bruto quantidadeDiarias) {
        this(posicao, id, data, categoria, descricao, fornecedor, valor, temNotaFiscal, emViagem,
                quantidadeDiarias, Bruto.AUSENTE);
    }

    /** Item da lista que não é um objeto: todos os campos ausentes (plan.md, seção 3). */
    public static DespesaBruta semCampos(int posicao) {
        return new DespesaBruta(
                posicao,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE,
                Bruto.AUSENTE);
    }
}
