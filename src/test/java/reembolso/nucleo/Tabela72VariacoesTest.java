package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.ErroDeEntrada;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-028: varredura da tabela 7.2 da spec 1.4, uma linha, um teste. Cada método {@code rnRRR_linha_NN_...}
 * corresponde à NN-ésima linha da tabela (numeradas na ordem em que aparecem na spec; no arquivo os
 * métodos ficam agrupados por assunto, então o número no nome é que identifica a linha) e o
 * {@code @DisplayName} repete o
 * rótulo do caso. Tudo passa pelo {@link Processador} (com o leitor), as mesmas três passagens da
 * CLI. Os valores esperados são os da coluna "Comportamento esperado", escritos à mão.
 */
class Tabela72VariacoesTest {

    private static final String PERIODO_JULHO =
            "{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}";

    // ---- construção das entradas -------------------------------------------------------------

    /** Uma despesa em JSON; cada campo é um texto JSON cru, para poder variar o tipo. */
    private static final class D {
        private final Map<String, String> campos = new LinkedHashMap<>();

        D(String id, String data, String categoria, String valor) {
            campos.put("id", "\"" + id + "\"");
            campos.put("data", "\"" + data + "\"");
            campos.put("categoria", "\"" + categoria + "\"");
            campos.put("descricao", "\"Almoco\"");
            campos.put("fornecedor", "\"Bistro Central\"");
            campos.put("valor", valor);
            campos.put("tem_nota_fiscal", "true");
        }

        D nota(boolean tem) {
            campos.put("tem_nota_fiscal", String.valueOf(tem));
            return this;
        }

        D com(String campo, String valorJson) {
            campos.put(campo, valorJson);
            return this;
        }

        D sem(String campo) {
            campos.remove(campo);
            return this;
        }

        D viagem() {
            return com("em_viagem", "true");
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder("{");
            campos.forEach((k, v) -> sb.append(sb.length() > 1 ? "," : "").append('"').append(k).append("\":").append(v));
            return sb.append('}').toString();
        }
    }

    private static D d(String id, String data, String categoria, String valor) {
        return new D(id, data, categoria, valor);
    }

    private static String json(String colaborador, String periodo, String despesas) {
        StringBuilder sb = new StringBuilder("{");
        if (colaborador != null) {
            sb.append("\"colaborador\":").append(colaborador).append(',');
        }
        if (periodo != null) {
            sb.append("\"periodo\":").append(periodo).append(',');
        }
        if (despesas != null) {
            sb.append("\"despesas\":").append(despesas);
        } else if (sb.charAt(sb.length() - 1) == ',') {
            sb.setLength(sb.length() - 1);
        }
        return sb.append('}').toString();
    }

