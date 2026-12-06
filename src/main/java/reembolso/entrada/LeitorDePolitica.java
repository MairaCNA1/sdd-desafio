package reembolso.entrada;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import reembolso.nucleo.Periodicidade;
import reembolso.nucleo.PoliticaDeReembolso;
import reembolso.nucleo.RegraDeCategoria;

/**
 * Leitor do arquivo de política (spec 2.0, seção 4.3, RN-012, RN-014; D-005; plan.md, DT-013;
 * T-032). Lê pelos tokens do Jackson ({@link JsonBruto}: chave repetida detectada, números pelo
 * texto, tamanho extremo classificado) e monta a {@link PoliticaDeReembolso}.
 *
 * <p>Qualquer descumprimento do formato da seção 4.3 lança {@link ErroDeEntrada} com mensagem
 * legível: nenhum limite é lido pela metade. Campos desconhecidos e {@code observacao} são
 * ignorados; {@code versao} e {@code vigencia} são só informativos (AMB-038), mas precisam ter o
 * formato certo.
 */
public final class LeitorDePolitica {

    private static final JsonBruto.Rotulo ROTULO = new JsonBruto.Rotulo(
            "Arquivo de política ilegível",
            "Arquivo de política inválido",
            "Arquivo de política não encontrado",
            "Não foi possível ler o arquivo de política");

    private static final Pattern DATA = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private LeitorDePolitica() {}

    /** Lê o arquivo (UTF-8) e devolve a política. */
    public static PoliticaDeReembolso ler(Path arquivo) {
        return montar(JsonBruto.ler(arquivo, ROTULO));
    }

    /** Lê o conteúdo de um JSON em UTF-8 e devolve a política. */
    public static PoliticaDeReembolso ler(byte[] conteudo) {
        return montar(JsonBruto.ler(conteudo, ROTULO));
    }

    private static PoliticaDeReembolso montar(Object raiz) {
        Map<?, ?> arquivo = objeto(raiz, "o arquivo");
        texto(arquivo, "versao");
        vigencia(arquivo);
        if (!"BRL".equals(texto(arquivo, "moeda_base"))) {
            throw erro("moeda_base deve ser o texto \"BRL\".");
        }
        BigDecimal limiar = numero(arquivo, "nota_fiscal_obrigatoria_acima_de");
        if (limiar.signum() <= 0 || !ate2Casas(limiar)) {
            throw erro("nota_fiscal_obrigatoria_acima_de deve ser maior que zero, com no máximo duas casas decimais.");
        }
        BigDecimal fator = fatorDeViagem(arquivo);
        Map<String, RegraDeCategoria> padrao = regras(objeto(obrigatorio(arquivo, "padrao"), "padrao"), "padrao");

        Map<String, Map<String, RegraDeCategoria>> centros = new LinkedHashMap<>();
        if (arquivo.containsKey("centros_custo")) {
            Map<?, ?> blocos = objeto(arquivo.get("centros_custo"), "centros_custo");
            for (Map.Entry<?, ?> centro : blocos.entrySet()) {
                String nome = (String) centro.getKey();
                centros.put(nome, regras(objeto(centro.getValue(), "centros_custo." + nome), "centros_custo." + nome));
            }
        }
        try {
            return PoliticaDeReembolso.de(padrao, centros, fator, limiar);
        } catch (IllegalArgumentException e) {
            throw erro(e.getMessage() + ".");
        }
    }

    private static void vigencia(Map<?, ?> arquivo) {
        String vigencia = texto(arquivo, "vigencia");
        try {
            if (DATA.matcher(vigencia).matches()) {
                LocalDate.parse(vigencia);
                return;
            }
        } catch (DateTimeParseException e) {
            // cai na mensagem abaixo
        }
        throw erro("vigencia deve ser uma data válida no formato AAAA-MM-DD (encontrado \"" + vigencia + "\").");
    }

