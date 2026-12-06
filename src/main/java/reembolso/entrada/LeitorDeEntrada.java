package reembolso.entrada;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Leitor de entrada (T-005, T-006 e T-011; plan.md, seção 2, DT-002, DT-003 e DT-012).
 *
 * <p>Converte o JSON em {@link EntradaBruta}: classifica cada campo em {@link Bruto} e nada mais.
 * <b>Não decide se um valor é válido</b> (isso é do núcleo, RN-012). Falha com
 * {@link ErroDeEntrada} só quando o JSON é ilegível (malformado, inclusive número mal formado,
 * vazio, texto depois do JSON, bytes que não são UTF-8), tem chave repetida, ou o arquivo não
 * pode ser lido. A leitura por tokens (D-003) está em {@link JsonBruto}, compartilhada com os
 * leitores de política e de câmbio (T-032).
 *
 * <p>{@code colaborador.nome} não é lido (informativo). {@code colaborador.centro_custo} é lido como
 * valor bruto (spec 2.0, RN-014, T-033). Campos desconhecidos são ignorados (spec, seção 4.1).
 */
public final class LeitorDeEntrada {

    private static final JsonBruto.Rotulo ROTULO = new JsonBruto.Rotulo(
            "Entrada ilegível",
            "Entrada inválida",
            "Arquivo de entrada não encontrado",
            "Não foi possível ler o arquivo de entrada");

    private LeitorDeEntrada() {}

    /** Lê o arquivo (UTF-8) e devolve a entrada bruta. */
    public static EntradaBruta ler(Path arquivo) {
        return montar(JsonBruto.ler(arquivo, ROTULO));
    }

    /** Lê o conteúdo de um JSON em UTF-8 e devolve a entrada bruta. */
    public static EntradaBruta ler(byte[] conteudo) {
        return montar(JsonBruto.ler(conteudo, ROTULO));
    }

    // ---- Montagem da entrada bruta ----------------------------------------------------------

    /**
     * Raiz, {@code colaborador} ou {@code periodo} que não sejam objetos viram campos ausentes;
     * quem rejeita o arquivo por isso é o núcleo (RN-012, T-007).
     */
    private static EntradaBruta montar(Object raiz) {
        Object colaborador = objeto(raiz, "colaborador");
        Object periodo = objeto(raiz, "periodo");
        return new EntradaBruta(
                classificar(campo(colaborador, "id")),
                classificar(campo(colaborador, "centro_custo")),
                classificar(campo(periodo, "competencia")),
                classificar(campo(periodo, "inicio")),
                classificar(campo(periodo, "fim")),
                despesas(raiz));
    }

    /** Lista de despesas; vazio quando a chave falta, é nula ou não é uma lista. */
    private static Optional<List<DespesaBruta>> despesas(Object raiz) {
        if (!(campo(raiz, "despesas") instanceof List<?> itens)) {
            return Optional.empty();
        }
        List<DespesaBruta> despesas = new ArrayList<>(itens.size());
        int posicao = 1;
        for (Object item : itens) {
            despesas.add(item instanceof Map<?, ?> d ? despesa(posicao, d) : DespesaBruta.semCampos(posicao));
            posicao++;
        }
        return Optional.of(despesas);
    }

    private static DespesaBruta despesa(int posicao, Map<?, ?> d) {
        return new DespesaBruta(
                posicao,
                classificar(campo(d, "id")),
                classificar(campo(d, "data")),
                classificar(campo(d, "categoria")),
                classificar(campo(d, "descricao")),
                classificar(campo(d, "fornecedor")),
                classificar(campo(d, "valor")),
                classificar(campo(d, "tem_nota_fiscal")),
                classificar(campo(d, "em_viagem")),
                classificar(campo(d, "quantidade_diarias")),
                classificar(campo(d, "moeda")));
    }

    /** O filho {@code nome} de {@code pai}, se {@code pai} for objeto e o filho for objeto. */
    private static Object objeto(Object pai, String nome) {
        Object filho = campo(pai, nome);
        return filho instanceof Map<?, ?> ? filho : null;
    }

    /** O filho {@code nome} de {@code pai}, ou {@code null} se {@code pai} não for objeto ou a chave faltar. */
    private static Object campo(Object pai, String nome) {
        return pai instanceof Map<?, ?> mapa ? mapa.get(nome) : null;
    }

    /** Só classifica o tipo; não valida (RN-012 é do núcleo). Objeto e lista viram {@link Bruto#OUTRO}. */
    private static Bruto classificar(Object no) {
        if (no == null) {
            return Bruto.AUSENTE;
        }
        return no instanceof Bruto bruto ? bruto : Bruto.OUTRO;
    }
}
