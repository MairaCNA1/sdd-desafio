package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-022: passo 7 (registro, status, motivo e totais) e as três passagens ligadas ao
 * {@link Processador}. Os valores do exemplo oficial são os da tabela 7.1 da spec, escritos à mão.
 * A ordem das regras é a da seção 8; o teste transversal completo é da T-023.
 */
@Tag("RN-013")
@Tag("RN-004")
@Tag("AMB-019")
class Rn013IntegridadeDoResultadoTest {

    private static final Processador PROCESSADOR = new Processador(Politica.v3());

    private static final String CABECALHO = "\"colaborador\":{\"id\":\"c-0417\"},\"periodo\":{\"competencia\":\"2026-07\","
            + "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}";

    private static ResultadoGeral processar(String... despesas) {
        String json = "{" + CABECALHO + ",\"despesas\":[" + String.join(",", despesas) + "]}";
        return PROCESSADOR.processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static String despesa(String id, String data, String categoria, String valor, boolean nota, String extra) {
        return "{\"id\":\"" + id + "\",\"data\":\"" + data + "\",\"categoria\":\"" + categoria + "\",\"valor\":" + valor
                + ",\"tem_nota_fiscal\":" + nota + extra + "}";
    }

    private static String despesa(String id, String data, String categoria, String valor, boolean nota) {
        return despesa(id, data, categoria, valor, nota, "");
    }

    private static ResultadoGeral oficial() {
        return PROCESSADOR.processar(LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json")));
    }

    private static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }

    private static Codigo codigo(ResultadoDespesa r) {
        assertEquals(1, r.motivos().size());
        return r.motivos().get(0).codigo();
    }

    // ---- exemplo oficial completo (tabela 7.1) -----------------------------------------------

    /** id, data, categoria, original, aprovado, recusado, status, limite (ou null), motivo (ou null). */
    private record Esperado(String id, String data, String categoria, String original, String aprovado,
            String recusado, Status status, String limite, Codigo motivo) {}

    private static final List<Esperado> TABELA_7_1 = List.of(
            new Esperado("d-001", "2026-07-03", "alimentacao", "72.50", "60.00", "12.50", Status.APROVADA_PARCIAL, "60.00", Codigo.LIMITE_EXCEDIDO),
            new Esperado("d-002", "2026-07-03", "alimentacao", "38.00", "0.00", "38.00", Status.RECUSADA, "60.00", Codigo.SALDO_DIARIO_ESGOTADO),
            new Esperado("d-003", "2026-07-06", "transporte_urbano", "100.00", "80.00", "20.00", Status.APROVADA_PARCIAL, "80.00", Codigo.LIMITE_EXCEDIDO),
            new Esperado("d-004", "2026-07-06", "transporte_urbano", "100.01", "0.00", "100.01", Status.RECUSADA, null, Codigo.NOTA_FISCAL_AUSENTE),
            new Esperado("d-005", "2026-07-07", "coworking", "89.00", "0.00", "89.00", Status.RECUSADA, null, Codigo.CATEGORIA_NAO_REEMBOLSAVEL),
            new Esperado("d-006", "2026-07-09", "alimentacao", "54.90", "54.90", "0.00", Status.APROVADA_INTEGRAL, "60.00", null),
            new Esperado("d-007", "2026-07-09", "alimentacao", "54.90", "0.00", "54.90", Status.RECUSADA, null, Codigo.DUPLICATA),
            new Esperado("d-008", "2026-04-15", "alimentacao", "41.00", "0.00", "41.00", Status.RECUSADA, null, Codigo.FORA_DA_COMPETENCIA),
            new Esperado("d-009", "2026-07-11", "transporte_urbano", "-45.00", "0.00", "0.00", Status.RECUSADA, null, Codigo.VALOR_NEGATIVO),
            new Esperado("d-010", "2026-07-14", "hospedagem", "480.00", "250.00", "230.00", Status.APROVADA_PARCIAL, "250.00", Codigo.LIMITE_EXCEDIDO),
            new Esperado("d-011", "2026-07-15", "alimentacao", "33.33", "33.33", "0.00", Status.APROVADA_INTEGRAL, "60.00", null),
            new Esperado("d-012", "2026-07-18", "alimentacao", "47.20", "47.20", "0.00", Status.APROVADA_INTEGRAL, "60.00", null),
            new Esperado("d-013", "2026-07-22", "hospedagem", "690.00", "0.00", "690.00", Status.RECUSADA, null, Codigo.NOTA_FISCAL_AUSENTE),
            new Esperado("d-014", "2026-07-31", "alimentacao", "61.00", "60.00", "1.00", Status.APROVADA_PARCIAL, "60.00", Codigo.LIMITE_EXCEDIDO));

    @Test
    @DisplayName("RN-013: exemplo oficial completo: os 14 id, na ordem, com status, valores, limite, motivo e em_viagem da tabela 7.1")
    void rn013_exemplo_oficial_por_despesa() {
        ResultadoGeral r = oficial();
        assertEquals(TABELA_7_1.size(), r.resultados().size());
        for (int i = 0; i < TABELA_7_1.size(); i++) {
            Esperado e = TABELA_7_1.get(i);
            ResultadoDespesa x = r.resultados().get(i);
            String onde = e.id() + " (posição " + (i + 1) + ")";
            assertEquals(i + 1, x.posicao(), onde);
            assertEquals(e.id(), x.id(), onde);
            assertEquals(LocalDate.parse(e.data()), x.data(), onde);
            assertEquals(e.categoria(), x.categoria(), onde);
            assertEquals(d(e.original()), x.valorOriginal(), onde);
            assertEquals(d(e.aprovado()), x.valorAprovado(), onde);
            assertEquals(d(e.recusado()), x.valorRecusado(), onde);
            assertEquals(e.status(), x.status(), onde);
            assertEquals(Boolean.FALSE, x.emViagem(), onde);
            if (e.limite() == null) {
                assertNull(x.limiteAplicado(), onde);
            } else {
                assertEquals(d(e.limite()), x.limiteAplicado(), onde);
            }
            if (e.motivo() == null) {
                assertTrue(x.motivos().isEmpty(), onde);
            } else {
                assertEquals(e.motivo(), codigo(x), onde);
            }
        }
    }

    @Test
    @DisplayName("RN-013: exemplo oficial completo: totais 3 / 4 / 7, 585,43, 1276,41 e −45,00, sem avisos, colaborador e período copiados")
    void rn013_exemplo_oficial_totais() {
        ResultadoGeral r = oficial();
        Totais t = r.totais();
        assertEquals(14, t.quantidadeDespesas());
        assertEquals(3, t.aprovadasIntegralmente());
        assertEquals(4, t.aprovadasParcialmente());
        assertEquals(7, t.recusadas());
        assertEquals(d("585.43"), t.totalAprovado());
        assertEquals(d("1276.41"), t.totalRecusado());
        assertEquals(d("-45.00"), t.totalEstornosIgnorados());
        assertTrue(r.avisos().isEmpty());
        assertEquals("c-0417", r.colaboradorId());
        assertEquals(LocalDate.parse("2026-07-01"), r.periodo().inicio());
        assertEquals(LocalDate.parse("2026-07-31"), r.periodo().fim());
        // A soma dos valores positivos da entrada, já arredondados, é 1861,84 = 585,43 + 1276,41 (seção 7.1).
        assertEquals(d("1861.84"), t.totalAprovado().add(t.totalRecusado()));
    }

    // ---- integridade -------------------------------------------------------------------------

    @Test
    @DisplayName("RN-013: mesma quantidade e mesma ordem de resultados que a entrada, com valores ruins e id repetido no meio")
    void rn013_quantidade_e_ordem() {
        ResultadoGeral r = processar(
                despesa("a", "2026-07-03", "alimentacao", "10.00", true),
                "{\"id\":\"b\"}",
                despesa("a", "2026-07-03", "alimentacao", "11.00", true),
                despesa("c", "2026-04-01", "alimentacao", "12.00", true),
                despesa("d", "2026-07-04", "coworking", "13.00", true),
                despesa("e", "2026-07-05", "alimentacao", "-1.00", true));
        assertEquals(6, r.resultados().size());
        assertEquals(6, r.totais().quantidadeDespesas());
        assertEquals(List.of(1, 2, 3, 4, 5, 6), r.resultados().stream().map(ResultadoDespesa::posicao).toList());
        assertEquals("a", r.resultados().get(0).id());
        assertEquals("b", r.resultados().get(1).id());
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r.resultados().get(1)));
        assertEquals("a", r.resultados().get(2).id());
        assertEquals("e", r.resultados().get(5).id());
    }

    @Test
    @DisplayName("RN-013: aprovada_integral se e só se motivos vazia; os demais têm exatamente um motivo")
    void rn013_status_e_motivos() {
        for (ResultadoDespesa x : oficial().resultados()) {
            if (x.status() == Status.APROVADA_INTEGRAL) {
                assertTrue(x.motivos().isEmpty(), x.id());
            } else {
                assertEquals(1, x.motivos().size(), x.id());
            }
        }
    }

    @Test
    @DisplayName("RN-013: as contagens somam o total e os totais batem com a soma das linhas, num arquivo misto")
    void rn013_contagens_e_totais_somam() {
        ResultadoGeral r = processar(
                despesa("a", "2026-07-03", "alimentacao", "72.50", true),
                despesa("b", "2026-07-03", "alimentacao", "38.00", true),
                despesa("c", "2026-07-06", "transporte_urbano", "50.00", true),
                despesa("d", "2026-07-06", "transporte_urbano", "100.01", false),
                despesa("e", "2026-07-14", "hospedagem", "250.00", true),
                despesa("f", "2026-07-11", "transporte_urbano", "-45.00", false),
                "{\"id\":\"g\",\"valor\":\"abc\"}");
        Totais t = r.totais();
        assertEquals(7, t.quantidadeDespesas());
        assertEquals(t.quantidadeDespesas(), t.aprovadasIntegralmente() + t.aprovadasParcialmente() + t.recusadas());
        // Contagens escritas à mão: integrais c e e; parcial a; recusadas b, d, f e g.
        assertEquals(2, t.aprovadasIntegralmente());
        assertEquals(1, t.aprovadasParcialmente());
        assertEquals(4, t.recusadas());
        // Recusado: a 12,50 + b 38,00 + d 100,01 = 150,51; f é estorno e g tem valor não lido.
        assertEquals(d("150.51"), t.totalRecusado());
        BigDecimal aprovado = BigDecimal.ZERO;
        BigDecimal recusado = BigDecimal.ZERO;
        for (ResultadoDespesa x : r.resultados()) {
            aprovado = aprovado.add(x.valorAprovado());
            recusado = recusado.add(x.valorRecusado());
        }
        assertEquals(0, t.totalAprovado().compareTo(aprovado));
        assertEquals(0, t.totalRecusado().compareTo(recusado));
        // Aprovado: a 60,00 + c 50,00 + e 250,00 = 360,00.
        assertEquals(d("360.00"), t.totalAprovado());
        assertEquals(d("-45.00"), t.totalEstornosIgnorados());
    }

    @Test
    @DisplayName("RN-004/RN-013: para toda despesa de valor positivo, aprovado + recusado = original")
    void rn013_soma_por_despesa() {
        for (ResultadoDespesa x : oficial().resultados()) {
            if (x.valorOriginal() != null && x.valorOriginal().signum() > 0) {
                assertEquals(0, x.valorOriginal().compareTo(x.valorAprovado().add(x.valorRecusado())), x.id());
            }
        }
    }

    @Test
    @DisplayName("RN-013: duas execuções com a mesma entrada dão o mesmo resultado, e o mesmo Processador pode ser reutilizado")
    void rn013_determinismo() {
        assertEquals(oficial(), oficial());
        String[] despesas = {
            despesa("a", "2026-07-03", "alimentacao", "72.50", true),
            despesa("b", "2026-07-03", "alimentacao", "38.00", true)};
        assertEquals(processar(despesas), processar(despesas));
    }

    @Test
    @DisplayName("RN-013: lista despesas vazia: resultados vazia e totais zerados com duas casas")
    void rn013_lista_vazia() {
        ResultadoGeral r = processar();
        assertTrue(r.resultados().isEmpty());
        assertEquals(0, r.totais().quantidadeDespesas());
        assertEquals(d("0.00"), r.totais().totalAprovado());
        assertEquals(d("0.00"), r.totais().totalRecusado());
        assertEquals(d("0.00"), r.totais().totalEstornosIgnorados());
    }

    // ---- id repetido, valor ilegível, estornos -----------------------------------------------

    @Test
    @DisplayName("RN-013/RN-012: id repetido: cada ocorrência aparece uma vez, em ordem; a segunda d-008 é DADOS_INVALIDOS, depois da primeira FORA_DA_COMPETENCIA")
    @Tag("RN-012")
    @Tag("AMB-018")
    void rn012_id_repetido() {
        ResultadoGeral r = processar(
                despesa("d-008", "2026-04-15", "alimentacao", "41.00", true),
                despesa("d-008", "2026-07-07", "alimentacao", "20.00", true));
        assertEquals(2, r.resultados().size());
        ResultadoDespesa primeira = r.resultados().get(0);
        ResultadoDespesa segunda = r.resultados().get(1);
        assertEquals("d-008", primeira.id());
        assertEquals("d-008", segunda.id());
        assertEquals(Codigo.FORA_DA_COMPETENCIA, codigo(primeira));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(segunda));
        assertEquals(d("0.00"), segunda.valorAprovado());
        assertEquals(d("20.00"), segunda.valorOriginal());
        assertEquals(d("20.00"), segunda.valorRecusado());
        assertEquals(Status.RECUSADA, segunda.status());
        assertTrue(segunda.motivos().get(0).descricao().contains("posição 1"), segunda.motivos().get(0).descricao());
        assertEquals(d("0.00"), r.totais().totalAprovado());
        assertEquals(d("61.00"), r.totais().totalRecusado());
    }

    @Test
    @DisplayName("RN-012/RN-013: valor ilegível ou de tamanho extremo + d-006: total_aprovado 54,90, total_recusado 0,00, 1 integral e 1 recusada")
    @Tag("RN-012")
    @Tag("AMB-020")
    @Tag("AMB-022")
    @Tag("D-003")
    void rn012_valor_ilegivel_mais_d006() {
        String d006 = despesa("d-006", "2026-07-09", "alimentacao", "54.90", true);
        for (String ruim : List.of(
                "{\"id\":\"x\",\"data\":\"2026-07-09\",\"categoria\":\"alimentacao\",\"valor\":\"abc\",\"tem_nota_fiscal\":true}",
                "{\"id\":\"x\",\"data\":\"2026-07-09\",\"categoria\":\"alimentacao\",\"valor\":1E1001,\"tem_nota_fiscal\":true}",
                "{\"id\":\"x\",\"data\":\"2026-07-09\",\"categoria\":\"alimentacao\",\"tem_nota_fiscal\":true}")) {
            ResultadoGeral r = processar(ruim, d006);
            ResultadoDespesa x = r.resultados().get(0);
            assertNull(x.valorOriginal(), ruim);
            assertEquals(d("0.00"), x.valorAprovado(), ruim);
            assertEquals(d("0.00"), x.valorRecusado(), ruim);
            assertEquals(Status.RECUSADA, x.status(), ruim);
            assertEquals(Codigo.DADOS_INVALIDOS, codigo(x), ruim);
            Totais t = r.totais();
            assertEquals(d("54.90"), t.totalAprovado(), ruim);
            assertEquals(d("0.00"), t.totalRecusado(), ruim);
            assertEquals(1, t.aprovadasIntegralmente(), ruim);
            assertEquals(1, t.recusadas(), ruim);
            assertEquals(d("0.00"), t.totalEstornosIgnorados(), ruim);
        }
    }

    @Test
    @DisplayName("RN-010/RN-013: total_estornos_ignorados soma d-009 (−45,00) e −0,005 (−0,01), e não inclui zero, valor não lido, tamanho extremo nem id repetido")
    @Tag("RN-010")
    @Tag("AMB-022")
    void rn010_estornos() {
        ResultadoGeral soEstornos = processar(
                despesa("d-009", "2026-07-11", "transporte_urbano", "-45.00", false),
                despesa("e", "2026-07-12", "transporte_urbano", "-0.005", false));
        assertEquals(d("-45.01"), soEstornos.totais().totalEstornosIgnorados());
        assertEquals(d("-0.01"), soEstornos.resultados().get(1).valorOriginal());
        assertEquals(d("0.00"), soEstornos.resultados().get(1).valorRecusado());
        assertEquals(d("0.00"), soEstornos.totais().totalRecusado());

        ResultadoGeral fora = processar(
                despesa("a", "2026-07-11", "transporte_urbano", "-45.00", false),
                despesa("b", "2026-07-11", "transporte_urbano", "0.004", false),
                "{\"id\":\"c\",\"valor\":\"abc\"}",
                "{\"id\":\"d\",\"data\":\"2026-07-11\",\"categoria\":\"transporte_urbano\",\"valor\":-1E1001,\"tem_nota_fiscal\":false}",
                despesa("a", "2026-07-11", "transporte_urbano", "-10.00", false));
        assertEquals(d("-45.00"), fora.totais().totalEstornosIgnorados());
        assertEquals(Codigo.VALOR_NEGATIVO, codigo(fora.resultados().get(0)));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(fora.resultados().get(1)));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(fora.resultados().get(4)));
    }

    // ---- campos ilegíveis saem nulos ---------------------------------------------------------

    @Test
    @DisplayName("RN-012/RN-013: campo que não pôde ser lido sai nulo; em_viagem ausente sai falso; os legíveis saem preenchidos")
    @Tag("RN-012")
    void rn012_campos_ilegiveis_nulos() {
        ResultadoGeral r = processar(
                "{\"id\":\"sem-categoria\",\"data\":\"2026-07-03\",\"valor\":10.00,\"tem_nota_fiscal\":true}",
                "{\"id\":7,\"data\":\"2026-02-30\",\"categoria\":\"ALIMENTACAO\",\"valor\":10.00,\"tem_nota_fiscal\":true,\"em_viagem\":\"sim\"}");
        ResultadoDespesa a = r.resultados().get(0);
        assertEquals("sem-categoria", a.id());
        assertEquals(LocalDate.parse("2026-07-03"), a.data());
        assertNull(a.categoria());
        assertEquals(d("10.00"), a.valorOriginal());
        assertEquals(Boolean.FALSE, a.emViagem());
        assertNull(a.limiteAplicado());
        ResultadoDespesa b = r.resultados().get(1);
        assertNull(b.id());
        assertNull(b.data());
        assertEquals("alimentacao", b.categoria());
        assertNull(b.emViagem());
        assertNull(b.limiteAplicado());
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(a));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(b));
    }

    // ---- arquivo misto e ordem das regras ----------------------------------------------------

    @Test
    @DisplayName("RN-013: despesas válidas e recusadas no mesmo arquivo: ordem, status e motivo de cada uma; só as válidas consomem saldo")
    void rn013_arquivo_misto() {
        ResultadoGeral r = processar(
                despesa("v1", "2026-07-03", "alimentacao", "40.00", true),
                despesa("r1", "2026-07-03", "alimentacao", "150.00", false),
                despesa("v2", "2026-07-03", "alimentacao", "40.00", true, ",\"descricao\":\"segundo\""),
                despesa("r2", "2026-07-03", "coworking", "20.00", true),
                despesa("v3", "2026-07-06", "transporte_urbano", "60.00", true));
        List<Status> status = r.resultados().stream().map(ResultadoDespesa::status).toList();
        assertEquals(List.of(Status.APROVADA_INTEGRAL, Status.RECUSADA, Status.APROVADA_PARCIAL,
                Status.RECUSADA, Status.APROVADA_INTEGRAL), status);
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, codigo(r.resultados().get(1)));
        assertEquals(d("20.00"), r.resultados().get(2).valorAprovado());
        assertEquals(d("20.00"), r.resultados().get(2).valorRecusado());
        assertEquals(Codigo.LIMITE_EXCEDIDO, codigo(r.resultados().get(2)));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, codigo(r.resultados().get(3)));
        assertEquals(d("120.00"), r.totais().totalAprovado());
    }

    @Test
    @DisplayName("D-001/AMB-015: ordem da seção 8 ponta a ponta no Processador: nota antes do limite (100,01 sem nota não recebe 80,00) e id repetido antes de duplicata")
    @Tag("AMB-015")
    @Tag("D-001")
    void rn013_ordem_das_regras() {
        ResultadoGeral r = processar(
                despesa("d-004", "2026-07-06", "transporte_urbano", "100.01", false),
                despesa("x", "2026-07-07", "alimentacao", "10.00", true),
                despesa("x", "2026-07-07", "alimentacao", "10.00", true));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, codigo(r.resultados().get(0)));
        assertEquals(d("0.00"), r.resultados().get(0).valorAprovado());
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r.resultados().get(2)));
    }

    @Test
    @DisplayName("RN-006/RN-013: conflito de viagem: ambas VIAGEM_INCONSISTENTE, 0,00, limite nulo e a condição declarada de cada uma")
    @Tag("RN-006")
    void rn006_conflito_de_viagem() {
        ResultadoGeral r = processar(
                despesa("d-001", "2026-07-03", "alimentacao", "72.50", true, ",\"em_viagem\":true"),
                despesa("d-002", "2026-07-03", "alimentacao", "38.00", true));
        ResultadoDespesa a = r.resultados().get(0);
        ResultadoDespesa b = r.resultados().get(1);
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, codigo(a));
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, codigo(b));
        assertEquals(d("0.00"), a.valorAprovado());
        assertEquals(d("72.50"), a.valorRecusado());
        assertNull(a.limiteAplicado());
        assertNull(b.limiteAplicado());
        assertEquals(Boolean.TRUE, a.emViagem());
        assertEquals(Boolean.FALSE, b.emViagem());
        assertTrue(a.motivos().get(0).descricao().contains("d-001") && a.motivos().get(0).descricao().contains("d-002"));
        assertEquals(2, r.totais().recusadas());
    }

    @Test
    @DisplayName("RN-006/RN-013: em viagem, d-001 + d-002 saem com saldo de 90,00 e limite 90,00 no resultado")
    @Tag("RN-006")
    void rn006_viagem_com_limite_ampliado() {
        ResultadoGeral r = processar(
                despesa("d-001", "2026-07-03", "alimentacao", "72.50", true, ",\"em_viagem\":true"),
                despesa("d-002", "2026-07-03", "alimentacao", "38.00", true, ",\"em_viagem\":true"));
        assertEquals(d("72.50"), r.resultados().get(0).valorAprovado());
        assertEquals(d("17.50"), r.resultados().get(1).valorAprovado());
        assertEquals(d("90.00"), r.resultados().get(1).limiteAplicado());
        assertEquals(Boolean.TRUE, r.resultados().get(1).emViagem());
    }

    @Test
    @DisplayName("RN-007/RN-013: competência divergente de inicio/fim gera só o aviso e o cálculo segue com o período informado")
    @Tag("RN-007")
    void rn007_aviso_nao_impede_o_calculo() {
        String json = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\","
                + "\"fim\":\"2026-08-05\"},\"despesas\":[" + despesa("a", "2026-08-01", "alimentacao", "10.00", true) + "]}";
        ResultadoGeral r = PROCESSADOR.processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
        assertEquals(1, r.avisos().size());
        assertEquals(Codigo.COMPETENCIA_INCONSISTENTE, r.avisos().get(0).codigo());
        assertEquals(Status.APROVADA_INTEGRAL, r.resultados().get(0).status());
    }

    @Test
    @DisplayName("RN-013: arquivo com despesas de todas as categorias, válidas e inválidas, sai com um resultado por despesa e sem exceção")
    void rn013_sem_excecao_para_entradas_de_qualquer_forma() {
        ResultadoGeral[] r = new ResultadoGeral[1];
        assertDoesNotThrow(() -> r[0] = processar(
                despesa("a", "2026-07-03", "alimentacao", "10.00", true),
                despesa("b", "2026-07-03", "transporte_urbano", "10.00", true),
                despesa("c", "2026-07-03", "hospedagem", "10.00", true),
                despesa("d", "2026-07-03", "outra", "10.00", true),
                despesa("e", "2026-07-04", "alimentacao", "10.00", true, ",\"em_viagem\":true"),
                "{}", "[]", "null", "42"));
        assertEquals(9, r[0].resultados().size());
        assertEquals(List.of(Status.APROVADA_INTEGRAL, Status.APROVADA_INTEGRAL, Status.APROVADA_INTEGRAL,
                Status.RECUSADA, Status.APROVADA_INTEGRAL, Status.RECUSADA, Status.RECUSADA, Status.RECUSADA,
                Status.RECUSADA), r[0].resultados().stream().map(ResultadoDespesa::status).toList());
    }

    // ---- DT-010: textos centralizados --------------------------------------------------------

    @Test
    @DisplayName("DT-010: os textos de descrição dos motivos vivem em TextosDeMotivo; nenhum outro arquivo do núcleo monta texto de motivo")
    void dt010_textos_em_um_so_lugar() throws IOException {
        Path nucleo = Path.of("src", "main", "java", "reembolso", "nucleo");
        List<String> culpados = new ArrayList<>();
        try (Stream<Path> arquivos = Files.list(nucleo)) {
            for (Path p : arquivos.filter(a -> a.toString().endsWith(".java")).toList()) {
                if (p.getFileName().toString().equals("TextosDeMotivo.java")) {
                    continue;
                }
                String fonte = Files.readString(p, StandardCharsets.UTF_8);
                boolean prefixoDeTexto = fonte.contains("\"Despesa na posição") || fonte.contains("\"Despesas de ")
                        || fonte.contains("\"O período de");
                // Segundo argumento de Motivo/Aviso nunca é literal nem concatenação.
                boolean literalNoMotivo = Pattern.compile("new (Motivo|Aviso)\\(\\s*[^,]+,\\s*\"").matcher(fonte).find();
                // Toda variável "descricao" nasce de uma chamada a TextosDeMotivo.
                boolean descricaoMontada = Pattern.compile("String descricao\\s*=\\s*+(?!TextosDeMotivo\\.)").matcher(fonte).find();
                if (prefixoDeTexto || literalNoMotivo || descricaoMontada) {
                    culpados.add(p.getFileName().toString());
                }
            }
        }
        assertEquals(List.of(), culpados);
        assertTrue(Files.readString(nucleo.resolve("TextosDeMotivo.java"), StandardCharsets.UTF_8)
                .contains("Despesa na posição"));
    }

    @Test
    @DisplayName("DT-010: os motivos que a spec manda citar id ou posição citam: DUPLICATA cita o id preservado, id repetido cita a posição da primeira")
    void dt010_motivos_citam_o_que_a_spec_exige() {
        ResultadoGeral r = processar(
                despesa("d-006", "2026-07-09", "alimentacao", "54.90", true),
                despesa("d-007", "2026-07-09", "alimentacao", "54.90", true),
                despesa("d-006", "2026-07-10", "alimentacao", "5.00", true));
        assertTrue(r.resultados().get(1).motivos().get(0).descricao().contains("d-006"));
        assertTrue(r.resultados().get(2).motivos().get(0).descricao().contains("posição 1"));
        assertFalse(r.resultados().stream().flatMap(x -> x.motivos().stream()).anyMatch(m -> m.descricao().isBlank()));
    }
}
