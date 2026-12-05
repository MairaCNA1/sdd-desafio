package reembolso.entrada;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.core.exc.StreamConstraintsException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Leitor de entrada (T-005, T-006 e T-011; plan.md, seção 2, DT-002, DT-003 e DT-012).
 *
 * <p>Converte o JSON em {@link EntradaBruta}: classifica cada campo em {@link Bruto} e nada mais.
 * <b>Não decide se um valor é válido</b> (isso é do núcleo, RN-012). Falha com
 * {@link ErroDeEntrada} só quando o JSON é ilegível (malformado, inclusive número mal formado,
 * vazio, texto depois do JSON, bytes que não são UTF-8), tem chave repetida, ou o arquivo não
 * pode ser lido.
 *
 * <p><b>Leitura por tokens (D-003).</b> O leitor percorre os tokens do analisador e monta a
 * própria estrutura (mapas e listas de {@link Bruto}), em vez da árvore do Jackson: a árvore
 * transformaria um número longo em erro de arquivo (limite padrão de 1.000 caracteres) e abortaria
 * a leitura de {@code 1E-2147483648}. De cada número lê-se só o texto, classificado por
 * {@link NumeroDaEntrada} antes de qualquer conversão; um número bem formado de tamanho extremo
 * vira {@link Bruto#NUMERO_EXTREMO} e não derruba o arquivo.
 *
 * <p>{@code colaborador.nome} e {@code colaborador.centro_custo} não são lidos (D-002, confirmação
 * 2); campos desconhecidos são ignorados (spec, seção 4.1).
 */
public final class LeitorDeEntrada {

    /**
     * Chave repetida em qualquer objeto, em qualquer nível, é erro (PD-4, RN-012). O limite do
     * Jackson para o tamanho de um número é elevado ao máximo: quem protege é a classificação por
     * tamanho (D-003), que custa tempo linear e roda antes de qualquer conversão.
     */
    private static final JsonFactory FABRICA =
            JsonFactory.builder()
                    .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .streamReadConstraints(
                            StreamReadConstraints.builder().maxNumberLength(Integer.MAX_VALUE).build())
                    .build();

    /** Mensagem original do Jackson para chave repetida: {@code Duplicate field 'valor'}. */
    private static final Pattern CHAVE_REPETIDA = Pattern.compile("Duplicate field '(.*)'");

    private static final char BOM = '﻿';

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

    /**
     * Devolve a raiz: {@code Map<String, Object>} (objeto), {@code List<Object>} (lista) ou um
     * {@link Bruto} (valor simples).
     */
    private static Object parsear(String texto) {
        try (JsonParser p = FABRICA.createParser(texto)) {
            if (p.nextToken() == null) {
                throw new ErroDeEntrada("Entrada ilegível: o arquivo está vazio.");
            }
            Object raiz = lerValor(p);
            if (p.nextToken() != null) { // texto depois do JSON
                throw new ErroDeEntrada(
                        "Entrada ilegível: JSON inválido" + localizacao(p.currentTokenLocation()) + ".");
            }
            return raiz;
        } catch (StreamConstraintsException e) {
            throw new ErroDeEntrada(
                    "Entrada ilegível: o arquivo excede um limite de profundidade ou de tamanho de texto"
                            + localizacao(e.getLocation()) + ".",
                    e);
        } catch (JsonProcessingException e) {
            Matcher repetida = CHAVE_REPETIDA.matcher(String.valueOf(e.getOriginalMessage()));
            if (repetida.find()) {
                throw new ErroDeEntrada(
                        "Entrada inválida: chave repetida '" + repetida.group(1) + "'"
                                + localizacao(e.getLocation()) + ".",
                        e);
            }
            throw new ErroDeEntrada("Entrada ilegível: JSON inválido" + localizacao(e.getLocation()) + ".", e);
        } catch (IOException e) {
            throw new ErroDeEntrada("Entrada ilegível: JSON inválido.", e);
        }
    }

    private static String localizacao(JsonLocation loc) {
        if (loc == null || loc.getLineNr() < 0) {
            return "";
        }
        return " (linha " + loc.getLineNr() + ", coluna " + loc.getColumnNr() + ")";
    }

    /** Lê o valor que começa no token atual e deixa o analisador no último token dele. */
    private static Object lerValor(JsonParser p) throws IOException {
        JsonToken token = p.currentToken();
        switch (token) {
            case START_OBJECT -> {
                Map<String, Object> objeto = new LinkedHashMap<>();
                while (p.nextToken() == JsonToken.FIELD_NAME) { // a repetição é recusada pelo analisador
                    String nome = p.currentName();
                    p.nextToken();
                    objeto.put(nome, lerValor(p));
                }
                return objeto;
            }
            case START_ARRAY -> {
                List<Object> lista = new ArrayList<>();
                while (p.nextToken() != JsonToken.END_ARRAY) {
                    lista.add(lerValor(p));
                }
                return lista;
            }
            case VALUE_STRING -> {
                return new Bruto.Texto(p.getText());
            }
            // Inteiro só se o texto não tem parte decimal nem expoente: 2 sim; 2.0 e 2e0 não.
            case VALUE_NUMBER_INT -> {
                return NumeroDaEntrada.classificar(p.getText(), true);
            }
            case VALUE_NUMBER_FLOAT -> {
                return NumeroDaEntrada.classificar(p.getText(), false);
            }
            case VALUE_TRUE -> {
                return new Bruto.Booleano(true);
            }
            case VALUE_FALSE -> {
                return new Bruto.Booleano(false);
            }
            case VALUE_NULL -> {
                return Bruto.NULO;
            }
            default -> throw new ErroDeEntrada(
                    "Entrada ilegível: JSON inválido" + localizacao(p.currentTokenLocation()) + ".");
        }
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
                classificar(campo(d, "quantidade_diarias")));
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