    private static String lista(D... despesas) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < despesas.length; i++) {
            sb.append(i > 0 ? "," : "").append(despesas[i]);
        }
        return sb.append(']').toString();
    }

    private static ResultadoGeral executar(String json) {
        return new Processador(Politica.v3()).processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static ResultadoGeral processarGeral(D... despesas) {
        return executar(json("{\"id\":\"c-0417\"}", PERIODO_JULHO, lista(despesas)));
    }

    private static List<ResultadoDespesa> processar(D... despesas) {
        return processarGeral(despesas).resultados();
    }

    private static void rejeita(String json, String quando) {
        assertThrows(ErroDeEntrada.class, () -> executar(json), quando);
    }

    private static BigDecimal v(String valor) {
        return new BigDecimal(valor);
    }

    private static void igual(String esperado, BigDecimal real, String onde) {
        assertNotNull(real, onde);
        assertEquals(0, v(esperado).compareTo(real), onde + ": esperado " + esperado + " mas veio " + real);
    }

    private static Codigo codigo(ResultadoDespesa r) {
        assertEquals(1, r.motivos().size(), r.id());
        return r.motivos().get(0).codigo();
    }

    private static void recusada(ResultadoDespesa r, Codigo esperado, String onde) {
        assertEquals(Status.RECUSADA, r.status(), onde);
        assertEquals(esperado, codigo(r), onde);
        igual("0.00", r.valorAprovado(), onde);
    }

    private static void integral(ResultadoDespesa r, String valor, String onde) {
        assertEquals(Status.APROVADA_INTEGRAL, r.status(), onde);
        assertTrue(r.motivos().isEmpty(), onde);
        igual(valor, r.valorAprovado(), onde);
    }

    private static void parcial(ResultadoDespesa r, String aprovado, String recusado, String onde) {
        assertEquals(Status.APROVADA_PARCIAL, r.status(), onde);
        igual(aprovado, r.valorAprovado(), onde);
        igual(recusado, r.valorRecusado(), onde);
    }

    private static D d001() {
        return d("d-001", "2026-07-03", "alimentacao", "72.50").com("fornecedor", "\"Restaurante Tavola\"");
    }

    private static D d002() {
        return d("d-002", "2026-07-03", "alimentacao", "38.00").com("fornecedor", "\"Cantina do Porto\"");
    }

    private static D d006() {
        return d("d-006", "2026-07-09", "alimentacao", "54.90");
    }

    private static D d010() {
        return d("d-010", "2026-07-14", "hospedagem", "480.00").com("fornecedor", "\"Hotel Copa Sul\"");
    }

    private static D d014() {
        return d("d-014", "2026-07-31", "ALIMENTACAO", "61.00");
    }

    // ---- linhas 1 a 3: alimentação d-001 / d-002 ---------------------------------------------

    @Test
    @Tag("RN-001")
    @DisplayName("7.2 · d-001/d-002 com ordem trocada: d-002 recebe 38,00; d-001 recebe 22,00")
    void rn001_linha_01_ordem_trocada() {
        List<ResultadoDespesa> r = processar(d002(), d001());
        integral(r.get(0), "38.00", "d-002");
        parcial(r.get(1), "22.00", "50.50", "d-001");
        assertEquals("d-002", r.get(0).id());
    }

    @Test
    @Tag("RN-006")
    @DisplayName("7.2 · d-001/d-002 em viagem: d-001 recebe 72,50; d-002 recebe 17,50")
    void rn006_linha_02_em_viagem() {
        List<ResultadoDespesa> r = processar(d001().viagem(), d002().viagem());
        integral(r.get(0), "72.50", "d-001");
        parcial(r.get(1), "17.50", "20.50", "d-002");
        igual("90.00", r.get(1).limiteAplicado(), "limite");
    }

    @Test
    @Tag("RN-006")
    @DisplayName("7.2 · d-001/d-002 conflito de viagem: verdadeiro em uma, ausente na outra: ambas recusada, VIAGEM_INCONSISTENTE")
    void rn006_linha_03_conflito_de_viagem() {
        List<ResultadoDespesa> r = processar(d001().viagem(), d002());
        recusada(r.get(0), Codigo.VIAGEM_INCONSISTENTE, "d-001");
        recusada(r.get(1), Codigo.VIAGEM_INCONSISTENTE, "d-002");
        // A ordem não importa: ausente primeiro, verdadeiro depois.
        List<ResultadoDespesa> invertida = processar(d002(), d001().viagem());
        recusada(invertida.get(0), Codigo.VIAGEM_INCONSISTENTE, "d-002 primeiro");
        recusada(invertida.get(1), Codigo.VIAGEM_INCONSISTENTE, "d-001 depois");
    }

    // ---- linhas 4 a 9: viagem, hospedagem, diárias -------------------------------------------

    @Test
    @Tag("RN-006")
    @Tag("AMB-009")
    @DisplayName("7.2 · Hospedagens do mesmo dia em conflito de viagem: ambas recusada, VIAGEM_INCONSISTENTE, 0,00 cada")
    void rn006_linha_04_hospedagens_em_conflito() {
        List<ResultadoDespesa> r = processar(
                d("h-1", "2026-07-14", "hospedagem", "200.00").viagem(),
                d("h-2", "2026-07-14", "hospedagem", "210.00"));
        recusada(r.get(0), Codigo.VIAGEM_INCONSISTENTE, "h-1");
        recusada(r.get(1), Codigo.VIAGEM_INCONSISTENTE, "h-2");
        igual("0.00", r.get(0).valorAprovado(), "h-1");
        igual("0.00", r.get(1).valorAprovado(), "h-2");
    }

    @Test
    @Tag("RN-006")
    @DisplayName("7.2 · d-014 em viagem: aprovada_integral: 61,00")
    void rn006_linha_05_d014_em_viagem() {
        integral(processar(d014().viagem()).get(0), "61.00", "d-014");
    }

    @Test
    @Tag("RN-006")
    @Tag("RN-005")
    @DisplayName("7.2 · d-003/d-004 em viagem: d-003 recebe 100,00 (limite 120); d-004 continua recusada por nota")
    void rn006_linha_06_d003_d004_em_viagem() {
        List<ResultadoDespesa> r = processar(
                d("d-003", "2026-07-06", "transporte_urbano", "100.00").nota(false).viagem(),
                d("d-004", "2026-07-06", "transporte_urbano", "100.01").nota(false).viagem());
        integral(r.get(0), "100.00", "d-003");
        igual("120.00", r.get(0).limiteAplicado(), "limite d-003");
        recusada(r.get(1), Codigo.NOTA_FISCAL_AUSENTE, "d-004");
    }

    @Test
    @Tag("RN-003")
    @DisplayName("7.2 · d-010 com 2 diárias: aprovada_integral: 480,00")
    void rn003_linha_07_d010_duas_diarias() {
        ResultadoDespesa r = processar(d010().com("quantidade_diarias", "2")).get(0);
        integral(r, "480.00", "d-010");
        igual("500.00", r.limiteAplicado(), "limite");
    }

    @Test
    @Tag("RN-003")
    @Tag("RN-006")
    @DisplayName("7.2 · d-010 com 2 diárias em viagem: limite 750,00; aprovada_integral: 480,00")
    void rn003_linha_08_d010_duas_diarias_em_viagem() {
        ResultadoDespesa r = processar(d010().com("quantidade_diarias", "2").viagem()).get(0);
        integral(r, "480.00", "d-010");
        igual("750.00", r.limiteAplicado(), "limite");
    }

    @Test
    @Tag("RN-006")
    @DisplayName("7.2 · d-010 com 1 diária em viagem: limite 375,00; aprovado 375,00, recusado 105,00")
    void rn006_linha_09_d010_uma_diaria_em_viagem() {
        ResultadoDespesa r = processar(d010().viagem()).get(0);
        parcial(r, "375.00", "105.00", "d-010");
        igual("375.00", r.limiteAplicado(), "limite");
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · d-010 com quantidade inválida: quantidade_diarias = 0: recusada, DADOS_INVALIDOS")
    void rn012_linha_10_quantidade_zero() {
        recusada(processar(d010().com("quantidade_diarias", "0")).get(0), Codigo.DADOS_INVALIDOS, "d-010");
    }

    @Test
    @Tag("RN-003")
    @DisplayName("7.2 · quantidade_diarias em alimentação: quantidade_diarias = 5 em d-014: ignorada; recebe 60,00")
    void rn003_linha_11_quantidade_em_alimentacao_ignorada() {
        parcial(processar(d014().com("quantidade_diarias", "5")).get(0), "60.00", "1.00", "d-014");
    }

    // ---- linhas 12 a 13: arredondamento e nota -----------------------------------------------

    @Test
    @Tag("RN-011")
    @DisplayName("7.2 · d-011 com valor 33,335: vira 33,34")
    void rn011_linha_12_d011_33_335() {
        ResultadoDespesa r = processar(d("d-011", "2026-07-15", "alimentacao", "33.335")).get(0);
        igual("33.34", r.valorOriginal(), "valor_original");
        integral(r, "33.34", "d-011");
    }

    @Test
    @Tag("RN-005")
    @Tag("RN-011")
    @DisplayName("7.2 · Valor 100,004 / 100,005 sem nota (transporte): 100,004 vira 100,00 e não exige nota; 100,005 vira 100,01 e é recusada")
    void rn005_linha_13_100_004_e_100_005() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-06", "transporte_urbano", "100.004").nota(false),
                d("b", "2026-07-07", "transporte_urbano", "100.005").nota(false));
        igual("100.00", r.get(0).valorOriginal(), "a");
        assertTrue(r.get(0).motivos().stream().noneMatch(m -> m.codigo() == Codigo.NOTA_FISCAL_AUSENTE));
        parcial(r.get(0), "80.00", "20.00", "a");
        igual("100.01", r.get(1).valorOriginal(), "b");
        recusada(r.get(1), Codigo.NOTA_FISCAL_AUSENTE, "b");
    }

    // ---- linhas 14 a 17: duplicatas ----------------------------------------------------------

    @Test
    @Tag("RN-008")
    @DisplayName("7.2 · d-007 com fornecedor diferente: não é duplicata; recebe o saldo restante de 5,10")
    void rn008_linha_14_fornecedor_diferente() {
        List<ResultadoDespesa> r = processar(d006(), d("d-007", "2026-07-09", "alimentacao", "54.90")
                .com("fornecedor", "\"Outro Bistro\""));
        integral(r.get(0), "54.90", "d-006");
        parcial(r.get(1), "5.10", "49.80", "d-007");
    }

    @Test
    @Tag("RN-008")
    @DisplayName("7.2 · Terceira ocorrência idêntica a d-006: também recusada como DUPLICATA de d-006")
    void rn008_linha_15_terceira_ocorrencia() {
        List<ResultadoDespesa> r = processar(d006(),
                d("d-007", "2026-07-09", "alimentacao", "54.90"), d("d-015", "2026-07-09", "alimentacao", "54.90"));
        recusada(r.get(1), Codigo.DUPLICATA, "d-007");
        recusada(r.get(2), Codigo.DUPLICATA, "d-015");
        assertTrue(r.get(2).motivos().get(0).descricao().contains("d-006"));
    }

    @Test
    @Tag("RN-008")
    @Tag("RN-005")
    @DisplayName("7.2 · Duas cópias de d-004, primeira sem nota, segunda com nota: primeira NOTA_FISCAL_AUSENTE; segunda não é duplicata e recebe 80,00")
    void rn008_linha_16_copias_sem_nota_depois_com_nota() {
        List<ResultadoDespesa> r = processar(
                d("d-004", "2026-07-06", "transporte_urbano", "100.01").nota(false),
                d("d-004b", "2026-07-06", "transporte_urbano", "100.01").nota(true));
        recusada(r.get(0), Codigo.NOTA_FISCAL_AUSENTE, "primeira");
        parcial(r.get(1), "80.00", "20.01", "segunda");
    }

    @Test
    @Tag("RN-008")
    @Tag("RN-005")
    @DisplayName("7.2 · Duas cópias de d-004, primeira com nota, segunda sem nota: primeira recebe 80,00; segunda NOTA_FISCAL_AUSENTE (não DUPLICATA)")
    void rn008_linha_17_copias_com_nota_depois_sem_nota() {
        List<ResultadoDespesa> r = processar(
                d("d-004", "2026-07-06", "transporte_urbano", "100.01").nota(true),
                d("d-004b", "2026-07-06", "transporte_urbano", "100.01").nota(false));
        parcial(r.get(0), "80.00", "20.01", "primeira");
        recusada(r.get(1), Codigo.NOTA_FISCAL_AUSENTE, "segunda");
    }

    // ---- linhas 18 a 21: id repetido ---------------------------------------------------------

    @Test
    @Tag("RN-012")
    @Tag("RN-013")
    @DisplayName("7.2 · Dois itens com o mesmo id d-006 e conteúdo diferente: primeiro calculado; segundo recusada, DADOS_INVALIDOS (id repetido); duas entradas na saída")
    void rn012_linha_18_mesmo_id_conteudo_diferente() {
        List<ResultadoDespesa> r = processar(d006(), d("d-006", "2026-07-10", "alimentacao", "20.00"));
        assertEquals(2, r.size());
        integral(r.get(0), "54.90", "primeiro");
        recusada(r.get(1), Codigo.DADOS_INVALIDOS, "segundo");
        assertEquals("d-006", r.get(1).id());
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · d-007 com id d-006 (conteúdo idêntico): recusada, DADOS_INVALIDOS (id repetido), não DUPLICATA")
    void rn012_linha_19_id_repetido_com_conteudo_identico() {
        List<ResultadoDespesa> r = processar(d006(), d("d-006", "2026-07-09", "alimentacao", "54.90"));
        integral(r.get(0), "54.90", "primeiro");
        recusada(r.get(1), Codigo.DADOS_INVALIDOS, "segundo");
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · Três itens com o mesmo id: primeiro calculado; segundo e terceiro DADOS_INVALIDOS")
    void rn012_linha_20_tres_itens_mesmo_id() {
        List<ResultadoDespesa> r = processar(d006(),
                d("d-006", "2026-07-10", "alimentacao", "20.00"), d("d-006", "2026-07-11", "alimentacao", "30.00"));
        integral(r.get(0), "54.90", "primeiro");
        recusada(r.get(1), Codigo.DADOS_INVALIDOS, "segundo");
        recusada(r.get(2), Codigo.DADOS_INVALIDOS, "terceiro");
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · Primeira ocorrência do id recusada por outro motivo: d-008 (15/04) e outra d-008 em 07/07: FORA_DA_COMPETENCIA e DADOS_INVALIDOS; a recusa não libera o id")
    void rn012_linha_21_recusa_da_primeira_nao_libera_o_id() {
        List<ResultadoDespesa> r = processar(
                d("d-008", "2026-04-15", "alimentacao", "41.00"), d("d-008", "2026-07-07", "alimentacao", "20.00"));
        recusada(r.get(0), Codigo.FORA_DA_COMPETENCIA, "primeira");
        recusada(r.get(1), Codigo.DADOS_INVALIDOS, "segunda");
    }

    // ---- linhas 22 a 25: datas e categoria ---------------------------------------------------

    @Test
    @Tag("RN-007")
    @DisplayName("7.2 · Despesa em 01/07 e em 30/06 (alimentação): 01/07 é aceita; 30/06 é recusada")
    void rn007_linha_22_fronteira_inicial() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-01", "alimentacao", "10.00"), d("b", "2026-06-30", "alimentacao", "10.00"));
        integral(r.get(0), "10.00", "01/07");
        recusada(r.get(1), Codigo.FORA_DA_COMPETENCIA, "30/06");
    }

    @Test
    @Tag("RN-007")
    @DisplayName("7.2 · Despesa em 31/07 e em 01/08 (alimentação): 31/07 é aceita; 01/08 é recusada")
    void rn007_linha_23_fronteira_final() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-31", "alimentacao", "10.00"), d("b", "2026-08-01", "alimentacao", "10.00"));
        integral(r.get(0), "10.00", "31/07");
        recusada(r.get(1), Codigo.FORA_DA_COMPETENCIA, "01/08");
    }

    @Test
    @Tag("RN-009")
    @DisplayName("7.2 · Categoria Alimentacao: tratada como alimentacao")
    void rn009_linha_24_categoria_com_maiuscula() {
        ResultadoDespesa r = processar(d("a", "2026-07-07", "Alimentacao", "10.00")).get(0);
        integral(r, "10.00", "a");
        assertEquals("alimentacao", r.categoria());
    }

    @Test
    @Tag("RN-009")
    @DisplayName("7.2 · Categoria alimentação (acento): recusada, CATEGORIA_NAO_REEMBOLSAVEL")
    void rn009_linha_25_categoria_com_acento() {
        recusada(processar(d("a", "2026-07-07", "alimentação", "10.00")).get(0),
                Codigo.CATEGORIA_NAO_REEMBOLSAVEL, "a");
    }

    // ---- linhas 26 a 28: saldo, acúmulo e estorno --------------------------------------------

    @Test
    @Tag("RN-001")
    @DisplayName("7.2 · Valor 60,00 e 60,01 de alimentação (dias sem outras despesas): 60,00 integral; 60,01 aprova 60,00 e recusa 0,01")
    void rn001_linha_26_fronteira_do_teto() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-07", "alimentacao", "60.00"), d("b", "2026-07-08", "alimentacao", "60.01"));
        integral(r.get(0), "60.00", "60,00");
        parcial(r.get(1), "60.00", "0.01", "60,01");
    }

    @Test
    @Tag("RN-001")
    @DisplayName("7.2 · Dia com 20,00 e dia seguinte 100,00 (alimentação): o dia seguinte paga 60,00; sem acúmulo")
    void rn001_linha_27_sem_acumulo() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-07", "alimentacao", "20.00"), d("b", "2026-07-08", "alimentacao", "100.00"));
        integral(r.get(0), "20.00", "dia 1");
        parcial(r.get(1), "60.00", "40.00", "dia 2");
    }

    @Test
    @Tag("RN-010")
    @DisplayName("7.2 · Estorno e despesa no mesmo dia: −45,00 e 50,00 de transporte: a despesa de 50,00 recebe 50,00")
    void rn010_linha_28_estorno_e_despesa_no_mesmo_dia() {
        List<ResultadoDespesa> r = processar(
                d("e", "2026-07-11", "transporte_urbano", "-45.00").nota(false),
                d("t", "2026-07-11", "transporte_urbano", "50.00").nota(false));
        recusada(r.get(0), Codigo.VALOR_NEGATIVO, "estorno");
        integral(r.get(1), "50.00", "despesa");
    }

    // ---- linhas 29 a 31: período -------------------------------------------------------------

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · inicio posterior a fim: entrada rejeitada com erro legível; sem resultado")
    void rn012_linha_29_inicio_depois_de_fim() {
        String periodo = "{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-31\",\"fim\":\"2026-07-01\"}";
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class,
                () -> executar(json("{\"id\":\"c\"}", periodo, "[]")));
        assertFalse(e.getMessage().isBlank());
    }

    @Test
    @Tag("RN-007")
    @DisplayName("7.2 · competencia 2026-07 com fim 2026-08-05: aviso COMPETENCIA_INCONSISTENTE; segue com inicio/fim")
    void rn007_linha_30_competencia_com_fim_em_agosto() {
        String periodo = "{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-08-05\"}";
        ResultadoGeral r = executar(json("{\"id\":\"c\"}", periodo, lista(d("a", "2026-08-01", "alimentacao", "10.00"))));
        assertEquals(1, r.avisos().size());
        assertEquals(Codigo.COMPETENCIA_INCONSISTENTE, r.avisos().get(0).codigo());
        integral(r.resultados().get(0), "10.00", "01/08 dentro do período informado");
    }

    @Test
    @Tag("RN-007")
    @DisplayName("7.2 · competencia 2026-07 com período 10/07 a 20/07: sem aviso")
    void rn007_linha_31_periodo_parcial_sem_aviso() {
        String periodo = "{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-10\",\"fim\":\"2026-07-20\"}";
        ResultadoGeral r = executar(json("{\"id\":\"c\"}", periodo, lista(
                d("a", "2026-07-15", "alimentacao", "10.00"), d("b", "2026-07-25", "alimentacao", "10.00"))));
        assertTrue(r.avisos().isEmpty());
        integral(r.resultados().get(0), "10.00", "15/07");
        recusada(r.resultados().get(1), Codigo.FORA_DA_COMPETENCIA, "25/07");
    }

    // ---- linhas 32 a 36: tipos de campos -----------------------------------------------------

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · Despesa sem valor legível (ausente, null ou \"72.50\"): recusada, DADOS_INVALIDOS; valor_original nulo; aprovado e recusado 0,00; fora dos totais monetários")
    void rn012_linha_32_valor_ilegivel() {
        List<D> variantes = List.of(d006().sem("valor"), d006().com("valor", "null"), d006().com("valor", "\"72.50\""));
        for (D ruim : variantes) {
            ResultadoGeral g = processarGeral(ruim);
            ResultadoDespesa r = g.resultados().get(0);
            recusada(r, Codigo.DADOS_INVALIDOS, ruim.toString());
            assertNull(r.valorOriginal(), ruim.toString());
            igual("0.00", r.valorRecusado(), ruim.toString());
            igual("0.00", g.totais().totalAprovado(), "total_aprovado");
            igual("0.00", g.totais().totalRecusado(), "total_recusado");
        }
    }

    @Test
    @Tag("RN-006")
    @Tag("RN-012")
    @DisplayName("7.2 · em_viagem ausente, null ou texto (d-014): ausente vale falso e recebe 60,00; null ou \"true\": DADOS_INVALIDOS")
    void rn006_linha_33_em_viagem_variacoes() {
        ResultadoDespesa ausente = processar(d014()).get(0);
        parcial(ausente, "60.00", "1.00", "ausente");
        assertEquals(Boolean.FALSE, ausente.emViagem());
        recusada(processar(d014().com("em_viagem", "null")).get(0), Codigo.DADOS_INVALIDOS, "null");
        recusada(processar(d014().com("em_viagem", "\"true\"")).get(0), Codigo.DADOS_INVALIDOS, "texto");
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · descricao ou fornecedor ausente, null ou número (d-006): ausente é texto vazio e calculada normalmente; null ou número: DADOS_INVALIDOS")
    void rn012_linha_34_descricao_e_fornecedor() {
        // O resultado (seção 4.2) não expõe descricao nem fornecedor, então "ausente é texto vazio"
        // só é observável pelo efeito: a despesa é calculada normalmente, sem DADOS_INVALIDOS.
        for (String campo : List.of("descricao", "fornecedor")) {
            integral(processar(d006().sem(campo)).get(0), "54.90", campo + " ausente");
            recusada(processar(d006().com(campo, "null")).get(0), Codigo.DADOS_INVALIDOS, campo + " null");
            recusada(processar(d006().com(campo, "7")).get(0), Codigo.DADOS_INVALIDOS, campo + " número");
        }
    }

    @Test
    @Tag("RN-003")
    @Tag("RN-012")
    @DisplayName("7.2 · quantidade_diarias escrito como 2 e como 2.0 (d-010): 2 recebe 480,00; 2.0 é DADOS_INVALIDOS")
    void rn003_linha_35_quantidade_inteira_e_decimal() {
        integral(processar(d010().com("quantidade_diarias", "2")).get(0), "480.00", "2");
        recusada(processar(d010().com("quantidade_diarias", "2.0")).get(0), Codigo.DADOS_INVALIDOS, "2.0");
    }

    @Test
    @Tag("RN-003")
    @DisplayName("7.2 · quantidade_diarias 2.0 ou null em alimentação (d-014): ignorado; recebe 60,00")
    void rn003_linha_36_quantidade_ignorada_em_alimentacao() {
        parcial(processar(d014().com("quantidade_diarias", "2.0")).get(0), "60.00", "1.00", "2.0");
        parcial(processar(d014().com("quantidade_diarias", "null")).get(0), "60.00", "1.00", "null");
    }

    // ---- linhas 37 a 39, 43 a 44, 50: o arquivo inteiro --------------------------------------

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · Chave repetida no mesmo objeto (dois valor na mesma despesa, com o mesmo valor): entrada rejeitada; sem resultado")
    void rn012_linha_37_chave_repetida() {
        String despesa = "{\"id\":\"a\",\"data\":\"2026-07-07\",\"categoria\":\"alimentacao\",\"valor\":10.00,\"valor\":10.00,"
                + "\"tem_nota_fiscal\":true}";
        rejeita(json("{\"id\":\"c\"}", PERIODO_JULHO, "[" + despesa + "]"), "dois valor");
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · competencia inválida (ausente, 2026-13, 2026-7 ou número): entrada rejeitada; sem resultado")
    void rn012_linha_38_competencia_invalida() {
        String resto = "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"";
        for (String competencia : List.of("", "\"competencia\":\"2026-13\",", "\"competencia\":\"2026-7\",",
                "\"competencia\":202607,")) {
            rejeita(json("{\"id\":\"c\"}", "{" + competencia + resto + "}", "[]"), "competencia: " + competencia);
        }
    }

    @Test
    @Tag("RN-007")
    @Tag("RN-012")
    @DisplayName("7.2 · inicio igual a fim (15/07 a 15/07): entrada válida; só despesas de 15/07 são aceitas")
    void rn007_linha_39_inicio_igual_a_fim() {
        String periodo = "{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-15\",\"fim\":\"2026-07-15\"}";
        ResultadoGeral r = executar(json("{\"id\":\"c\"}", periodo, lista(
                d("a", "2026-07-15", "alimentacao", "10.00"), d("b", "2026-07-14", "alimentacao", "10.00"),
                d("c", "2026-07-16", "alimentacao", "10.00"))));
        assertTrue(r.avisos().isEmpty());
        integral(r.resultados().get(0), "10.00", "15/07");
        recusada(r.resultados().get(1), Codigo.FORA_DA_COMPETENCIA, "14/07");
        recusada(r.resultados().get(2), Codigo.FORA_DA_COMPETENCIA, "16/07");
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · Estrutura de colaborador e periodo inválida (ausente, null, texto ou lista): entrada rejeitada; sem resultado")
    void rn012_linha_43_estrutura_invalida() {
        for (String ruim : new String[] {null, "null", "\"texto\"", "[]"}) {
            rejeita(json(ruim, PERIODO_JULHO, "[]"), "colaborador: " + ruim);
            rejeita(json("{\"id\":\"c\"}", ruim, "[]"), "periodo: " + ruim);
        }
    }

    @Test
    @Tag("RN-012")
    @DisplayName("7.2 · colaborador.id inválido (ausente, null ou número 417): entrada rejeitada; sem resultado")
    void rn012_linha_44_colaborador_id_invalido() {
        for (String colaborador : List.of("{}", "{\"id\":null}", "{\"id\":417}")) {
            rejeita(json(colaborador, PERIODO_JULHO, "[]"), colaborador);
        }
    }

    @Test
    @Tag("RN-012")
    @Tag("AMB-022")
    @DisplayName("7.2 · Número bem formado grande contra número mal formado: 1E999999999 só recusa a despesa; 1E, 01 ou 1. rejeitam a entrada")
    void rn012_linha_50_bem_formado_contra_mal_formado() {
        ResultadoGeral g = processarGeral(d006().com("valor", "1E999999999"));
        recusada(g.resultados().get(0), Codigo.DADOS_INVALIDOS, "1E999999999");
        for (String malFormado : List.of("1E", "01", "1.")) {
            D despesa = d006().com("valor", malFormado);
            rejeita(json("{\"id\":\"c\"}", PERIODO_JULHO, lista(despesa)), "valor " + malFormado);
        }
    }

    // ---- linhas 40 a 42: arredondamento e lista vazia ----------------------------------------

    @Test
    @Tag("RN-011")
    @Tag("RN-010")
    @DisplayName("7.2 · Estorno com empate de arredondamento (−0,005): vira −0,01; recusada, VALOR_NEGATIVO; total_estornos_ignorados = −0,01")
    void rn011_linha_40_estorno_com_empate() {
        ResultadoGeral g = processarGeral(d("e", "2026-07-11", "transporte_urbano", "-0.005").nota(false));
        ResultadoDespesa r = g.resultados().get(0);
        recusada(r, Codigo.VALOR_NEGATIVO, "e");
        igual("-0.01", r.valorOriginal(), "valor_original");
        igual("-0.01", g.totais().totalEstornosIgnorados(), "total_estornos_ignorados");
    }

    @Test
    @Tag("RN-011")
    @Tag("RN-012")
    @DisplayName("7.2 · Valor que arredonda para zero (0,004 ou −0,004): vira 0,00; recusada, DADOS_INVALIDOS")
    void rn011_linha_41_valor_que_arredonda_para_zero() {
        for (String valor : List.of("0.004", "-0.004")) {
            ResultadoGeral g = processarGeral(d("z", "2026-07-07", "alimentacao", valor));
            ResultadoDespesa r = g.resultados().get(0);
            recusada(r, Codigo.DADOS_INVALIDOS, valor);
            igual("0.00", r.valorOriginal(), "valor_original de " + valor);
            igual("0.00", g.totais().totalEstornosIgnorados(), "estornos de " + valor);
        }
    }

    @Test
    @Tag("RN-012")
    @Tag("RN-013")
    @DisplayName("7.2 · Lista despesas vazia: resultados vazia; contagens 0; totais 0,00")
    void rn012_linha_42_lista_vazia() {
        ResultadoGeral g = executar(json("{\"id\":\"c\"}", PERIODO_JULHO, "[]"));
        assertTrue(g.resultados().isEmpty());
        Totais t = g.totais();
        assertEquals(0, t.quantidadeDespesas());
        assertEquals(0, t.aprovadasIntegralmente() + t.aprovadasParcialmente() + t.recusadas());
        igual("0.00", t.totalAprovado(), "total_aprovado");
        igual("0.00", t.totalRecusado(), "total_recusado");
        igual("0.00", t.totalEstornosIgnorados(), "total_estornos_ignorados");
    }

    // ---- linhas 45 a 49: números de tamanho extremo (D-003, AMB-022) -------------------------

    private static void extremoRecusado(String valor, String onde) {
        ResultadoGeral g = processarGeral(d("x", "2026-07-07", "alimentacao", valor), d006());
        ResultadoDespesa r = g.resultados().get(0);
        recusada(r, Codigo.DADOS_INVALIDOS, onde);
        assertNull(r.valorOriginal(), onde);
        igual("0.00", r.valorRecusado(), onde);
        integral(g.resultados().get(1), "54.90", onde + ": d-006");
        igual("54.90", g.totais().totalAprovado(), onde);
        igual("0.00", g.totais().totalRecusado(), onde);
        igual("0.00", g.totais().totalEstornosIgnorados(), onde);
    }

    @Test
    @Tag("RN-012")
    @Tag("AMB-022")
    @Tag("D-003")
    @DisplayName("7.2 · valor de expoente extremo (1E999999999, -1E999999999, 1E-999999999, 1E-2147483648): recusada, DADOS_INVALIDOS; valor_original nulo; fora dos totais e dos estornos; arquivo aceito")
    void rn012_linha_45_expoente_extremo() {
        for (String valor : List.of("1E999999999", "-1E999999999", "1E-999999999", "1E-2147483648")) {
            extremoRecusado(valor, valor);
        }
    }

    @Test
    @Tag("RN-012")
    @Tag("RN-011")
    @Tag("AMB-022")
    @Tag("D-003")
    @DisplayName("7.2 · valor exatamente nos limites (inteiro de 1.000 dígitos; 1E999; 0.001E1000; 1E-1000): aceitos como números comuns; 1E-1000 arredonda para 0,00: recusada, DADOS_INVALIDOS, valor_original 0,00")
    void rn012_linha_46_valor_exatamente_nos_limites() {
        String mil = "1" + "0".repeat(999);
        for (String valor : List.of(mil, "1E999", "0.001E1000")) {
            ResultadoDespesa r = processar(d("x", "2026-07-07", "alimentacao", valor)).get(0);
            assertNotNull(r.valorOriginal(), valor);
            assertTrue(r.valorOriginal().signum() > 0, valor);
            assertTrue(r.motivos().stream().noneMatch(m -> m.codigo() == Codigo.DADOS_INVALIDOS), valor);
            // Aceito como número comum: valor_original é o próprio número da entrada com duas casas
            // (esperado escrito a partir do texto da entrada, não do resultado); aprova o teto de
            // 60,00 e recusa o resto.
            BigDecimal original = new BigDecimal(valor).setScale(2, java.math.RoundingMode.HALF_UP);
            igual(original.toPlainString(), r.valorOriginal(), "valor_original de " + valor);
            parcial(r, "60.00", original.subtract(v("60.00")).toPlainString(), valor);
        }
        ResultadoDespesa r = processar(d("x", "2026-07-07", "alimentacao", "1E-1000")).get(0);
        recusada(r, Codigo.DADOS_INVALIDOS, "1E-1000");
        igual("0.00", r.valorOriginal(), "valor_original de 1E-1000");
    }

    @Test
    @Tag("RN-012")
    @Tag("AMB-022")
    @Tag("D-003")
    @DisplayName("7.2 · valor imediatamente além dos limites (inteiro de 1.001 dígitos; 1E1000; 1E1001; 1E-1001; coeficiente de 1.001 dígitos): recusada, DADOS_INVALIDOS; valor_original nulo")
    void rn012_linha_47_valor_alem_dos_limites() {
        String milEUm = "1" + "0".repeat(1000);
        String coeficiente = "1" + "0".repeat(1000) + "E0";
        for (String valor : List.of(milEUm, "1E1000", "1E1001", "1E-1001", coeficiente)) {
            ResultadoDespesa r = processar(d("x", "2026-07-07", "alimentacao", valor)).get(0);
            recusada(r, Codigo.DADOS_INVALIDOS, valor.length() > 20 ? valor.substring(0, 20) + "..." : valor);
            assertNull(r.valorOriginal(), valor);
        }
    }

    @Test
    @Tag("RN-012")
    @Tag("AMB-022")
    @Tag("D-003")
    @DisplayName("7.2 · Despesa de tamanho extremo e despesa válida no mesmo arquivo (1E999999999 e d-006): a primeira DADOS_INVALIDOS; d-006 calculada (54,90); total_aprovado 54,90; recusadas 1")
    void rn012_linha_48_extremo_e_valida_no_mesmo_arquivo() {
        ResultadoGeral g = processarGeral(d("x", "2026-07-07", "alimentacao", "1E999999999"), d006());
        recusada(g.resultados().get(0), Codigo.DADOS_INVALIDOS, "extremo");
        integral(g.resultados().get(1), "54.90", "d-006");
        igual("54.90", g.totais().totalAprovado(), "total_aprovado");
        assertEquals(1, g.totais().recusadas());
        assertEquals(1, g.totais().aprovadasIntegralmente());
    }

    @Test
    @Tag("RN-003")
    @Tag("RN-012")
    @Tag("AMB-022")
    @DisplayName("7.2 · quantidade_diarias de tamanho extremo (1E1001): hospedagem: DADOS_INVALIDOS; alimentação: ignorado")
    void rn003_linha_49_quantidade_extrema() {
        recusada(processar(d010().com("quantidade_diarias", "1E1001")).get(0), Codigo.DADOS_INVALIDOS, "hospedagem");
        parcial(processar(d014().com("quantidade_diarias", "1E1001")).get(0), "60.00", "1.00", "alimentação");
    }
}
