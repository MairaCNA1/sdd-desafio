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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Leitura de um arquivo JSON por tokens, comum aos leitores de entrada, de política e de câmbio
 * (D-003, D-005, D-006; plan.md, DT-003, DT-012, DT-013; T-032). Só classifica; quem valida é o
 * chamador.
 *
 * <p>Devolve a raiz como {@code Map<String, Object>} (objeto, em ordem de leitura),
 * {@code List<Object>} (lista) ou {@link Bruto} (valor simples). Falha com {@link ErroDeEntrada}
 * quando o arquivo não existe ou não pode ser lido, não é UTF-8 válido, está vazio, é JSON
 * malformado (inclusive número mal formado e texto depois do JSON), tem chave repetida em qualquer
 * objeto ou excede um limite de profundidade. Número bem formado de tamanho extremo não é falha:
 * vira {@link Bruto#NUMERO_EXTREMO}.
 */
final class JsonBruto {

    /** As palavras que cada leitor usa nas mensagens de erro (ex.: "Entrada", "Arquivo de política"). */
    record Rotulo(String ilegivel, String invalido, String naoEncontrado, String naoLegivel) {}

    private static final JsonFactory FABRICA =
            JsonFactory.builder()
                    .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                    .streamReadConstraints(
                            StreamReadConstraints.builder().maxNumberLength(Integer.MAX_VALUE).build())
                    .build();

    private static final Pattern CHAVE_REPETIDA = Pattern.compile("Duplicate field '(.*)'");

    private static final char BOM = '﻿';

    private JsonBruto() {}

    static Object ler(Path arquivo, Rotulo rotulo) {
        byte[] bytes;
        try {
            bytes = Files.readAllBytes(arquivo);
        } catch (NoSuchFileException e) {
            throw new ErroDeEntrada(rotulo.naoEncontrado() + ": " + arquivo, e);
        } catch (IOException e) {
            throw new ErroDeEntrada(rotulo.naoLegivel() + ": " + arquivo, e);
        }
        return ler(bytes, rotulo);
    }

    static Object ler(byte[] conteudo, Rotulo rotulo) {
        return parsear(decodificarUtf8(conteudo, rotulo), rotulo);
    }

    private static String decodificarUtf8(byte[] conteudo, Rotulo rotulo) {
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
            throw new ErroDeEntrada(rotulo.ilegivel() + ": o arquivo não está em UTF-8 válido.", e);
        }
    }

    private static Object parsear(String texto, Rotulo rotulo) {
        try (JsonParser p = FABRICA.createParser(texto)) {
            if (p.nextToken() == null) {
                throw new ErroDeEntrada(rotulo.ilegivel() + ": o arquivo está vazio.");
            }
            Object raiz = lerValor(p, rotulo);
            if (p.nextToken() != null) { // texto depois do JSON
                throw new ErroDeEntrada(
                        rotulo.ilegivel() + ": JSON inválido" + localizacao(p.currentTokenLocation()) + ".");
            }
            return raiz;
        } catch (StreamConstraintsException e) {
            throw new ErroDeEntrada(
                    rotulo.ilegivel() + ": o arquivo excede um limite de profundidade ou de tamanho de texto"
                            + localizacao(e.getLocation()) + ".",
                    e);
        } catch (JsonProcessingException e) {
            Matcher repetida = CHAVE_REPETIDA.matcher(String.valueOf(e.getOriginalMessage()));
            if (repetida.find()) {
                throw new ErroDeEntrada(
                        rotulo.invalido() + ": chave repetida '" + repetida.group(1) + "'"
                                + localizacao(e.getLocation()) + ".",
                        e);
            }
            throw new ErroDeEntrada(rotulo.ilegivel() + ": JSON inválido" + localizacao(e.getLocation()) + ".", e);
        } catch (IOException e) {
            throw new ErroDeEntrada(rotulo.ilegivel() + ": JSON inválido.", e);
        }
    }

    private static String localizacao(JsonLocation loc) {
        if (loc == null || loc.getLineNr() < 0) {
            return "";
        }
        return " (linha " + loc.getLineNr() + ", coluna " + loc.getColumnNr() + ")";
    }

    /** Lê o valor que começa no token atual e deixa o analisador no último token dele. */
    private static Object lerValor(JsonParser p, Rotulo rotulo) throws IOException {
        JsonToken token = p.currentToken();
        switch (token) {
            case START_OBJECT -> {
                Map<String, Object> objeto = new LinkedHashMap<>();
                while (p.nextToken() == JsonToken.FIELD_NAME) { // a repetição é recusada pelo analisador
                    String nome = p.currentName();
                    p.nextToken();
                    objeto.put(nome, lerValor(p, rotulo));
                }
                return objeto;
            }
            case START_ARRAY -> {
                List<Object> lista = new ArrayList<>();
                while (p.nextToken() != JsonToken.END_ARRAY) {
                    lista.add(lerValor(p, rotulo));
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
                    rotulo.ilegivel() + ": JSON inválido" + localizacao(p.currentTokenLocation()) + ".");
        }
    }
}