    /** {@code 50} vale fator 1,50 (RN-006): percentual inteiro ≥ 0. */
    private static BigDecimal fatorDeViagem(Map<?, ?> arquivo) {
        Object bruto = arquivo.get("acrescimo_em_viagem_percentual");
        if (!(bruto instanceof Bruto.Numero n) || !n.escritoComoInteiro() || n.valor().signum() < 0) {
            if (bruto == null) {
                throw erro("o campo obrigatório 'acrescimo_em_viagem_percentual' está ausente.");
            }
            throw erro("acrescimo_em_viagem_percentual deve ser um número inteiro (escrito sem ponto nem"
                    + " expoente) maior ou igual a zero (AMB-039).");
        }
        return BigDecimal.ONE.add(n.valor().divide(CEM)).setScale(2, RoundingMode.UNNECESSARY);
    }

    private static Map<String, RegraDeCategoria> regras(Map<?, ?> bloco, String onde) {
        Map<String, RegraDeCategoria> regras = new LinkedHashMap<>();
        for (Map.Entry<?, ?> categoria : bloco.entrySet()) {
            String nome = (String) categoria.getKey();
            String caminho = onde + "." + nome;
            Map<?, ?> regra = objeto(categoria.getValue(), caminho);
            BigDecimal limite = numero(regra, "limite", caminho);
            if (limite.signum() < 0 || !ate2Casas(limite)) {
                throw erro(caminho + ".limite deve ser um número maior ou igual a zero, com no máximo duas casas decimais.");
            }
            String texto = texto(regra, "periodicidade", caminho);
            Periodicidade periodicidade = Periodicidade.de(texto).orElseThrow(
                    () -> erro(caminho + ".periodicidade deve ser \"dia\" ou \"diaria\" (encontrado \"" + texto + "\")."));
            // Categorias que só diferem na caixa são detectadas pelo núcleo; aqui só a repetição exata é impossível.
            regras.put(nome, new RegraDeCategoria(limite, periodicidade));
        }
        return regras;
    }

    // ---- Acesso tipado ------------------------------------------------------------------------

    private static Object obrigatorio(Map<?, ?> pai, String campo) {
        if (!pai.containsKey(campo)) {
            throw erro("o campo obrigatório '" + campo + "' está ausente.");
        }
        return pai.get(campo);
    }

    private static Map<?, ?> objeto(Object valor, String onde) {
        if (valor instanceof Map<?, ?> mapa) {
            return mapa;
        }
        throw erro(onde + " deve ser um objeto.");
    }

    private static String texto(Map<?, ?> pai, String campo) {
        return texto(pai, campo, null);
    }

    private static String texto(Map<?, ?> pai, String campo, String caminho) {
        String nome = caminho == null ? campo : caminho + "." + campo;
        if (!pai.containsKey(campo)) {
            throw erro("o campo obrigatório '" + nome + "' está ausente.");
        }
        if (pai.get(campo) instanceof Bruto.Texto t) {
            return t.valor();
        }
        throw erro(nome + " deve ser texto.");
    }

    private static BigDecimal numero(Map<?, ?> pai, String campo) {
        return numero(pai, campo, null);
    }

    private static BigDecimal numero(Map<?, ?> pai, String campo, String caminho) {
        String nome = caminho == null ? campo : caminho + "." + campo;
        if (!pai.containsKey(campo)) {
            throw erro("o campo obrigatório '" + nome + "' está ausente.");
        }
        return switch (pai.get(campo)) {
            case Bruto.Numero n -> n.valor();
            case Bruto.NumeroExtremo e -> throw erro(nome + " é um número de tamanho extremo.");
            default -> throw erro(nome + " deve ser um número.");
        };
    }

    /** No máximo duas casas decimais escritas: {@code 60.000} não vale (AMB-039). */
    private static boolean ate2Casas(BigDecimal valor) {
        return valor.scale() <= 2;
    }

    private static ErroDeEntrada erro(String mensagem) {
        return new ErroDeEntrada("Arquivo de política inválido: " + mensagem);
    }
}
