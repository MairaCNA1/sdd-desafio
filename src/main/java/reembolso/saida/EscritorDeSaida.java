package reembolso.saida;

import com.fasterxml.jackson.core.JsonEncoding;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.Objects;
import reembolso.nucleo.Aviso;
import reembolso.nucleo.Cambio;
import reembolso.nucleo.Dinheiro;
import reembolso.nucleo.Motivo;
import reembolso.nucleo.ResultadoDespesa;
import reembolso.nucleo.ResultadoGeral;
import reembolso.nucleo.Totais;

/**
 * Serializa o {@link ResultadoGeral} no formato da seção 4.2 da spec (T-024; plan.md, DT-003 e
 * DT-006). Usa o {@link JsonGenerator} do Jackson, campo por campo, na ordem da spec, com
 * {@code WRITE_BIGDECIMAL_AS_PLAIN}: o texto sai como o {@link BigDecimal} está, então {@code 60.00}
 * não vira {@code 60}. Nenhum mapa de ordem indefinida é percorrido: a mesma entrada dá os mesmos
 * bytes (RN-013).
 *
 * <p>Os bytes (UTF-8, quebra de linha {@code \n}, indentação de dois espaços e uma quebra final) são
 * gerados inteiros em memória; quem grava o arquivo, só depois e só em sucesso, é a CLI (T-026).
 * Valores monetários saem com duas casas (RN-011); campos que a spec manda nulos saem {@code null}.
 */
public final class EscritorDeSaida {

    private static final JsonFactory FABRICA = new JsonFactory();
    private static final DefaultIndenter INDENTACAO = new DefaultIndenter("  ", "\n");

    private EscritorDeSaida() {}

    public static byte[] serializar(ResultadoGeral resultado) {
        Objects.requireNonNull(resultado, "resultado");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (JsonGenerator g = FABRICA.createGenerator(bytes, JsonEncoding.UTF8)) {
            g.enable(JsonGenerator.Feature.WRITE_BIGDECIMAL_AS_PLAIN);
            g.setPrettyPrinter(new DefaultPrettyPrinter()
                    .withObjectIndenter(INDENTACAO).withArrayIndenter(INDENTACAO));
            escrever(g, resultado);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        bytes.write('\n');
        return bytes.toByteArray();
    }

    private static void escrever(JsonGenerator g, ResultadoGeral r) throws IOException {
        g.writeStartObject();
        g.writeObjectFieldStart("colaborador");
        g.writeStringField("id", r.colaboradorId());
        g.writeEndObject();
        g.writeObjectFieldStart("periodo");
        g.writeStringField("competencia", r.periodo().competencia().toString());
        g.writeStringField("inicio", r.periodo().inicio().toString());
        g.writeStringField("fim", r.periodo().fim().toString());
        g.writeEndObject();
        g.writeArrayFieldStart("avisos");
        for (Aviso aviso : r.avisos()) {
            g.writeStartObject();
            g.writeStringField("codigo", aviso.codigo().name());
            g.writeStringField("descricao", aviso.descricao());
            g.writeEndObject();
        }
        g.writeEndArray();
        g.writeArrayFieldStart("resultados");
        for (ResultadoDespesa despesa : r.resultados()) {
            escrever(g, despesa);
        }
        g.writeEndArray();
        escrever(g, r.totais());
        g.writeEndObject();
    }

    private static void escrever(JsonGenerator g, ResultadoDespesa d) throws IOException {
        g.writeStartObject();
        texto(g, "id", d.id());
        texto(g, "data", d.data() == null ? null : d.data().toString());
        texto(g, "categoria", d.categoria());
        dinheiro(g, "valor_original", d.valorOriginal());
        escrever(g, d.cambio());
        dinheiro(g, "valor_aprovado", d.valorAprovado());
        dinheiro(g, "valor_recusado", d.valorRecusado());
        g.writeStringField("status", d.status().texto());
        if (d.emViagem() == null) {
            g.writeNullField("em_viagem");
        } else {
            g.writeBooleanField("em_viagem", d.emViagem());
        }
        dinheiro(g, "limite_aplicado", d.limiteAplicado());
        g.writeArrayFieldStart("motivos");
        for (Motivo motivo : d.motivos()) {
            g.writeStartObject();
            g.writeStringField("codigo", motivo.codigo().name());
            g.writeStringField("descricao", motivo.descricao());
            g.writeEndObject();
        }
        g.writeEndArray();
        g.writeEndObject();
    }

    /**
     * Os quatro campos de câmbio, logo depois de {@code valor_original}, só em despesa de moeda
     * estrangeira (RN-015, AMB-035). Em BRL ({@code cambio} nulo) nada é escrito, e a saída fica
     * idêntica à da versão 1.4. A taxa sai como está no arquivo de câmbio, sem arredondar.
     */
    private static void escrever(JsonGenerator g, Cambio cambio) throws IOException {
        if (cambio == null) {
            return;
        }
        g.writeStringField("moeda", cambio.moeda());
        dinheiro(g, "valor_na_moeda", cambio.valorNaMoeda());
        if (cambio.taxa() == null) {
            g.writeNullField("taxa_cambio");
            g.writeNullField("data_cotacao");
        } else {
            g.writeFieldName("taxa_cambio");
            g.writeNumber(cambio.taxa());
            g.writeStringField("data_cotacao", cambio.dataCotacao().toString());
        }
    }

    private static void escrever(JsonGenerator g, Totais t) throws IOException {
        g.writeObjectFieldStart("totais");
        g.writeNumberField("quantidade_despesas", t.quantidadeDespesas());
        g.writeNumberField("aprovadas_integralmente", t.aprovadasIntegralmente());
        g.writeNumberField("aprovadas_parcialmente", t.aprovadasParcialmente());
        g.writeNumberField("recusadas", t.recusadas());
        dinheiro(g, "total_aprovado", t.totalAprovado());
        dinheiro(g, "total_recusado", t.totalRecusado());
        dinheiro(g, "total_estornos_ignorados", t.totalEstornosIgnorados());
        g.writeEndObject();
    }

    private static void texto(JsonGenerator g, String campo, String valor) throws IOException {
        if (valor == null) {
            g.writeNullField(campo);
        } else {
            g.writeStringField(campo, valor);
        }
    }

    /** Valor monetário com duas casas, ou {@code null} quando a spec manda nulo. */
    private static void dinheiro(JsonGenerator g, String campo, BigDecimal valor) throws IOException {
        if (valor == null) {
            g.writeNullField(campo);
        } else {
            g.writeFieldName(campo);
            g.writeNumber(Dinheiro.arredondar(valor));
        }
    }
}
