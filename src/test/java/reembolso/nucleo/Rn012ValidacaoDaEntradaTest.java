package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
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

    // ---- T-009: campos e tipos da despesa (passo 1a) -------------------------------------------

    private static Despesa valida(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Valida.class, r).despesa();
    }

    private static Motivo invalida(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Invalida.class, r).motivo();
    }

    private static void rejeitaCampo(DespesaBruta d, String campo) {
        Motivo m = invalida(ValidacaoDeCampos.validar(d));
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("'" + campo + "'"), m.descricao());
        assertTrue(m.descricao().contains("posição " + d.posicao()), m.descricao());
    }

    @Test
    @Tag("AMB-021")
    @Tag("PD-2")
    @DisplayName("RN-012: descricao, fornecedor e em_viagem ausentes usam o padrão e a despesa é válida")
    void rn012_opcionais_ausentes_usam_o_padrao() {
        Despesa d = valida(ValidacaoDeCampos.validar(umaDespesa().build()));
        assertEquals("", d.descricao());
        assertEquals("", d.fornecedor());
        assertEquals(false, d.emViagem());
        assertEquals(java.math.BigInteger.ONE, d.quantidadeDiarias());
    }

    @Test
    @Tag("AMB-021")
    @Tag("PD-2")
    @DisplayName("RN-012: opcionais presentes e do tipo certo são lidos")
    void rn012_opcionais_presentes_sao_lidos() {
        Despesa d = valida(ValidacaoDeCampos.validar(umaDespesa().descricao(texto("Almoço"))
                .fornecedor(texto("Bistro")).emViagem(bool(true)).build()));
        assertEquals("Almoço", d.descricao());
        assertEquals("Bistro", d.fornecedor());
        assertEquals(true, d.emViagem());
        assertEquals("", valida(ValidacaoDeCampos.validar(umaDespesa().descricao(texto("")).build())).descricao());
    }

    static Stream<Arguments> naoTexto() {
        return Stream.of(
                Arguments.of("null", Bruto.NULO),
                Arguments.of("número", numero("123")),
                Arguments.of("booleano", bool(true)),
                Arguments.of("objeto ou lista", Bruto.OUTRO));
    }

    @ParameterizedTest(name = "descricao {0} → DADOS_INVALIDOS")
    @DisplayName("RN-012: descricao presente e que não é texto (inclusive null) invalida a despesa")
    @MethodSource("naoTexto")
    @Tag("AMB-021")
    @Tag("PD-2")
    void rn012_descricao_invalida(String rotulo, Bruto valor) {
        rejeitaCampo(umaDespesa().descricao(valor).build(), "descricao");
    }

    @ParameterizedTest(name = "fornecedor {0} → DADOS_INVALIDOS")
    @DisplayName("RN-012: fornecedor presente e que não é texto (inclusive null) invalida a despesa")
    @MethodSource("naoTexto")
    @Tag("AMB-021")
    @Tag("PD-2")
    void rn012_fornecedor_invalido(String rotulo, Bruto valor) {
        rejeitaCampo(umaDespesa().fornecedor(valor).build(), "fornecedor");
    }

    static Stream<Arguments> naoBooleano() {
        return Stream.of(
                Arguments.of("null", Bruto.NULO),
                Arguments.of("\"true\" (texto)", texto("true")),
                Arguments.of("número", numero("1")),
                Arguments.of("objeto ou lista", Bruto.OUTRO));
    }

    @ParameterizedTest(name = "em_viagem {0} → DADOS_INVALIDOS")
    @DisplayName("RN-012: em_viagem presente e que não é verdadeiro/falso (inclusive null e \"true\") invalida")
    @MethodSource("naoBooleano")
    @Tag("AMB-021")
    @Tag("PD-2")
    void rn012_em_viagem_invalido(String rotulo, Bruto valor) {
        rejeitaCampo(umaDespesa().emViagem(valor).build(), "em_viagem");
    }

    @Test
    @DisplayName("RN-012: item da lista que não é objeto vira despesa inválida, mantendo a posição")
    void rn012_item_que_nao_e_objeto_e_invalido_na_posicao() {
        for (int posicao : new int[] {1, 2, 5}) {
            Motivo m = invalida(ValidacaoDeCampos.validar(DespesaBruta.semCampos(posicao)));
            assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
            assertTrue(m.descricao().contains("posição " + posicao), m.descricao());
        }
    }

    @Test
    @DisplayName("RN-012: item que é número, texto, null ou lista (lido do JSON) mantém sua posição")
    void rn012_itens_nao_objeto_lidos_do_json() {
        List<DespesaBruta> itens = doJson("""
                {"colaborador":{"id":"c-1"},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[5,"d-002",null,[1]]}""").despesas().orElseThrow();
        assertEquals(4, itens.size());
        for (DespesaBruta item : itens) {
            Motivo m = invalida(ValidacaoDeCampos.validar(item));
            assertTrue(m.descricao().contains("posição " + item.posicao()), m.descricao());
        }
        assertEquals(List.of(1, 2, 3, 4), itens.stream().map(DespesaBruta::posicao).toList());
    }

    static Stream<Arguments> obrigatoriosInvalidos() {
        List<Arguments> casos = new java.util.ArrayList<>();
        Bruto[] valoresRuins = {Bruto.AUSENTE, Bruto.NULO, Bruto.OUTRO};
        for (String campo : new String[] {"id", "data", "categoria", "valor", "tem_nota_fiscal"}) {
            for (Bruto ruim : valoresRuins) {
                casos.add(Arguments.of(campo, ruim));
            }
        }
        // tipos trocados, específicos de cada campo
        casos.add(Arguments.of("id", numero("1")));
        casos.add(Arguments.of("id", bool(true)));
        casos.add(Arguments.of("data", numero("20260703")));
        casos.add(Arguments.of("categoria", numero("1")));
        casos.add(Arguments.of("categoria", bool(true)));
        casos.add(Arguments.of("valor", texto("72.50")));
        casos.add(Arguments.of("valor", bool(true)));
        casos.add(Arguments.of("tem_nota_fiscal", texto("true")));
        casos.add(Arguments.of("tem_nota_fiscal", numero("1")));
        return casos.stream();
    }

    @ParameterizedTest(name = "{0} = {1} → DADOS_INVALIDOS")
    @DisplayName("RN-012: obrigatório ausente, null ou de tipo errado invalida a despesa")
    @MethodSource("obrigatoriosInvalidos")
    void rn012_obrigatorio_invalido(String campo, Bruto valor) {
        DespesaBrutaDeTeste d = umaDespesa();
        switch (campo) {
            case "id" -> d.id(valor);
            case "data" -> d.data(valor);
            case "categoria" -> d.categoria(valor);
            case "valor" -> d.valor(valor);
            case "tem_nota_fiscal" -> d.temNotaFiscal(valor);
            default -> throw new IllegalArgumentException(campo);
        }
        rejeitaCampo(d.build(), campo);
    }

    @ParameterizedTest(name = "data \"{0}\" → DADOS_INVALIDOS")
    @DisplayName("RN-012: data que não é uma data AAAA-MM-DD válida invalida a despesa")
    @ValueSource(strings = {"2026-02-30", "2026-02-29", "2026-13-01", "2026-07-32", "03/07/2026",
        "2026-7-3", "2026-07", "", "ontem", " 2026-07-03", "2026-07-03 "})
    void rn012_data_invalida(String data) {
        rejeitaCampo(umaDespesa().data(texto(data)).build(), "data");
    }

    @Test
    @DisplayName("RN-012: data válida, inclusive 29/02 de ano bissexto e datas fora do período (a competência é do passo 2)")
    void rn012_data_valida_nao_depende_do_periodo() {
        assertEquals(java.time.LocalDate.of(2024, 2, 29),
                valida(ValidacaoDeCampos.validar(umaDespesa().data(texto("2024-02-29")).build())).data());
        assertEquals(java.time.LocalDate.of(2026, 4, 15),
                valida(ValidacaoDeCampos.validar(umaDespesa().data(texto("2026-04-15")).build())).data());
    }

    @Test
    @Tag("RN-009")
    @DisplayName("RN-009 (normalização): a categoria é normalizada por caixa; categoria fora da política passa no passo 1a")
    void rn012_categoria_normalizada_e_nao_filtrada_aqui() {
        assertEquals("alimentacao", valida(ValidacaoDeCampos.validar(umaDespesa().categoria("ALIMENTACAO").build())).categoria());
        assertEquals("transporte_urbano", valida(ValidacaoDeCampos.validar(umaDespesa().categoria("Transporte_Urbano").build())).categoria());
        // a recusa da categoria desconhecida é do passo 2 (T-014), não deste
        assertEquals("coworking", valida(ValidacaoDeCampos.validar(umaDespesa().categoria("coworking").build())).categoria());
        assertEquals("alimentação", valida(ValidacaoDeCampos.validar(umaDespesa().categoria("alimentação").build())).categoria());
    }

    @Test
    @DisplayName("Locale.ROOT: a normalização da categoria não depende do idioma do computador (I turco)")
    void rn012_normalizacao_independe_do_locale() {
        java.util.Locale original = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr-TR"));
            assertEquals("alimentacao",
                    valida(ValidacaoDeCampos.validar(umaDespesa().categoria("ALIMENTACAO").build())).categoria());
            assertEquals("hospedagem",
                    valida(ValidacaoDeCampos.validar(umaDespesa().categoria("HOSPEDAGEM").build())).categoria());
        } finally {
            java.util.Locale.setDefault(original);
        }
    }

    @Test
    @DisplayName("Passo 1a só confere campos e tipos: valor zero ou negativo é número válido aqui (decisões das T-011 e T-012)")
    void rn012_passo_1a_nao_decide_valor_zero_nem_estorno() {
        assertEquals(0, new BigDecimal("-45.00").compareTo(
                valida(ValidacaoDeCampos.validar(umaDespesa().valor(numero("-45.00")).build())).valor()));
        assertEquals(0, BigDecimal.ZERO.compareTo(
                valida(ValidacaoDeCampos.validar(umaDespesa().valor(numero("0")).build())).valor()));
    }

    @Test
    @DisplayName("Despesa inválida não lança exceção, qualquer que seja o tipo de qualquer campo")
    void rn012_despesa_invalida_nunca_lanca_excecao() {
        Bruto[] amostras = {Bruto.AUSENTE, Bruto.NULO, texto(""), texto("x"), numero("0"), numero("-1.5"),
            numero("2.0"), bool(true), bool(false), Bruto.OUTRO};
        for (Bruto amostra : amostras) {
            for (int campo = 0; campo < 9; campo++) {
                DespesaBrutaDeTeste d = umaDespesa();
                switch (campo) {
                    case 0 -> d.id(amostra);
                    case 1 -> d.data(amostra);
                    case 2 -> d.categoria(amostra);
                    case 3 -> d.descricao(amostra);
                    case 4 -> d.fornecedor(amostra);
                    case 5 -> d.valor(amostra);
                    case 6 -> d.temNotaFiscal(amostra);
                    case 7 -> d.emViagem(amostra);
                    default -> d.quantidadeDiarias(amostra).categoria("hospedagem");
                }
                assertDoesNotThrow(() -> ValidacaoDeCampos.validar(d.build()));
            }
        }
    }

    @Test
    @Tag("AMB-021")
    @DisplayName("Exemplo oficial: as 14 despesas têm campos e tipos válidos, com os opcionais no padrão")
    void rn012_as_14_despesas_do_exemplo_oficial_passam_no_passo_1a() {
        EntradaBruta bruta = LeitorDeEntrada.ler(java.nio.file.Path.of("exemplos", "despesas-exemplo.json"));
        List<DespesaBruta> brutas = bruta.despesas().orElseThrow();
        assertEquals(14, brutas.size());
        for (DespesaBruta b : brutas) {
            Despesa d = valida(ValidacaoDeCampos.validar(b));
            assertEquals(false, d.emViagem());
            assertEquals(java.math.BigInteger.ONE, d.quantidadeDiarias());
            assertEquals(b.posicao(), d.posicao());
        }
        Despesa d014 = valida(ValidacaoDeCampos.validar(brutas.get(13)));
        assertEquals("d-014", d014.id());
        assertEquals("alimentacao", d014.categoria());
        assertEquals(java.time.LocalDate.of(2026, 7, 31), d014.data());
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

    // ---- T-010: parte "id" (passo 1b, id repetido) ---------------------------------------------
    // A integração com o cálculo (saída, saldo, ordem) é conferida quando a passagem A for
    // consolidada (T-017) e na T-022; aqui vale o contrato do registro de ids.

    private static DespesaBruta comId(int posicao, String id) {
        return umaDespesa().posicao(posicao).id(texto(id)).build();
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: id inédito não é recusado")
    void rn012_id_inedito_passa() {
        RegistroDeIds registro = new RegistroDeIds();
        assertTrue(registro.registrar(comId(1, "d-001")).isEmpty());
        assertTrue(registro.registrar(comId(2, "d-002")).isEmpty());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: d-006 repetido com conteúdo diferente → segunda DADOS_INVALIDOS citando a posição da primeira")
    void rn012_id_repetido_segunda_ocorrencia_e_dados_invalidos() {
        RegistroDeIds registro = new RegistroDeIds();
        DespesaBruta primeira = umaDespesa().posicao(1).id(texto("d-006")).build();
        DespesaBruta segunda = umaDespesa().posicao(2).id(texto("d-006"))
                .categoria("transporte_urbano").valor(numero("10.00")).build();
        assertTrue(registro.registrar(primeira).isEmpty());
        Motivo m = registro.registrar(segunda).orElseThrow();
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("posição 2"), m.descricao());
        assertTrue(m.descricao().contains("posição 1"), m.descricao());
        assertTrue(m.descricao().contains("d-006"), m.descricao());
    }

    @Test
    @Tag("AMB-018")
    @Tag("D-001")
    @DisplayName("RN-012/D-001: conteúdo idêntico → DADOS_INVALIDOS e nunca DUPLICATA")
    void rn012_id_repetido_conteudo_identico_nao_e_duplicata() {
        RegistroDeIds registro = new RegistroDeIds();
        registro.registrar(comId(1, "d-006"));
        Motivo m = registro.registrar(comId(2, "d-006")).orElseThrow();
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: três ocorrências → segunda e terceira recusadas, ambas citando a posição da primeira")
    void rn012_id_repetido_tres_ocorrencias() {
        RegistroDeIds registro = new RegistroDeIds();
        assertTrue(registro.registrar(comId(1, "d-006")).isEmpty());
        Motivo segunda = registro.registrar(comId(2, "d-006")).orElseThrow();
        Motivo terceira = registro.registrar(comId(3, "d-006")).orElseThrow();
        assertTrue(segunda.descricao().contains("posição 1"), segunda.descricao());
        assertTrue(terceira.descricao().contains("posição 3"), terceira.descricao());
        assertTrue(terceira.descricao().contains("posição 1"),
                "cita a primeira, não a segunda: " + terceira.descricao());
        assertEquals(Codigo.DADOS_INVALIDOS, terceira.codigo());
    }

    @Test
    @Tag("AMB-018")
    @Tag("D-001")
    @DisplayName("RN-012 (d-008, nível do registro): o registro não olha a data; a primeira reserva o id")
    void rn012_id_repetido_primeira_recusada_por_outro_motivo_continua_reservando() {
        // O cenário completo (FORA_DA_COMPETENCIA na primeira, aprovado 0,00 na segunda) só
        // existe com a passagem A integrada (T-013, T-017, T-022).
        RegistroDeIds registro = new RegistroDeIds();
        DespesaBruta primeira = umaDespesa().posicao(1).id(texto("d-008"))
                .data(texto("2026-04-15")).build();
        DespesaBruta segunda = umaDespesa().posicao(2).id(texto("d-008"))
                .data(texto("2026-07-07")).build();
        assertTrue(registro.registrar(primeira).isEmpty());
        assertEquals(Codigo.DADOS_INVALIDOS, registro.registrar(segunda).orElseThrow().codigo());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: a primeira com outro campo inválido também reserva o id")
    void rn012_id_repetido_primeira_com_campo_invalido_reserva() {
        RegistroDeIds registro = new RegistroDeIds();
        DespesaBruta primeira = umaDespesa().posicao(1).id(texto("d-020")).valor(Bruto.NULO).build();
        assertTrue(registro.registrar(primeira).isEmpty());
        assertTrue(registro.registrar(comId(2, "d-020")).isPresent());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: id ausente, null ou que não é texto não reserva nada e não vira repetido")
    void rn012_id_que_nao_e_texto_nao_reserva() {
        RegistroDeIds registro = new RegistroDeIds();
        for (Bruto id : List.of(Bruto.AUSENTE, Bruto.NULO, Bruto.OUTRO, numero("1"), bool(true))) {
            assertTrue(registro.registrar(umaDespesa().posicao(1).id(id).build()).isEmpty());
            assertTrue(registro.registrar(umaDespesa().posicao(2).id(id).build()).isEmpty());
        }
    }

    @Tag("AMB-018")
    @ParameterizedTest(name = "ids {0} são distintos")
    @DisplayName("RN-012: a comparação é exata (caixa e espaços contam); a spec não normaliza o id")
    @ValueSource(strings = {"D-001|d-001", "d-001 |d-001", " d-001|d-001", "d-001|d-0010"})
    void rn012_id_comparacao_exata(String par) {
        String[] ids = par.split("\\|", -1);
        RegistroDeIds registro = new RegistroDeIds();
        assertTrue(registro.registrar(comId(1, ids[0])).isEmpty());
        assertTrue(registro.registrar(comId(2, ids[1])).isEmpty());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: id vazio repetido também é recusado (id é texto qualquer)")
    void rn012_id_vazio_repetido() {
        RegistroDeIds registro = new RegistroDeIds();
        assertTrue(registro.registrar(comId(1, "")).isEmpty());
        assertTrue(registro.registrar(comId(2, "")).isPresent());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("RN-012: de ponta a ponta com o leitor real, o item repetido do JSON é detectado pela posição")
    void rn012_id_repetido_lido_do_json() {
        String item = "{\"id\":\"%s\",\"data\":\"2026-07-10\",\"categoria\":\"alimentacao\","
                + "\"valor\":10.00,\"tem_nota_fiscal\":false}";
        String json = "{\"despesas\":[" + item.formatted("d-006") + "," + item.formatted("d-007") + ","
                + item.formatted("d-006") + "]}";
        List<DespesaBruta> itens = LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8))
                .despesas().orElseThrow();
        RegistroDeIds registro = new RegistroDeIds();
        List<Optional<Motivo>> motivos = itens.stream().map(registro::registrar).toList();
        assertTrue(motivos.get(0).isEmpty());
        assertTrue(motivos.get(1).isEmpty());
        Motivo m = motivos.get(2).orElseThrow();
        assertTrue(m.descricao().contains("posição 3") && m.descricao().contains("posição 1"), m.descricao());
    }

    // ---- T-011: parte "valor" (passos 1a e 1c; AMB-020, AMB-022, D-003) -------------------------

    private static ResultadoDaValidacao passos1aE1c(DespesaBruta bruta) {
        ResultadoDaValidacao campos = ValidacaoDeCampos.validar(bruta);
        return campos instanceof ResultadoDaValidacao.Valida v ? ValidacaoDoValor.validar(v.despesa()) : campos;
    }

    private static DespesaBruta despesaComValorDoJson(String valorEscrito) {
        String json = "{\"despesas\":[{\"id\":\"d-001\",\"data\":\"2026-07-03\",\"categoria\":\"alimentacao\","
                + "\"valor\":" + valorEscrito + ",\"tem_nota_fiscal\":true}]}";
        return LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)).despesas().orElseThrow().get(0);
    }

    private static void assertValores(ValoresDeRecusa v, String original, String aprovado, String recusado) {
        if (original == null) {
            assertEquals(null, v.valorOriginal());
        } else {
            assertEquals(0, new BigDecimal(original).compareTo(v.valorOriginal()), "original " + v.valorOriginal());
            assertEquals(2, v.valorOriginal().scale());
        }
        assertEquals(0, new BigDecimal(aprovado).compareTo(v.valorAprovado()), "aprovado " + v.valorAprovado());
        assertEquals(0, new BigDecimal(recusado).compareTo(v.valorRecusado()), "recusado " + v.valorRecusado());
        assertEquals(2, v.valorAprovado().scale());
        assertEquals(2, v.valorRecusado().scale());
    }

    static Stream<Arguments> valoresNaoLidos() {
        return Stream.of(
                Arguments.of("ausente", Bruto.AUSENTE),
                Arguments.of("null", Bruto.NULO),
                Arguments.of("\"72.50\" (texto)", texto("72.50")),
                Arguments.of("true", bool(true)),
                Arguments.of("objeto ou lista", Bruto.OUTRO),
                Arguments.of("número de tamanho extremo", Bruto.NUMERO_EXTREMO));
    }

    @ParameterizedTest(name = "valor {0} → DADOS_INVALIDOS, valor_original nulo, 0,00 e 0,00")
    @DisplayName("RN-012/AMB-020: valor não lido recusa a despesa com valor_original nulo, aprovado e recusado 0,00")
    @MethodSource("valoresNaoLidos")
    @Tag("AMB-020")
    @Tag("AMB-022")
    void rn012_valor_nao_lido(String rotulo, Bruto valor) {
        DespesaBruta bruta = umaDespesa().valor(valor).build();
        Motivo m = assertInstanceOf(ResultadoDaValidacao.Invalida.class, ValidacaoDeCampos.validar(bruta)).motivo();
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("'valor'"), m.descricao());
        assertValores(ValoresDeRecusa.de(valor), null, "0.00", "0.00");
    }

    @ParameterizedTest(name = "valor {0} → original {1}, aprovado 0,00, recusado {2}")
    @DisplayName("RN-012/RN-011: despesa inválida com valor lido: original arredondado; recusado é o original só se positivo")
    @CsvSource({
        "72.50, 72.50, 72.50",
        "33.333, 33.33, 33.33",
        "33.335, 33.34, 33.34",
        "0.005, 0.01, 0.01",
        "0.00, 0.00, 0.00",
        "0.004, 0.00, 0.00",
        "-0.004, 0.00, 0.00",
        "-45.00, -45.00, 0.00",
        "-0.005, -0.01, 0.00"
    })
    @Tag("AMB-020")
    @Tag("RN-011")
    void rn012_despesa_invalida_com_valor_lido(String escrito, String original, String recusado) {
        assertValores(ValoresDeRecusa.de(DespesaBrutaDeTeste.numero(escrito)), original, "0.00", recusado);
    }

    @ParameterizedTest(name = "JSON com valor {0} → DADOS_INVALIDOS, valor_original nulo")
    @DisplayName("AMB-022/D-003: números de expoente extremo lidos do JSON invalidam só a despesa, sem exceção")
    @ValueSource(strings = {"1E999999999", "-1E999999999", "1E-999999999", "1E-2147483648"})
    @Tag("AMB-022")
    void rn012_expoente_extremo_do_json(String escrito) {
        DespesaBruta bruta = despesaComValorDoJson(escrito);
        assertEquals(Bruto.NUMERO_EXTREMO, bruta.valor());
        Motivo m = assertInstanceOf(ResultadoDaValidacao.Invalida.class, passos1aE1c(bruta)).motivo();
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("tamanho extremo"), m.descricao());
        assertValores(ValoresDeRecusa.de(bruta.valor()), null, "0.00", "0.00");
    }

    @ParameterizedTest(name = "JSON com valor {0} → imediatamente além do limite")
    @DisplayName("AMB-022/D-003: imediatamente além dos limites → DADOS_INVALIDOS com valor_original nulo")
    @ValueSource(strings = {"1E1000", "1E1001", "1E-1001", "1.5E1000", "10E999", "-1E1000"})
    @Tag("AMB-022")
    void rn012_alem_dos_limites(String escrito) {
        DespesaBruta bruta = despesaComValorDoJson(escrito);
        assertInstanceOf(ResultadoDaValidacao.Invalida.class, passos1aE1c(bruta));
        assertValores(ValoresDeRecusa.de(bruta.valor()), null, "0.00", "0.00");
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022/D-003: coeficiente de 1.001 dígitos é inválido; de 1.000 dígitos é um valor comum")
    void rn012_coeficiente_nos_limites() {
        DespesaBruta alem = despesaComValorDoJson("7".repeat(1001));
        assertInstanceOf(ResultadoDaValidacao.Invalida.class, passos1aE1c(alem));
        assertValores(ValoresDeRecusa.de(alem.valor()), null, "0.00", "0.00");

        DespesaBruta nolimite = despesaComValorDoJson("7".repeat(1000));
        Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, passos1aE1c(nolimite)).despesa();
        assertEquals(2, d.valor().scale());
        assertEquals(new BigDecimal("7".repeat(1000)).setScale(2), d.valor());
    }

    @ParameterizedTest(name = "JSON com valor {0} → número comum, segue")
    @DisplayName("AMB-022/D-003: exatamente nos limites (1E999, 0.001E1000) o valor é comum e segue arredondado")
    @ValueSource(strings = {"1E999", "0.001E1000", "0.1E1000", "1.5E999"})
    @Tag("AMB-022")
    void rn012_valor_nos_limites_segue(String escrito) {
        DespesaBruta bruta = despesaComValorDoJson(escrito);
        Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, passos1aE1c(bruta)).despesa();
        assertEquals(2, d.valor().scale());
        assertEquals(0, new BigDecimal(escrito).compareTo(d.valor()));
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022/D-003: 1E-1000 está no limite do expoente: é número comum, arredonda para 0,00 e vale valor_original 0,00")
    void rn012_expoente_menos_mil_vira_zero_e_nao_nulo() {
        DespesaBruta bruta = despesaComValorDoJson("1E-1000");
        assertInstanceOf(Bruto.Numero.class, bruta.valor());
        Motivo m = assertInstanceOf(ResultadoDaValidacao.Invalida.class, passos1aE1c(bruta)).motivo();
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("zero"), m.descricao());
        assertTrue(m.descricao().length() < 200, "descrição compacta, sem 1.000 zeros: " + m.descricao().length());
        assertValores(ValoresDeRecusa.de(bruta.valor()), "0.00", "0.00", "0.00");
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022/D-003: arquivo com despesa de tamanho extremo e despesa válida: só a primeira é recusada")
    void rn012_arquivo_com_despesa_extrema_e_despesa_valida() {
        String json = """
                {"colaborador":{"id":"c-1"},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[
                   {"id":"d-x","data":"2026-07-03","categoria":"alimentacao","valor":1E999999999,"tem_nota_fiscal":true},
                   {"id":"d-006","data":"2026-07-09","categoria":"alimentacao","valor":54.90,"tem_nota_fiscal":true},
                   {"id":"d-y","data":"2026-07-10","categoria":"transporte_urbano","valor":-1E999999999,"tem_nota_fiscal":false}]}""";
        EntradaBruta entrada = LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8));
        List<DespesaBruta> brutas = entrada.despesas().orElseThrow();
        List<ResultadoDaValidacao> r = brutas.stream().map(Rn012ValidacaoDaEntradaTest::passos1aE1c).toList();
        assertInstanceOf(ResultadoDaValidacao.Invalida.class, r.get(0));
        Despesa d006 = assertInstanceOf(ResultadoDaValidacao.Valida.class, r.get(1)).despesa();
        assertEquals(new BigDecimal("54.90"), d006.valor());
        assertEquals("d-006", d006.id());
        // negativo de tamanho extremo: não é estorno, é valor não lido
        assertInstanceOf(ResultadoDaValidacao.Invalida.class, r.get(2));
        assertValores(ValoresDeRecusa.de(brutas.get(2).valor()), null, "0.00", "0.00");
        assertEquals(3, r.size(), "uma classificação por despesa, na ordem");
    }

    @Test
    @Tag("AMB-022")
    @Tag("RN-003")
    @DisplayName("AMB-022/RN-003: quantidade_diarias de tamanho extremo invalida a hospedagem e é ignorada em alimentação")
    void rn012_quantidade_diarias_de_tamanho_extremo() {
        String hospedagem = "{\"despesas\":[{\"id\":\"d-010\",\"data\":\"2026-07-14\",\"categoria\":\"hospedagem\","
                + "\"valor\":480.00,\"tem_nota_fiscal\":true,\"quantidade_diarias\":1E1001}]}";
        String alimentacao = hospedagem.replace("hospedagem", "alimentacao");
        DespesaBruta h = LeitorDeEntrada.ler(hospedagem.getBytes(StandardCharsets.UTF_8)).despesas().orElseThrow().get(0);
        DespesaBruta a = LeitorDeEntrada.ler(alimentacao.getBytes(StandardCharsets.UTF_8)).despesas().orElseThrow().get(0);
        Motivo m = assertInstanceOf(ResultadoDaValidacao.Invalida.class, ValidacaoDeCampos.validar(h)).motivo();
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        assertTrue(m.descricao().contains("quantidade_diarias"), m.descricao());
        assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(a));
    }

    @ParameterizedTest(name = "valor {0} (mal formado) → arquivo ilegível")
    @DisplayName("AMB-022: número mal formado continua rejeitando o arquivo; só o bem formado grande invalida a despesa")
    @ValueSource(strings = {"1E", "1.", ".5", "01", "+1"})
    @Tag("AMB-022")
    void rn012_numero_mal_formado_rejeita_o_arquivo(String escrito) {
        assertThrows(ErroDeEntrada.class, () -> despesaComValorDoJson(escrito));
    }
}
