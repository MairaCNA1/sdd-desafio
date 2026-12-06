package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import reembolso.entrada.LeitorDeEntrada;
import reembolso.entrada.LeitorDePolitica;

/**
 * T-034: aceite do requisito A com o {@code exemplos/envelope/politica-v4.json} lido de verdade
 * (RN-009, RN-014, RN-016, AMB-023 a AMB-028). Valores esperados escritos à mão a partir da spec.
 */
@Tag("RN-014")
@Tag("RN-016")
@Tag("RN-009")
class Rn014ArquivoRealDoEnvelopeTest {

    private static final Path ARQUIVO = Path.of("exemplos", "envelope", "politica-v4.json");

    private static String despesa(String id, String categoria, String valor, boolean nota) {
        return "{\"id\":\"" + id + "\",\"data\":\"2026-07-10\",\"categoria\":\"" + categoria
                + "\",\"valor\":" + valor + ",\"tem_nota_fiscal\":" + nota + ",\"fornecedor\":\"F-" + id + "\"}";
    }

    private static ResultadoGeral processar(PoliticaDeReembolso politica, String centro, String... despesas) {
        String json = "{\"colaborador\":{\"id\":\"c-1\",\"centro_custo\":\"" + centro + "\"},"
                + "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"},"
                + "\"despesas\":[" + String.join(",", despesas) + "]}";
        return Processador.de(politica).processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static ResultadoGeral processar(String centro, String... despesas) {
        return processar(LeitorDePolitica.ler(ARQUIVO), centro, despesas);
    }

    @Test
    @Tag("AMB-026")
    @DisplayName("AMB-026: hospedagem no CC-ENG-PLATAFORMA (100,00 com nota e 690,00 sem nota) é CATEGORIA_NAO_REEMBOLSAVEL, sem limite_aplicado")
    void hospedagem_nao_reembolsavel_no_eng() {
        ResultadoGeral r = processar("CC-ENG-PLATAFORMA",
                despesa("h-1", "hospedagem", "100.00", true), despesa("h-2", "hospedagem", "690.00", false));
        for (ResultadoDespesa d : r.resultados()) {
            assertEquals(Status.RECUSADA, d.status());
            assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, d.motivos().get(0).codigo());
            assertNull(d.limiteAplicado());
            assertEquals(new BigDecimal("0.00"), d.valorAprovado());
        }
        assertEquals(new BigDecimal("100.00"), r.resultados().get(0).valorRecusado());
        assertEquals(new BigDecimal("690.00"), r.resultados().get(1).valorRecusado());
    }

    @Test
    @Tag("AMB-027")
    @DisplayName("RN-016: representacao no CC-COMERCIAL: 340,00 → 300,00 e 40,00; sem nota de 190,00 → NOTA_FISCAL_AUSENTE")
    void representacao_no_comercial() {
        ResultadoGeral r = processar("CC-COMERCIAL", despesa("r-1", "representacao", "340.00", true));
        ResultadoDespesa d = r.resultados().get(0);
        assertEquals(new BigDecimal("300.00"), d.valorAprovado());
        assertEquals(new BigDecimal("40.00"), d.valorRecusado());
        assertEquals(new BigDecimal("300.00"), d.limiteAplicado());
        assertEquals(Codigo.LIMITE_EXCEDIDO, d.motivos().get(0).codigo());

        ResultadoDespesa semNota = processar("CC-COMERCIAL", despesa("r-2", "representacao", "190.00", false))
                .resultados().get(0);
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, semNota.motivos().get(0).codigo());
    }

    @Test
    @Tag("AMB-025")
    @DisplayName("RN-016 e RN-009: representacao é recusada em CC-ENG-PLATAFORMA, CC-ADM e centro desconhecido")
    void representacao_recusada_fora_do_comercial() {
        for (String centro : new String[] {"CC-ENG-PLATAFORMA", "CC-ADM", "CC-SUPORTE-N2"}) {
            ResultadoDespesa d = processar(centro, despesa("r-1", "representacao", "50.00", true)).resultados().get(0);
            assertEquals(Status.RECUSADA, d.status(), centro);
            assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, d.motivos().get(0).codigo(), centro);
        }
    }

    @Test
    @DisplayName("RN-014: CC-COMERCIAL transporte de 150,00 e hospedagem de 400,00 (uma diária) são integrais")
    void comercial_transporte_e_hospedagem() {
        ResultadoGeral r = processar("CC-COMERCIAL",
                despesa("c-1", "transporte_urbano", "150.00", true), despesa("c-2", "hospedagem", "400.00", true));
        assertEquals(Status.APROVADA_INTEGRAL, r.resultados().get(0).status());
        assertEquals(new BigDecimal("150.00"), r.resultados().get(0).limiteAplicado());
        assertEquals(Status.APROVADA_INTEGRAL, r.resultados().get(1).status());
        assertEquals(new BigDecimal("400.00"), r.resultados().get(1).limiteAplicado());
    }

    @Test
    @DisplayName("RN-014: viagem usa o fator do arquivo: CC-COMERCIAL alimentação em viagem tem limite 135,00")
    void viagem_com_o_fator_do_arquivo() {
        String d = "{\"id\":\"v-1\",\"data\":\"2026-07-10\",\"categoria\":\"alimentacao\",\"valor\":140.00,"
                + "\"tem_nota_fiscal\":true,\"em_viagem\":true}";
        ResultadoDespesa r = processar("CC-COMERCIAL", d).resultados().get(0);
        assertEquals(new BigDecimal("135.00"), r.limiteAplicado());
        assertEquals(new BigDecimal("135.00"), r.valorAprovado());
    }

    @Test
    @DisplayName("RN-014: com uma cópia do arquivo em que um limite mudou, o mesmo caso dá outro resultado (nenhum limite fixo no código)")
    void copia_alterada_do_arquivo(@TempDir Path pasta) throws IOException {
        String original = Files.readString(ARQUIVO, StandardCharsets.UTF_8);
        String alterado = original.replace("\"alimentacao\": { \"limite\": 90.00", "\"alimentacao\": { \"limite\": 70.00");
        assertTrue(!alterado.equals(original), "o trecho do arquivo mudou de formato; ajuste o teste");
        Path copia = pasta.resolve("politica-alterada.json");
        Files.writeString(copia, alterado, StandardCharsets.UTF_8);

        ResultadoDespesa antes = processar("CC-COMERCIAL", despesa("a-1", "alimentacao", "95.00", true)).resultados().get(0);
        ResultadoDespesa depois = processar(LeitorDePolitica.ler(copia), "CC-COMERCIAL",
                despesa("a-1", "alimentacao", "95.00", true)).resultados().get(0);
        assertEquals(new BigDecimal("90.00"), antes.valorAprovado());
        assertEquals(new BigDecimal("70.00"), depois.valorAprovado());
        assertEquals(new BigDecimal("25.00"), depois.valorRecusado());
    }
}
