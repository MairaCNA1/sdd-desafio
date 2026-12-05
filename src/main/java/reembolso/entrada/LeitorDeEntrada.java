package reembolso.entrada;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.exc.StreamConstraintsException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Leitor de entrada (T-005; plan.md, seção 2 e DT-002/DT-003).
 *
 * <p>Converte o JSON em {@link EntradaBruta}: classifica cada campo em {@link Bruto} e nada mais.
 * <b>Não decide se um valor é válido</b> (isso é do núcleo, RN-012). Falha com
 * {@link ErroDeEntrada} só quando o JSON é ilegível (malformado, vazio, texto depois do JSON,
 * bytes que não são UTF-8), tem chave repetida ou número grande demais, ou o arquivo não pode
 * ser lido.
 *
 * <p>Chave repetida em qualquer objeto e número fora dos limites do Jackson também são erro
 * (T-006; PD-4, DT-003, DT-011-A).
 *
 * <p>{@code colaborador.nome} e {@code colaborador.centro_custo} não são lidos (D-002, confirmação
 * 2); campos desconhecidos são ignorados (spec, seção 4.1).
 */
public final class LeitorDeEntrada {

    /**
     * Números decimais chegam como BigDecimal (sem passar por double); texto extra é erro; chave
     * repetida em qualquer objeto, em qualquer nível, é erro (PD-4, RN-012). Números fora dos
     * limites padrão do Jackson (mais de 1000 caracteres) falham na leitura.
     */
    private static final ObjectMapper MAPPER =
            JsonMapper.builder()
                    .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                    .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .build();

    /** Mensagem original do Jackson para chave repetida: {@code Duplicate field 'valor'}. */
    private static final Pattern CHAVE_REPETIDA = Pattern.compile("Duplicate field '(.*)'");

    private static final char BOM = '\uFEFF';

    private LeitorDeEntrada() {}

    /** Lê o arquivo (UTF-8) e devolve a entrada bruta. */
    public static EntradaBruta ler(Path arquivo) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(arquivo);
        } catch (NoSuchFileException e) {
            throw new ErroDeEntrada("Arquivo de entrada não encontrado: " + arquivo, e);
        } catch (IOException e) {
            throw new ErroDeEntrada("Não foi possível ler o arquivo de entrada: " + arquivo, e);
        }
        return ler(bytes);
    }

    /** Lê o conteúdo de um JSON em UTF-8 e devolve a entrada bruta. */
    public static EntradaBruta ler(byte[] conteudo) {
        return montar(parsear(decodificarUtf8(conteudo)));
    }

    // ---- Leitura e decodificação ------------------------------------------------------------

    private static String decodificarUtf8(byte[] conteudo) {
        try {
            String texto =
                    StandardCharsets.UTF_8
                            .newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(conteudo))
                            .toString();
            // Editores do Windows podem gravar a marca de ordem de bytes; ela não faz parte do JSON.
            return !texto.isEmpty() && texto.charAt(0) == BOM ? texto.substring(1) : texto;
        } catch (CharacterCodingException e) {
            throw new ErroDeEntrada("Entrada ilegível: o arquivo não está em UTF-8 válido.", e);
        }
    }

    private static JsonNode parsear(String texto) {
        JsonNode raiz;
        try {
            raiz = MAPPER.readTree(texto);
        } catch (StreamConstraintsException e) {
            throw new ErroDeEntrada(
                    "Entrada ilegível: um número excede o tamanho máximo aceito" + localizacao(e) + ".", e);
        } catch (JsonProcessingException e) {
            Matcher repetida = CHAVE_REPETIDA.matcher(String.valueOf(e.getOriginalMessage()));
            if (repetida.find()) {
                throw new ErroDeEntrada(
                        "Entrada inválida: chave repetida '" + repetida.group(1) + "'" + localizacao(e) + ".", e);
            }
            throw new ErroDeEntrada("Entrada ilegível: JSON inválido" + localizacao(e) + ".", e);
        }
        if (raiz == null || raiz.isMissingNode()) {
            throw new ErroDeEntrada("Entrada ilegível: o arquivo está vazio.");
        }
        return raiz;
    }

    private static String localizacao(JsonProcessingException e) {
        JsonLocation loc = e.getLocation();
        if (loc == null || loc.getLineNr() < 0) {
            return "";
        }
        return " (linha " + loc.getLineNr() + ", coluna " + loc.getColumnNr() + ")";
    }

    // ---- Montagem da entrada bruta ----------------------------------------------------------

    /**
     * Raiz, {@code colaborador} ou {@code periodo} que não sejam objetos viram campos ausentes;
     * quem rejeita o arquivo por isso é o núcleo (RN-012, T-007).
     */
    private static EntradaBruta montar(JsonNode raiz) {
        JsonNode colaborador = objeto(raiz, "colaborador");
        JsonNode periodo = objeto(raiz, "periodo");
        return new EntradaBruta(
                classificar(campo(colaborador, "id")),
                classificar(campo(periodo, "competencia")),
                classificar(campo(periodo, "inicio")),
                classificar(campo(periodo, "fim")),
                despesas(raiz));
    }

    /** Lista de despesas; vazio quando a chave falta, é nula ou não é uma lista. */
    private static Optional<List<DespesaBruta>> despesas(JsonNode raiz) {
        JsonNode lista = campo(raiz, "despesas");
        if (lista == null || !lista.isArray()) {
            return Optional.empty();
        }
        List<DespesaBruta> despesas = new ArrayList<>(lista.size());
        int posicao = 1;
        for (JsonNode item : lista) {
            despesas.add(item.isObject() ? despesa(posicao, item) : DespesaBruta.semCampos(posicao));
            posicao++;
        }
        return Optional.of(despesas);
    }

    private static DespesaBruta despesa(int posicao, JsonNode d) {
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
                classificar(campo(d, "quantidade_diarias")));
    }

    /** O filho {@code nome} de {@code pai}, se {@code pai} for objeto e o filho for objeto. */
    private static JsonNode objeto(JsonNode pai, String nome) {
        JsonNode filho = campo(pai, nome);
        return filho != null && filho.isObject() ? filho : null;
    }

    /** O filho {@code nome} de {@code pai}, ou {@code null} se {@code pai} não for objeto ou a chave faltar. */
    private static JsonNode campo(JsonNode pai, String nome) {
        return pai != null && pai.isObject() ? pai.get(nome) : null;
    }

    /** Só classifica o tipo; não valida (RN-012 é do núcleo). */
    static Bruto classificar(JsonNode no) {
        if (no == null || no.isMissingNode()) {
            return Bruto.AUSENTE;
        }
        if (no.isNull()) {
            return Bruto.NULO;
        }
        if (no.isTextual()) {
            return new Bruto.Texto(no.textValue());
        }
        if (no.isBoolean()) {
            return new Bruto.Booleano(no.booleanValue());
        }
        if (no.isNumber()) {
            // Inteiro só se o texto não tem parte decimal nem expoente: 2 sim; 2.0 e 2e0 não.
            if (no.isIntegralNumber()) {
                return new Bruto.Numero(new java.math.BigDecimal(no.bigIntegerValue()), true);
            }
            return new Bruto.Numero(no.decimalValue(), false);
        }
        return Bruto.OUTRO;
    }
}
