package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-007: validação do arquivo inteiro (RN-012), antes do passo 1. Parte "arquivo" desta classe;
 * a parte "despesa" vem nas tasks T-009 a T-011.
 */
@Tag("RN-012")
class Rn012ValidacaoDaEntradaTest {

    private static final Bruto ID = new Bruto.Texto("c-0417");
    private static final Bruto COMPETENCIA = new Bruto.Texto("2026-07");
    private static final Bruto INICIO = new Bruto.Texto("2026-07-01");
    private static final Bruto FIM = new Bruto.Texto("2026-07-31");

    private final Processador processador = new Processador(Politica.v3());

    private static EntradaBruta entrada(Bruto id, Bruto competencia, Bruto inicio, Bruto fim,
            Optional<List<DespesaBruta>> despesas) {
        return new EntradaBruta(id, competencia, inicio, fim, despesas);
    }

    private static EntradaBruta comPeriodo(Bruto competencia, Bruto inicio, Bruto fim) {
        return entrada(ID, competencia, inicio, fim, Optional.of(List.of()));
    }

    private static EntradaBruta doJson(String json) {
        return LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8));
    }

    private ErroDeEntrada rejeita(EntradaBruta e) {
        return assertThrows(ErroDeEntrada.class, () -> processador.processar(e));
    }

    // ---- colaborador.id ---------------------------------------------------------------------

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: colaborador.id ausente, null, numérico, booleano ou objeto → erro")
    void rn012_colaborador_id_invalido_rejeita_o_arquivo() {
        Bruto[] invalidos = {
            Bruto.AUSENTE,
            Bruto.NULO,
            new Bruto.Numero(new BigDecimal("417"), true),
            new Bruto.Booleano(true),
            Bruto.OUTRO
        };
        for (Bruto id : invalidos) {
            ErroDeEntrada e = rejeita(entrada(id, COMPETENCIA, INICIO, FIM, Optional.of(List.of())));
            assertTrue(e.getMessage().contains("colaborador.id"), e.getMessage());
        }
    }

    @Test
    @DisplayName("RN-012: a spec só exige texto em colaborador.id; texto vazio é aceito (sem regra extra)")
    void rn012_colaborador_id_texto_vazio_e_aceito() {
        ResultadoGeral r = processador.processar(entrada(
                new Bruto.Texto(""), COMPETENCIA, INICIO, FIM, Optional.of(List.of())));
        assertEquals("", r.colaboradorId());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: colaborador e periodo ausentes, null, texto ou lista (lidos do JSON) → erro")
    void rn012_colaborador_e_periodo_que_nao_sao_objetos() {
        String periodo = "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}";
        String colaborador = "\"colaborador\":{\"id\":\"c-1\"}";
        String[] jsons = {
            "{" + periodo + ",\"despesas\":[]}",
            "{\"colaborador\":null," + periodo + ",\"despesas\":[]}",
            "{\"colaborador\":\"c-1\"," + periodo + ",\"despesas\":[]}",
            "{\"colaborador\":[{\"id\":\"c-1\"}]," + periodo + ",\"despesas\":[]}",
            "{\"colaborador\":{\"id\":417}," + periodo + ",\"despesas\":[]}",
            "{\"colaborador\":{\"id\":null}," + periodo + ",\"despesas\":[]}",
            "{\"colaborador\":{}," + periodo + ",\"despesas\":[]}",
            "{" + colaborador + ",\"despesas\":[]}",
            "{" + colaborador + ",\"periodo\":null,\"despesas\":[]}",
            "{" + colaborador + ",\"periodo\":\"2026-07\",\"despesas\":[]}",
            "{" + colaborador + ",\"periodo\":[1,2],\"despesas\":[]}",
            "[1,2,3]",
            "null"
        };
        for (String json : jsons) {
            assertThrows(ErroDeEntrada.class, () -> processador.processar(doJson(json)), json);
        }
    }

    // ---- competencia ------------------------------------------------------------------------

    @Test
    @Tag("AMB-010")
    @Tag("PD-5")
    @DisplayName("RN-012: competencia ausente, null, número ou booleano → erro")
    void rn012_competencia_com_tipo_errado() {
        Bruto[] invalidas = {
            Bruto.AUSENTE, Bruto.NULO, new Bruto.Numero(new BigDecimal("202607"), true), new Bruto.Booleano(false)
        };
        for (Bruto competencia : invalidas) {
            ErroDeEntrada e = rejeita(comPeriodo(competencia, INICIO, FIM));
            assertTrue(e.getMessage().contains("periodo.competencia"), e.getMessage());
        }
    }

    @ParameterizedTest(name = "competencia inválida: \"{0}\"")
    @DisplayName("RN-012: competencia fora do formato AAAA-MM ou com mês inexistente → erro")
    @Tag("AMB-010")
    @Tag("PD-5")
    @ValueSource(strings = {
        "2026-7", "2026-13", "2026-00", "julho de 2026", "26-07", "2026/07", "2026-07-01",
        " 2026-07", "2026-07 ", "", "2026-7-1", "2026-007", "20260-07", "2026-1O"
    })
    void rn012_competencia_com_formato_ou_mes_invalido(String texto) {
        ErroDeEntrada e = rejeita(comPeriodo(new Bruto.Texto(texto), INICIO, FIM));
        assertTrue(e.getMessage().contains("periodo.competencia"), e.getMessage());
    }

    @ParameterizedTest(name = "competencia válida: {0}")
    @DisplayName("RN-012: competencia com mês de 01 a 12 é aceita")
    @Tag("PD-5")
    @ValueSource(strings = {"2026-01", "2026-07", "2026-09", "2026-10", "2026-12", "2024-02"})
    void rn012_competencia_valida(String texto) {
        ResultadoGeral r = processador.processar(comPeriodo(new Bruto.Texto(texto), INICIO, FIM));
        assertEquals(YearMonth.parse(texto), r.periodo().competencia());
    }

    @Test
    @Tag("AMB-010")
    @Tag("PD-5")
    @DisplayName("RN-012: competencia válida mas divergente de inicio/fim não é erro (aviso é da T-008)")
    void rn012_competencia_divergente_nao_rejeita_o_arquivo() {
        assertDoesNotThrow(() -> processador.processar(
                comPeriodo(COMPETENCIA, INICIO, new Bruto.Texto("2026-08-05"))));
    }

    // ---- inicio e fim -----------------------------------------------------------------------

    @ParameterizedTest(name = "data inválida: \"{0}\"")
    @DisplayName("RN-012: inicio e fim que não são datas AAAA-MM-DD válidas → erro")
    @ValueSource(strings = {
        "2026-02-30", "2026-02-29", "2026-13-01", "2026-00-10", "2026-07-32", "2026-07-00",
        "2026-7-1", "01/07/2026", "2026-07", "", "hoje", " 2026-07-01", "2026-07-01 "
    })
    void rn012_inicio_e_fim_com_data_invalida(String texto) {
        ErroDeEntrada comInicioInvalido = rejeita(comPeriodo(COMPETENCIA, new Bruto.Texto(texto), FIM));
        assertTrue(comInicioInvalido.getMessage().contains("periodo.inicio"), comInicioInvalido.getMessage());
        ErroDeEntrada comFimInvalido = rejeita(comPeriodo(COMPETENCIA, INICIO, new Bruto.Texto(texto)));
        assertTrue(comFimInvalido.getMessage().contains("periodo.fim"), comFimInvalido.getMessage());
    }

    @Test
    @DisplayName("RN-012: inicio e fim ausentes, null, número ou booleano → erro")
    void rn012_inicio_e_fim_com_tipo_errado() {
        Bruto[] invalidos = {
            Bruto.AUSENTE, Bruto.NULO, new Bruto.Numero(new BigDecimal("20260701"), true),
            new Bruto.Booleano(true), Bruto.OUTRO
        };
        for (Bruto invalido : invalidos) {
            assertTrue(rejeita(comPeriodo(COMPETENCIA, invalido, FIM)).getMessage().contains("periodo.inicio"));
            assertTrue(rejeita(comPeriodo(COMPETENCIA, INICIO, invalido)).getMessage().contains("periodo.fim"));
        }
    }

    @Test
    @DisplayName("RN-012: 29/02 de ano bissexto é data válida")
    void rn012_data_bissexta_valida() {
        ResultadoGeral r = processador.processar(comPeriodo(
                new Bruto.Texto("2024-02"), new Bruto.Texto("2024-02-29"), new Bruto.Texto("2024-02-29")));
        assertEquals(LocalDate.of(2024, 2, 29), r.periodo().inicio());
    }

    @Test
    @Tag("PD-5")
    @DisplayName("RN-012 (D-002, conf. 3): inicio posterior a fim → erro")
    void rn012_inicio_posterior_a_fim_rejeita() {
        ErroDeEntrada e = rejeita(comPeriodo(COMPETENCIA,
                new Bruto.Texto("2026-07-31"), new Bruto.Texto("2026-07-01")));
        assertTrue(e.getMessage().contains("periodo.inicio"), e.getMessage());
        assertTrue(e.getMessage().contains("posterior"), e.getMessage());
        rejeita(comPeriodo(COMPETENCIA, new Bruto.Texto("2026-07-02"), new Bruto.Texto("2026-07-01")));
    }

    @Test
    @Tag("PD-5")
    @DisplayName("RN-012 (D-002, conf. 3): inicio igual a fim → válido")
    void rn012_inicio_igual_a_fim_e_valido() {
        ResultadoGeral r = processador.processar(comPeriodo(COMPETENCIA,
                new Bruto.Texto("2026-07-15"), new Bruto.Texto("2026-07-15")));
        assertEquals(r.periodo().inicio(), r.periodo().fim());
        assertEquals(LocalDate.of(2026, 7, 15), r.periodo().inicio());
    }

    // ---- despesas ---------------------------------------------------------------------------

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: despesas ausente, null ou que não é lista → erro")
    void rn012_despesas_sem_lista_rejeita_o_arquivo() {
        ErroDeEntrada e = rejeita(entrada(ID, COMPETENCIA, INICIO, FIM, Optional.empty()));
        assertTrue(e.getMessage().contains("despesas"), e.getMessage());

        String cabecalho = "\"colaborador\":{\"id\":\"c-1\"},"
                + "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}";
        for (String despesas : new String[] {"", ",\"despesas\":null", ",\"despesas\":{}",
                ",\"despesas\":\"d-001\"", ",\"despesas\":5", ",\"despesas\":true"}) {
            assertThrows(ErroDeEntrada.class,
                    () -> processador.processar(doJson("{" + cabecalho + despesas + "}")), despesas);
        }
    }

    @Test
    @Tag("AMB-018")
    @Tag("PD-7")
    @Tag("RN-013")
    @DisplayName("RN-012/RN-013 (PD-7): despesas [] → resultados vazia, contagens 0, totais 0,00")
    void rn012_lista_vazia_gera_resultado_vazio() {
        ResultadoGeral r = processador.processar(doJson("""
                {"colaborador":{"id":"c-0417"},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[]}"""));
        assertEquals("c-0417", r.colaboradorId());
        assertEquals(new Periodo(YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31)),
                r.periodo());
        assertTrue(r.resultados().isEmpty());
        assertTrue(r.avisos().isEmpty());

        Totais t = r.totais();
        assertEquals(0, t.quantidadeDespesas());
        assertEquals(0, t.aprovadasIntegralmente());
        assertEquals(0, t.aprovadasParcialmente());
        assertEquals(0, t.recusadas());
        for (BigDecimal total : List.of(t.totalAprovado(), t.totalRecusado(), t.totalEstornosIgnorados())) {
            assertEquals(0, BigDecimal.ZERO.compareTo(total));
            assertEquals("0.00", total.toPlainString(), "totais monetários saem com duas casas");
        }
    }

    @Test
    @Tag("PD-7")
    @DisplayName("RN-012: colaborador.nome e centro_custo de qualquer tipo não afetam a validação")
    void rn012_nome_e_centro_de_custo_sao_informativos() {
        ResultadoGeral r = processador.processar(doJson("""
                {"colaborador":{"id":"c-1","nome":123,"centro_custo":null},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[]}"""));
        assertEquals("c-1", r.colaboradorId());
    }

    // ---- Ordem: arquivo antes do passo 1 ------------------------------------------------------

    @Test
    @Tag("AMB-018")
    @DisplayName("Seção 8: arquivo inválido é rejeitado antes de qualquer despesa ser examinada")
    void rn012_arquivo_invalido_nunca_chega_ao_passo_1() {
        // Despesas inválidas (e não vazias) com período inválido: o erro é de arquivo, e o
        // núcleo não chega a tentar processar as despesas (o que ainda lançaria outra exceção).
        String json = """
                {"colaborador":{"id":"c-1"},
                 "periodo":{"competencia":"2026-13","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[{"id":"d-1"}, 5, null]}""";
        assertThrows(ErroDeEntrada.class, () -> processador.processar(doJson(json)));

        String semId = """
                {"colaborador":{"id":417},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[{"id":"d-1","valor":"x"}]}""";
        assertThrows(ErroDeEntrada.class, () -> processador.processar(doJson(semId)));
    }

    @Test
    @DisplayName("Processador exige uma política")
    void processador_exige_politica() {
        assertThrows(NullPointerException.class, () -> new Processador(null));
    }
}
