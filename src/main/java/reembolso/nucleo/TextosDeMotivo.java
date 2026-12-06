package reembolso.nucleo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import reembolso.entrada.Bruto;

/**
 * Os textos de descrição dos motivos e do aviso, em um só lugar (plan.md, DT-010; T-022). Nenhum
 * passo das passagens monta texto por conta própria: cada um chama o método do seu motivo, e a
 * redação pode ser melhorada aqui sem tocar nas regras.
 *
 * <p>A spec define os códigos e dá exemplos de descrição, mas as descrições não são o contrato: só
 * se exige que algumas citem um {@code id} ou uma posição (por isso os testes afirmam sobre o código
 * e, quando a spec exige, sobre a presença do {@code id} ou da posição citados). Sem estado.
 */
final class TextosDeMotivo {

    private TextosDeMotivo() {}

    /** Descrições do que se esperava em cada tipo de campo (usadas por {@link #campoInvalido}). */
    static final String ESPERADO_TEXTO = "texto";
    static final String ESPERADO_DATA = "data no formato AAAA-MM-DD";
    static final String ESPERADO_DATA_VALIDA = "data válida no formato AAAA-MM-DD";
    static final String ESPERADO_NUMERO = "número";
    static final String ESPERADO_BOOLEANO = "verdadeiro ou falso";
    static final String ESPERADO_MOEDA = "texto de exatamente três letras (por exemplo BRL, USD, EUR)";
    static final String ESPERADO_DIARIAS =
            "inteiro positivo escrito como número inteiro (sem parte decimal nem expoente)";

    private static String despesa(int posicao) {
        return "Despesa na posição " + posicao + ": ";
    }

    /** DADOS_INVALIDOS: campo ausente, nulo ou de tipo errado (passo 1a). */
    static String campoInvalido(int posicao, String campo, String esperado, Bruto encontrado) {
        return despesa(posicao) + "campo '" + campo + "' inválido; esperado " + esperado
                + Formatos.encontrado(encontrado) + ".";
    }

    /** DADOS_INVALIDOS: {@code id} repetido (passo 1b); cita a posição da primeira ocorrência. */
    static String idRepetido(int posicao, String id, int primeiraPosicao) {
        return despesa(posicao) + "id '" + id + "' repetido; já usado pela despesa na posição "
                + primeiraPosicao + ".";
    }

    /** DADOS_INVALIDOS: valor que arredonda para zero (passo 1c). */
    static String valorZero(int posicao, BigDecimal valorLido) {
        return despesa(posicao) + "campo 'valor' inválido; o valor é zero depois de arredondado a duas casas"
                + " (encontrado número " + Formatos.numero(valorLido) + ").";
    }

    /** COTACAO_INDISPONIVEL: sem cotação da moeda na data nem antes dela (passo 1, RN-015). */
    static String cotacaoIndisponivel(int posicao, String moeda, LocalDate data) {
        return despesa(posicao) + "não há cotação de " + moeda + " no arquivo de câmbio em " + data
                + " nem em data anterior; a despesa não pode ser convertida para reais.";
    }

    /** DADOS_INVALIDOS: o valor convertido para reais é zero (passo 1, RN-015). */
    static String conversaoZero(int posicao, BigDecimal valorNaMoeda, String moeda, BigDecimal taxa) {
        return despesa(posicao) + "campo 'valor' inválido; " + valorNaMoeda.toPlainString() + " " + moeda
                + " na taxa " + taxa.toPlainString() + " vale zero reais depois de arredondado a duas casas.";
    }

    /** VALOR_NEGATIVO: estorno (passo 1d). */
    static String estorno(int posicao, BigDecimal valorDoEstorno) {
        return despesa(posicao) + "estorno de " + Formatos.numero(valorDoEstorno)
                + " ignorado; não é reembolsável e não abate saldo nem outras despesas.";
    }

    /** FORA_DA_COMPETENCIA (passo 2a). */
    static String foraDoPeriodo(int posicao, LocalDate data, Periodo periodo) {
        return despesa(posicao) + "data " + data + " fora do período de " + periodo.inicio() + " a "
                + periodo.fim() + ".";
    }

