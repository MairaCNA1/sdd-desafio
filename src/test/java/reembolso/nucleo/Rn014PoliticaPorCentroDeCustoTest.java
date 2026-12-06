package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-033: escolha da política pelo centro de custo e aviso (RN-014, AMB-023, AMB-024, AMB-025), de
 * ponta a ponta no núcleo ({@link Processador}) com entrada lida pelo leitor real. A política de
 * teste é a da tabela da spec, escrita à mão em {@link PoliticaDeReembolsoTest#v4()}; os mesmos
 * casos com o arquivo real do envelope estão na T-034.
 */
@Tag("RN-014")
@Tag("AMB-023")
@Tag("AMB-024")
class Rn014PoliticaPorCentroDeCustoTest {

    private static final String PERIODO = "\"periodo\":{\"competencia\":\"2026-07\","
            + "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}";

    private static String despesa(String id, String categoria, String valor, boolean nota) {
        return "{\"id\":\"" + id + "\",\"data\":\"2026-07-10\",\"categoria\":\"" + categoria
                + "\",\"valor\":" + valor + ",\"tem_nota_fiscal\":" + nota + ",\"fornecedor\":\"F-" + id + "\"}";
    }

    /** {@code centro} é o texto JSON do campo (com aspas) ou {@code null} para omitir a chave. */
    private static ResultadoGeral processar(PoliticaDeReembolso politica, String centro, String... despesas) {
        String colaborador = "{\"id\":\"c-1\"" + (centro == null ? "" : ",\"centro_custo\":" + centro) + "}";
        String json = "{\"colaborador\":" + colaborador + "," + PERIODO + ",\"despesas\":["
                + String.join(",", despesas) + "]}";
        return Processador.de(politica).processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static ResultadoGeral v4(String centro, String... despesas) {
        return processar(PoliticaDeReembolsoTest.v4(), centro, despesas);
    }

    private static void confere(String aprovado, String recusado, Status status, ResultadoDespesa r) {
        assertEquals(new BigDecimal(aprovado), r.valorAprovado(), "aprovado");
        assertEquals(new BigDecimal(recusado), r.valorRecusado(), "recusado");
        assertEquals(status, r.status());
    }

    private static boolean temAvisoDeCentro(ResultadoGeral r) {
        return r.avisos().stream().anyMatch(a -> a.codigo() == Codigo.CENTRO_CUSTO_SEM_POLITICA);
    }

    @Test
    @DisplayName("RN-014: CC-COMERCIAL alimentação de 95,00 com nota: 90,00 e 5,00 (limite 90,00); transporte de 150,00 integral")
    void comercial() {
        ResultadoGeral r = v4("\"CC-COMERCIAL\"",
                despesa("a-1", "alimentacao", "95.00", true), despesa("a-2", "transporte_urbano", "150.00", true));
        confere("90.00", "5.00", Status.APROVADA_PARCIAL, r.resultados().get(0));
        assertEquals(new BigDecimal("90.00"), r.resultados().get(0).limiteAplicado());
        confere("150.00", "0.00", Status.APROVADA_INTEGRAL, r.resultados().get(1));
        assertTrue(r.avisos().isEmpty());
    }

    @Test
    @DisplayName("RN-014: CC-ENG-PLATAFORMA alimentação de 72,50 integral (limite 75,00)")
    void eng_alimentacao() {
        ResultadoDespesa d = v4("\"CC-ENG-PLATAFORMA\"", despesa("a-1", "alimentacao", "72.50", true)).resultados().get(0);
        confere("72.50", "0.00", Status.APROVADA_INTEGRAL, d);
        assertEquals(new BigDecimal("75.00"), d.limiteAplicado());
    }

    @Test
    @DisplayName("RN-014 e AMB-025: CC-ADM alimentação de 50,00 → 45,00; hospedagem de 310,00 com nota cai no padrão (250,00)")
    void adm() {
        ResultadoGeral r = v4("\"CC-ADM\"",
                despesa("a-1", "alimentacao", "50.00", true), despesa("a-2", "hospedagem", "310.00", true));
        confere("45.00", "5.00", Status.APROVADA_PARCIAL, r.resultados().get(0));
        confere("250.00", "60.00", Status.APROVADA_PARCIAL, r.resultados().get(1));
        assertEquals(new BigDecimal("250.00"), r.resultados().get(1).limiteAplicado());
    }

    @Test
    @DisplayName("RN-014: CC-ADM, alimentação de 95,00 no dia: 45,00 aprovados e 50,00 recusados")
    void adm_95() {
        confere("45.00", "50.00", Status.APROVADA_PARCIAL,
                v4("\"CC-ADM\"", despesa("a-1", "alimentacao", "95.00", true)).resultados().get(0));
    }

    @Test
    @Tag("AMB-024")
    @DisplayName("AMB-024: um centro de nome vazio cadastrado no arquivo nunca casa com 'não informado'")
    void centro_vazio_cadastrado_nao_casa() {
        Map<String, Map<String, RegraDeCategoria>> centros = new LinkedHashMap<>();
        centros.put("", Map.of("alimentacao", new RegraDeCategoria(new BigDecimal("10"), Periodicidade.DIA)));
        centros.put("  ", Map.of("alimentacao", new RegraDeCategoria(new BigDecimal("10"), Periodicidade.DIA)));
        PoliticaDeReembolso politica = PoliticaDeReembolso.de(
                Map.of("alimentacao", new RegraDeCategoria(new BigDecimal("60"), Periodicidade.DIA)),
                centros, new BigDecimal("1.50"), new BigDecimal("100.00"));
        for (String centro : new String[] {"\"\"", "\"  \"", "null", "7", null}) {
            ResultadoGeral r = processar(politica, centro, despesa("a-1", "alimentacao", "50.00", true));
            confere("50.00", "0.00", Status.APROVADA_INTEGRAL, r.resultados().get(0));
            assertTrue(temAvisoDeCentro(r), "centro " + centro);
        }
    }

    @Test
    @DisplayName("RN-014: CC-SUPORTE-N2 (não cadastrado) usa o padrão e emite o aviso CENTRO_CUSTO_SEM_POLITICA")
    void centro_desconhecido() {
        ResultadoGeral r = v4("\"CC-SUPORTE-N2\"", despesa("a-1", "alimentacao", "58.00", true));
        confere("58.00", "0.00", Status.APROVADA_INTEGRAL, r.resultados().get(0));
        assertEquals(new BigDecimal("60.00"), r.resultados().get(0).limiteAplicado());
        assertEquals(1, r.avisos().size());
        assertEquals(Codigo.CENTRO_CUSTO_SEM_POLITICA, r.avisos().get(0).codigo());
        assertTrue(r.avisos().get(0).descricao().contains("CC-SUPORTE-N2"), r.avisos().get(0).descricao());
    }

    @ParameterizedTest(name = "[{index}] centro_custo {0}: política padrão e aviso")
    @ValueSource(strings = {"null", "\"\"", "7", "true", "[]", "{}", "\"cc-comercial\"", "\" CC-COMERCIAL\"", "\"CC-COMERCIAL \""})
    @Tag("AMB-024")
    void centro_nao_informado_ou_diferente(String centro) {
        ResultadoGeral r = v4(centro, despesa("a-1", "alimentacao", "95.00", true));
        confere("60.00", "35.00", Status.APROVADA_PARCIAL, r.resultados().get(0));
        assertTrue(temAvisoDeCentro(r), "esperava o aviso");
    }

    @Test
    @Tag("AMB-023")
    @DisplayName("AMB-023: colaborador sem a chave centro_custo: política padrão e aviso")
    void centro_ausente() {
        ResultadoGeral r = v4(null, despesa("a-1", "alimentacao", "95.00", true));
        confere("60.00", "35.00", Status.APROVADA_PARCIAL, r.resultados().get(0));
        assertTrue(temAvisoDeCentro(r));
    }

    @Test
    @DisplayName("RN-014: sem política com centros (v3) o centro é ignorado e nunca há aviso")
    void sem_politica_com_centros() {
        for (String centro : new String[] {"\"CC-ENG-PLATAFORMA\"", "null", "7", null}) {
            ResultadoGeral r = processar(PoliticaDeReembolso.v3(), centro,
                    despesa("a-1", "hospedagem", "100.00", true), despesa("a-2", "alimentacao", "95.00", true));
            confere("100.00", "0.00", Status.APROVADA_INTEGRAL, r.resultados().get(0));
            confere("60.00", "35.00", Status.APROVADA_PARCIAL, r.resultados().get(1));
            assertTrue(r.avisos().isEmpty(), "centro " + centro);
        }
    }

    @Test
    @DisplayName("RN-014: política com padrão mas nenhum centro cadastrado nunca emite o aviso")
    void politica_sem_centros_cadastrados() {
        PoliticaDeReembolso semCentros = PoliticaDeReembolso.de(
                Map.of("alimentacao", new RegraDeCategoria(new BigDecimal("60"), Periodicidade.DIA)),
                Map.of(), new BigDecimal("1.50"), new BigDecimal("100.00"));
        assertTrue(processar(semCentros, "\"CC-X\"", despesa("a-1", "alimentacao", "10.00", true)).avisos().isEmpty());
        assertTrue(processar(semCentros, null, despesa("a-1", "alimentacao", "10.00", true)).avisos().isEmpty());
    }

    @Test
    @DisplayName("RN-014: mudar um valor da política muda o resultado sem mudar o programa")
    void mudar_o_arquivo_muda_o_resultado() {
        Map<String, RegraDeCategoria> padrao = Map.of(
                "alimentacao", new RegraDeCategoria(new BigDecimal("60"), Periodicidade.DIA));
        Map<String, Map<String, RegraDeCategoria>> centros = new LinkedHashMap<>();
        centros.put("CC-COMERCIAL", Map.of("alimentacao", new RegraDeCategoria(new BigDecimal("70"), Periodicidade.DIA)));
        PoliticaDeReembolso alterada = PoliticaDeReembolso.de(padrao, centros, new BigDecimal("1.50"), new BigDecimal("100.00"));
        confere("70.00", "25.00", Status.APROVADA_PARCIAL,
                processar(alterada, "\"CC-COMERCIAL\"", despesa("a-1", "alimentacao", "95.00", true)).resultados().get(0));
        confere("90.00", "5.00", Status.APROVADA_PARCIAL,
                v4("\"CC-COMERCIAL\"", despesa("a-1", "alimentacao", "95.00", true)).resultados().get(0));
    }

    @Test
    @DisplayName("RN-014: a política vale para o arquivo inteiro: a categoria só do COMERCIAL é recusada no padrão")
    void politica_unica_para_o_arquivo() {
        ResultadoGeral r = v4("\"CC-COMERCIAL\"",
                despesa("a-1", "representacao", "100.00", true), despesa("a-2", "alimentacao", "10.00", true));
        confere("100.00", "0.00", Status.APROVADA_INTEGRAL, r.resultados().get(0));
        ResultadoGeral desconhecido = v4("\"CC-X\"", despesa("a-1", "representacao", "100.00", true));
        assertEquals(Status.RECUSADA, desconhecido.resultados().get(0).status());
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, desconhecido.resultados().get(0).motivos().get(0).codigo());
    }

    @Test
    @DisplayName("RN-014 e RN-007: os dois avisos saem, o de competência primeiro")
    void ordem_dos_avisos() {
        String json = "{\"colaborador\":{\"id\":\"c-1\",\"centro_custo\":\"CC-X\"},"
                + "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-08-05\"},"
                + "\"despesas\":[]}";
        ResultadoGeral r = Processador.de(PoliticaDeReembolsoTest.v4())
                .processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
        assertEquals(List.of(Codigo.COMPETENCIA_INCONSISTENTE, Codigo.CENTRO_CUSTO_SEM_POLITICA),
                r.avisos().stream().map(Aviso::codigo).toList());
    }

    @Test
    @DisplayName("RN-013: a mesma entrada com a mesma política dá o mesmo resultado")
    void deterministico() {
        String[] ds = {despesa("a-1", "alimentacao", "95.00", true), despesa("a-2", "hospedagem", "310.00", true)};
        assertEquals(v4("\"CC-ADM\"", ds), v4("\"CC-ADM\"", ds));
    }
}
