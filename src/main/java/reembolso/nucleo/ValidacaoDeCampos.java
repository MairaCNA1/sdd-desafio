package reembolso.nucleo;

import java.math.BigInteger;
import java.time.LocalDate;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;

/**
 * Passo 1a: campos e tipos válidos de uma despesa (spec 2.0, seção 8, passo 1; RN-012, RN-003;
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

    private ValidacaoDeCampos() {}

    static ResultadoDaValidacao validar(DespesaBruta b) {
        if (!(b.id() instanceof Bruto.Texto id)) {
            return invalida(b, "id", TextosDeMotivo.ESPERADO_TEXTO, b.id());
        }
        if (!(b.data() instanceof Bruto.Texto dataTexto)) {
            return invalida(b, "data", TextosDeMotivo.ESPERADO_DATA, b.data());
        }
        LocalDate data = Formatos.data(dataTexto.valor()).orElse(null);
        if (data == null) {
            return invalida(b, "data", TextosDeMotivo.ESPERADO_DATA_VALIDA, b.data());
        }
        if (!(b.categoria() instanceof Bruto.Texto categoriaTexto)) {
            return invalida(b, "categoria", TextosDeMotivo.ESPERADO_TEXTO, b.categoria());
        }
        if (!(b.valor() instanceof Bruto.Numero valor)) {
            return invalida(b, "valor", TextosDeMotivo.ESPERADO_NUMERO, b.valor());
        }
        if (!(b.temNotaFiscal() instanceof Bruto.Booleano temNota)) {
            return invalida(b, "tem_nota_fiscal", TextosDeMotivo.ESPERADO_BOOLEANO, b.temNotaFiscal());
        }

        boolean emViagem;
        switch (b.emViagem()) {
            case Bruto.Ausente a -> emViagem = false;
            case Bruto.Booleano bool -> emViagem = bool.valor();
            default -> {
                return invalida(b, "em_viagem", TextosDeMotivo.ESPERADO_BOOLEANO, b.emViagem());
            }
        }

        String categoria = Categoria.normalizar(categoriaTexto.valor());
        BigInteger quantidadeDiarias = BigInteger.ONE;
        // Só a hospedagem lê quantidade_diarias (RN-003).
        if (Categoria.HOSPEDAGEM.nome().equals(categoria)) {
            switch (b.quantidadeDiarias()) {
                case Bruto.Ausente a -> { /* ausente vale 1 diária */ }
                case Bruto.Numero n when n.escritoComoInteiro() && n.valor().signum() > 0 ->
                        quantidadeDiarias = n.valor().toBigIntegerExact();
                default -> {
                    return invalida(b, "quantidade_diarias",
                            TextosDeMotivo.ESPERADO_DIARIAS,
                            b.quantidadeDiarias());
                }
            }
        }

        String descricao;
        switch (b.descricao()) {
            case Bruto.Ausente a -> descricao = "";
            case Bruto.Texto t -> descricao = t.valor();
            default -> {
                return invalida(b, "descricao", TextosDeMotivo.ESPERADO_TEXTO, b.descricao());
            }
        }
        String fornecedor;
        switch (b.fornecedor()) {
            case Bruto.Ausente a -> fornecedor = "";
            case Bruto.Texto t -> fornecedor = t.valor();
            default -> {
                return invalida(b, "fornecedor", TextosDeMotivo.ESPERADO_TEXTO, b.fornecedor());
            }
        }

        String moeda = moeda(b.moeda()).orElse(null);
        if (moeda == null) {
            return invalida(b, "moeda", TextosDeMotivo.ESPERADO_MOEDA, b.moeda());
        }

        return new ResultadoDaValidacao.Valida(new Despesa(
                b.posicao(), id.valor(), data, categoria, valor.valor(), temNota.valor(),
                emViagem, quantidadeDiarias, descricao, fornecedor, moeda, null));
    }

    /**
     * A moeda em maiúsculas: ausente vale BRL; presente, só texto de exatamente três letras ASCII
     * (RN-012, RN-015, AMB-029). Vazio se inválida (inclusive {@code null}, número e texto com outro tamanho).
     */
    static java.util.Optional<String> moeda(Bruto bruto) {
        return switch (bruto) {
            case Bruto.Ausente a -> java.util.Optional.of(Despesa.BRL);
            case Bruto.Texto t when t.valor().matches("[A-Za-z]{3}") ->
                    java.util.Optional.of(t.valor().toUpperCase(java.util.Locale.ROOT));
            default -> java.util.Optional.empty();
        };
    }

    private static ResultadoDaValidacao invalida(DespesaBruta b, String campo, String esperado, Bruto encontrado) {
        String descricao = TextosDeMotivo.campoInvalido(b.posicao(), campo, esperado, encontrado);
        return new ResultadoDaValidacao.Invalida(new Motivo(Codigo.DADOS_INVALIDOS, descricao));
    }
}
