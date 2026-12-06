package reembolso.entrada;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import reembolso.nucleo.TabelaDeCambio;

/**
 * Leitor do arquivo de câmbio (spec 2.0, seção 4.3, RN-015; D-006; plan.md, DT-014; T-035). Mesmas
 * garantias de leitura do {@link LeitorDePolitica} ({@link JsonBruto}). Formato: {@code moeda_base}
 * igual a {@code BRL}; {@code taxas}: data válida → moeda (três letras maiúsculas, diferente de
 * {@code BRL}) → taxa numérica maior que zero. {@code fonte}, {@code observacao} e campos
 * desconhecidos são ignorados. Qualquer outra coisa é {@link ErroDeEntrada}.
 */
public final class LeitorDeCambio {

    private static final JsonBruto.Rotulo ROTULO = new JsonBruto.Rotulo(
            "Arquivo de câmbio ilegível",
            "Arquivo de câmbio inválido",
            "Arquivo de câmbio não encontrado",
            "Não foi possível ler o arquivo de câmbio");

    private static final Pattern DATA = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern MOEDA = Pattern.compile("[A-Z]{3}");

    private LeitorDeCambio() {}

    /** Lê o arquivo (UTF-8) e devolve a tabela. */
    public static TabelaDeCambio ler(Path arquivo) {
        return montar(JsonBruto.ler(arquivo, ROTULO));
    }

    /** Lê o conteúdo de um JSON em UTF-8 e devolve a tabela. */
    public static TabelaDeCambio ler(byte[] conteudo) {
        return montar(JsonBruto.ler(conteudo, ROTULO));
    }

    private static TabelaDeCambio montar(Object raiz) {
        if (!(raiz instanceof Map<?, ?> arquivo)) {
            throw erro("o arquivo deve ser um objeto.");
        }
        if (!(arquivo.get("moeda_base") instanceof Bruto.Texto base) || !"BRL".equals(base.valor())) {
            throw erro("moeda_base é obrigatória e deve ser o texto \"BRL\".");
        }
        if (!(arquivo.get("taxas") instanceof Map<?, ?> datas)) {
            throw erro("taxas é obrigatório e deve ser um objeto (data → moeda → taxa).");
        }
        Map<LocalDate, Map<String, BigDecimal>> taxas = new LinkedHashMap<>();
        for (Map.Entry<?, ?> dia : datas.entrySet()) {
            String textoDaData = (String) dia.getKey();
            LocalDate data = data(textoDaData);
            if (!(dia.getValue() instanceof Map<?, ?> moedas)) {
                throw erro("taxas." + textoDaData + " deve ser um objeto (moeda → taxa).");
            }
            Map<String, BigDecimal> doDia = new LinkedHashMap<>();
            for (Map.Entry<?, ?> moeda : moedas.entrySet()) {
                String codigo = (String) moeda.getKey();
                if (!MOEDA.matcher(codigo).matches() || "BRL".equals(codigo)) {
                    throw erro("moeda '" + codigo + "' em " + textoDaData
                            + " deve ter três letras maiúsculas e ser diferente de BRL.");
                }
                doDia.put(codigo, taxa(moeda.getValue(), codigo, textoDaData));
            }
            taxas.put(data, doDia);
        }
        return TabelaDeCambio.de(taxas);
    }

    private static LocalDate data(String texto) {
        try {
            if (DATA.matcher(texto).matches()) {
                return LocalDate.parse(texto);
            }
        } catch (DateTimeParseException e) {
            // cai na mensagem abaixo
        }
        throw erro("data '" + texto + "' em taxas deve ser uma data válida no formato AAAA-MM-DD.");
    }

    private static BigDecimal taxa(Object valor, String moeda, String data) {
        return switch (valor) {
            case Bruto.Numero n when n.valor().signum() > 0 -> n.valor();
            case Bruto.Numero n -> throw erro("taxa de " + moeda + " em " + data + " deve ser maior que zero.");
            case Bruto.NumeroExtremo e -> throw erro("taxa de " + moeda + " em " + data + " é um número de tamanho extremo.");
            default -> throw erro("taxa de " + moeda + " em " + data + " deve ser um número.");
        };
    }

    private static ErroDeEntrada erro(String mensagem) {
        return new ErroDeEntrada("Arquivo de câmbio inválido: " + mensagem);
    }
}
