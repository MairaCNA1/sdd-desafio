package reembolso.nucleo;

import java.math.BigDecimal;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;

/**
 * Monta {@link DespesaBruta} para os testes do núcleo. Começa de uma despesa válida no formato
 * original (sem {@code em_viagem} nem {@code quantidade_diarias}) e permite trocar cada campo.
 */
final class DespesaBrutaDeTeste {

    private int posicao = 1;
    private Bruto id = texto("d-001");
    private Bruto data = texto("2026-07-03");
    private Bruto categoria = texto("alimentacao");
    private Bruto descricao = Bruto.AUSENTE;
    private Bruto fornecedor = Bruto.AUSENTE;
    private Bruto valor = numero("72.50");
    private Bruto temNotaFiscal = bool(true);
    private Bruto emViagem = Bruto.AUSENTE;
    private Bruto quantidadeDiarias = Bruto.AUSENTE;

    static DespesaBrutaDeTeste umaDespesa() {
        return new DespesaBrutaDeTeste();
    }

    static Bruto texto(String valor) {
        return new Bruto.Texto(valor);
    }

    /** Número como o leitor o classificaria: inteiro só se escrito sem ponto nem expoente. */
    static Bruto numero(String escrito) {
        boolean inteiro = escrito.matches("-?\\d+");
        return new Bruto.Numero(new BigDecimal(escrito), inteiro);
    }

    static Bruto bool(boolean valor) {
        return new Bruto.Booleano(valor);
    }

    DespesaBrutaDeTeste posicao(int posicao) {
        this.posicao = posicao;
        return this;
    }

    DespesaBrutaDeTeste id(Bruto id) {
        this.id = id;
        return this;
    }

    DespesaBrutaDeTeste data(Bruto data) {
        this.data = data;
        return this;
    }

    DespesaBrutaDeTeste categoria(String categoria) {
        this.categoria = texto(categoria);
        return this;
    }

    DespesaBrutaDeTeste categoria(Bruto categoria) {
        this.categoria = categoria;
        return this;
    }

    DespesaBrutaDeTeste descricao(Bruto descricao) {
        this.descricao = descricao;
        return this;
    }

    DespesaBrutaDeTeste fornecedor(Bruto fornecedor) {
        this.fornecedor = fornecedor;
        return this;
    }

    DespesaBrutaDeTeste valor(Bruto valor) {
        this.valor = valor;
        return this;
    }

    DespesaBrutaDeTeste temNotaFiscal(Bruto temNotaFiscal) {
        this.temNotaFiscal = temNotaFiscal;
        return this;
    }

    DespesaBrutaDeTeste emViagem(Bruto emViagem) {
        this.emViagem = emViagem;
        return this;
    }

    DespesaBrutaDeTeste quantidadeDiarias(Bruto quantidadeDiarias) {
        this.quantidadeDiarias = quantidadeDiarias;
        return this;
    }

    DespesaBruta build() {
        return new DespesaBruta(posicao, id, data, categoria, descricao, fornecedor, valor,
                temNotaFiscal, emViagem, quantidadeDiarias);
    }
}
