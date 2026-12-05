package reembolso.nucleo;

import java.math.BigInteger;
import java.time.LocalDate;
import java.util.Locale;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;

/**
 * Passo 1a: campos e tipos válidos de uma despesa (spec 1.2, seção 8, passo 1; RN-012, RN-003;
 * T-009). Nunca lança exceção por dado ruim: despesa inválida vira {@link ResultadoDaValidacao.Invalida}
 * com código {@code DADOS_INVALIDOS}.
 *
 * <ul>
 *   <li>Obrigatórios ({@code id}, {@code data}, {@code categoria}, {@code valor},
 *       {@code tem_nota_fiscal}): ausente, {@code null} ou de tipo errado invalida; {@code data}
 *       também precisa ser uma data de calendário válida.
 *   <li>Opcionais: ausente usa o padrão; presente com tipo errado, ou {@code null}, invalida
 *       ({@code descricao}, {@code fornecedor}, {@code em_viagem}).
 *   <li>{@code quantidade_diarias}: só é lida e validada em hospedagem (categoria normalizada
 *       por caixa); aí precisa ser inteiro positivo escrito como inteiro ({@code 2.0} e
 *       {@code 2e0} não valem). Nas demais categorias é ignorada, qualquer que seja o valor.
 * </ul>
 *
 * <p>Fora desta etapa: {@code id} repetido (T-010), valor ilegível/zero/arredondamento (T-011),
 * estorno (T-012), competência (T-013) e categoria da política (T-014). Quando há mais de um
 * campo inválido, a descrição cita o primeiro, na ordem acima (detalhe de redação; o código é o
 * mesmo).
 */
final class ValidacaoDeCampos {

    /** Categoria cuja despesa lê {@code quantidade_diarias} (RN-003). */
    private static final String HOSPEDAGEM = "hospedagem";

    private ValidacaoDeCampos() {}

    static ResultadoDaValidacao validar(DespesaBruta b) {
        if (!(b.id() instanceof Bruto.Texto id)) {
            return invalida(b, "id", "texto", b.id());
        }
        if (!(b.data() instanceof Bruto.Texto dataTexto)) {
            return invalida(b, "data", "data no formato AAAA-MM-DD", b.data());
        }
        LocalDate data = Formatos.data(dataTexto.valor()).orElse(null);
        if (data == null) {
            return invalida(b, "data", "data válida no formato AAAA-MM-DD", b.data());
        }
        if (!(b.categoria() instanceof Bruto.Texto categoriaTexto)) {
            return invalida(b, "categoria", "texto", b.categoria());
        }
        if (!(b.valor() instanceof Bruto.Numero valor)) {
            return invalida(b, "valor", "número", b.valor());
        }
        if (!(b.temNotaFiscal() instanceof Bruto.Booleano temNota)) {
            return invalida(b, "tem_nota_fiscal", "verdadeiro ou falso", b.temNotaFiscal());
        }

        boolean emViagem;
        switch (b.emViagem()) {
            case Bruto.Ausente a -> emViagem = false;
            case Bruto.Booleano bool -> emViagem = bool.valor();
            default -> {
                return invalida(b, "em_viagem", "verdadeiro ou falso", b.emViagem());
            }
        }

        String categoria = categoriaTexto.valor().toLowerCase(Locale.ROOT);
        BigInteger quantidadeDiarias = BigInteger.ONE;
        if (HOSPEDAGEM.equals(categoria)) {
            switch (b.quantidadeDiarias()) {
                case Bruto.Ausente a -> { /* ausente vale 1 diária */ }
                case Bruto.Numero n when n.escritoComoInteiro() && n.valor().signum() > 0 ->
                        quantidadeDiarias = n.valor().toBigIntegerExact();
                default -> {
                    return invalida(b, "quantidade_diarias",
                            "inteiro positivo escrito como número inteiro (sem parte decimal nem expoente)",
                            b.quantidadeDiarias());
                }
            }
        }

        String descricao;
        switch (b.descricao()) {
            case Bruto.Ausente a -> descricao = "";
            case Bruto.Texto t -> descricao = t.valor();
            default -> {
                return invalida(b, "descricao", "texto", b.descricao());
            }
        }
        String fornecedor;
        switch (b.fornecedor()) {
            case Bruto.Ausente a -> fornecedor = "";
            case Bruto.Texto t -> fornecedor = t.valor();
            default -> {
                return invalida(b, "fornecedor", "texto", b.fornecedor());
            }
        }

        return new ResultadoDaValidacao.Valida(new Despesa(
                b.posicao(), id.valor(), data, categoria, valor.valor(), temNota.valor(),
                emViagem, quantidadeDiarias, descricao, fornecedor));
    }

    private static ResultadoDaValidacao invalida(DespesaBruta b, String campo, String esperado, Bruto encontrado) {
        String descricao = "Despesa na posição " + b.posicao() + ": campo '" + campo
                + "' inválido; esperado " + esperado + Formatos.encontrado(encontrado) + ".";
        return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.DADOS_INVALIDOS, descricao));
    }
}