    /** CATEGORIA_NAO_REEMBOLSAVEL (passo 2b). */
    static String categoriaNaoReembolsavel(int posicao, String categoria, Politica politica) {
        String aceitas = politica.regras().entrySet().stream()
                .filter(e -> e.getValue().reembolsavel())
                .map(java.util.Map.Entry::getKey)
                .collect(Collectors.joining(", "));
        return despesa(posicao) + "categoria '" + categoria
                + "' não é reembolsável na política aplicada; as categorias aceitas são " + aceitas + ".";
    }

    /** NOTA_FISCAL_AUSENTE (passo 3). */
    static String notaFiscalAusente(int posicao, BigDecimal valorArredondado, BigDecimal limiar) {
        return despesa(posicao) + "valor " + valorArredondado.toPlainString() + " acima de "
                + limiar.toPlainString() + " exige nota fiscal.";
    }

    /** DUPLICATA (passo 4); cita o {@code id} e a posição da despesa preservada. */
    static String duplicata(int posicao, String idPreservada, int posicaoPreservada) {
        return despesa(posicao) + "duplicata da despesa '" + idPreservada + "' na posição " + posicaoPreservada
                + " (mesma data, categoria, fornecedor, descrição e valor).";
    }

    /** VIAGEM_INCONSISTENTE (passo 5); cita o {@code id} de todas as despesas do grupo. */
    static String viagemInconsistente(String categoria, LocalDate data, List<Despesa> grupo) {
        String ids = grupo.stream()
                .map(d -> "'" + d.id() + "' (em_viagem " + (d.emViagem() ? "verdadeiro" : "falso") + ")")
                .collect(Collectors.joining(", "));
        return "Despesas de " + categoria + " em " + data + " com condição de viagem divergente: " + ids
                + "; corrija a entrada.";
    }

    /** LIMITE_EXCEDIDO na hospedagem: passou do limite da própria despesa (passo 6). */
    static String limiteExcedido(Despesa despesa, BigDecimal limite) {
        BigDecimal valor = despesa.valor();
        return despesa(despesa.posicao()) + "valor " + valor.toPlainString() + " passa do limite de "
                + limite.toPlainString() + "; aprovado " + limite.toPlainString() + " e recusado "
                + valor.subtract(limite).toPlainString() + ".";
    }

    /** LIMITE_EXCEDIDO em alimentação e transporte: passou do saldo restante do dia (passo 6). */
    static String saldoExcedido(Despesa despesa, BigDecimal tetoDoDia, BigDecimal saldoRestante, BigDecimal aprovado) {
        return despesa(despesa.posicao()) + "valor " + despesa.valor().toPlainString()
                + " passa do saldo restante de " + saldoRestante.toPlainString() + " do dia " + despesa.data()
                + " (teto " + tetoDoDia.toPlainString() + "); aprovado " + aprovado.toPlainString()
                + " e recusado " + despesa.valor().subtract(aprovado).toPlainString() + ".";
    }

    /** SALDO_DIARIO_ESGOTADO (passo 6). */
    static String saldoEsgotado(Despesa despesa, BigDecimal tetoDoDia) {
        return despesa(despesa.posicao()) + "o saldo diário de " + despesa.categoria() + " em " + despesa.data()
                + " (" + tetoDoDia.toPlainString() + ") já foi totalmente consumido por despesas anteriores.";
    }

    /** Aviso CENTRO_CUSTO_SEM_POLITICA (RN-014): a política padrão foi usada. */
    static String centroSemPolitica(Bruto centroCusto) {
        String situacao = centroCusto instanceof Bruto.Texto t && !t.valor().isEmpty()
                ? "o centro de custo '" + t.valor() + "' não está cadastrado no arquivo de política"
                : "o centro de custo não foi informado (ou não é um texto não vazio)";
        return "Política padrão aplicada: " + situacao + ".";
    }

    /** Aviso COMPETENCIA_INCONSISTENTE (RN-007). */
    static String competenciaInconsistente(Periodo periodo) {
        return "O período de " + periodo.inicio() + " a " + periodo.fim()
                + " não está contido no mês de competência " + periodo.competencia()
                + "; o cálculo usa o período informado (inicio e fim).";
    }
}
