package reembolso.entrada;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.nucleo.Dinheiro;

/**
 * T-005, T-006 e T-011: o leitor só classifica o tipo e o tamanho de cada campo; não valida
 * (RN-012 é do núcleo). Rejeita JSON ilegível (inclusive número mal formado) e chave repetida;
 * número bem formado de tamanho extremo é classificado, não rejeitado (D-003, AMB-022).
 */
@Tag("RN-012")
class LeitorDeEntradaTest {

    private static EntradaBruta ler(String json) {
        return LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8));
    }

    /** Uma entrada mínima com uma única despesa cujo conteúdo é {@code campos}. */
    private static DespesaBruta umaDespesa(String campos) {
        String json = """
                {"colaborador":{"id":"c-1"},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[{%s}]}""".formatted(campos);
        return ler(json).despesas().orElseThrow().get(0);
    }

    private static Bruto valorDe(String campoJson) {
        return umaDespesa("\"valor\":" + campoJson).valor();
    }

    // ---- Ausente x nulo, tipos -----------------------------------------------------------

    @Test
    @Tag("AMB-021")
    @DisplayName("RN-012/AMB-021: ausente é diferente de null explícito")
    void ausente_e_diferente_de_nulo() {
        DespesaBruta d = umaDespesa("\"em_viagem\":null");
        assertEquals(Bruto.NULO, d.emViagem());
        assertEquals(Bruto.AUSENTE, d.descricao());
        assertNotEquals(d.emViagem(), d.descricao());
    }

    @Test
    @DisplayName("Classifica texto, booleano, número, objeto e lista")
    void classifica_os_tipos() {
        DespesaBruta d = umaDespesa("""
                "id":"d-1","data":"2026-07-03","categoria":"alimentacao",
                "tem_nota_fiscal":true,"em_viagem":false,"valor":72.50,
                "descricao":{"a":1},"fornecedor":[1,2]""");
        assertEquals(new Bruto.Texto("d-1"), d.id());
        assertEquals(new Bruto.Texto("2026-07-03"), d.data());
        assertEquals(new Bruto.Texto("alimentacao"), d.categoria());
        assertEquals(new Bruto.Booleano(true), d.temNotaFiscal());
        assertEquals(new Bruto.Booleano(false), d.emViagem());
        assertEquals(0, new BigDecimal("72.50").compareTo(((Bruto.Numero) d.valor()).valor()));
        assertEquals(Bruto.OUTRO, d.descricao(), "objeto é Outro");
        assertEquals(Bruto.OUTRO, d.fornecedor(), "lista é Outro");
    }

    @Test
    @Tag("AMB-004")
    @DisplayName("PD-3: 2 é escrito como inteiro; 2.0, 2e0 e 1E2 não; \"2\" é Texto")
    void classifica_inteiro_e_decimal() {
        Bruto.Numero dois = assertInstanceOf(Bruto.Numero.class, valorDe("2"));
        assertTrue(dois.escritoComoInteiro());
        assertEquals(0, BigDecimal.TWO.compareTo(dois.valor()));

        for (String escrito : new String[] {"2.0", "2e0", "2E0", "1E2", "1e+2", "0.5"}) {
            Bruto.Numero n = assertInstanceOf(Bruto.Numero.class, valorDe(escrito), escrito);
            assertEquals(false, n.escritoComoInteiro(), escrito + " não é inteiro escrito");
        }
        assertEquals(new Bruto.Texto("2"), valorDe("\"2\""));
    }

    @Test
    @DisplayName("Número inteiro negativo e inteiro grande continuam inteiros")
    void inteiros_negativos_e_grandes() {
        Bruto.Numero neg = assertInstanceOf(Bruto.Numero.class, valorDe("-45"));
        assertTrue(neg.escritoComoInteiro());
        assertEquals(0, new BigDecimal("-45").compareTo(neg.valor()));
        Bruto.Numero grande =
                assertInstanceOf(Bruto.Numero.class, valorDe("1000000000000000000000"));
        assertTrue(grande.escritoComoInteiro());
        assertEquals(new BigDecimal("1000000000000000000000"), grande.valor());
    }

    @Test
    @DisplayName("Decimal é lido como BigDecimal exato, sem passar por double")
    void decimal_e_bigdecimal() {
        Bruto.Numero n = assertInstanceOf(Bruto.Numero.class, valorDe("33.335"));
        assertEquals(0, new BigDecimal("33.335").compareTo(n.valor()));
    }

    // ---- Estrutura -----------------------------------------------------------------------

    @Test
    @DisplayName("Campos do cabeçalho: colaborador.id, competencia, inicio e fim")
    void le_o_cabecalho() {
        EntradaBruta e = ler("""
                {"colaborador":{"id":"c-0417"},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[]}""");
        assertEquals(new Bruto.Texto("c-0417"), e.colaboradorId());
        assertEquals(new Bruto.Texto("2026-07"), e.competencia());
        assertEquals(new Bruto.Texto("2026-07-01"), e.inicio());
        assertEquals(new Bruto.Texto("2026-07-31"), e.fim());
    }

    @Test
    @DisplayName("Cabeçalho com null, número e ausência é só classificado, não rejeitado")
    void cabecalho_e_classificado_sem_validar() {
        EntradaBruta e = ler("""
                {"colaborador":{"id":417},"periodo":{"competencia":null},"despesas":[]}""");
        assertEquals(new Bruto.Numero(new BigDecimal("417"), true), e.colaboradorId());
        assertEquals(Bruto.NULO, e.competencia());
        assertEquals(Bruto.AUSENTE, e.inicio());
        assertEquals(Bruto.AUSENTE, e.fim());
    }

    @Test
    @DisplayName("colaborador/periodo que não são objetos, e raiz que não é objeto: campos ausentes")
    void estrutura_que_nao_e_objeto_vira_ausente() {
        EntradaBruta e = ler("""
                {"colaborador":"c-1","periodo":[1,2],"despesas":[]}""");
        assertEquals(Bruto.AUSENTE, e.colaboradorId());
        assertEquals(Bruto.AUSENTE, e.competencia());
        assertEquals(Bruto.AUSENTE, e.inicio());
        assertEquals(Bruto.AUSENTE, e.fim());

        EntradaBruta raizLista = ler("[1,2,3]");
        assertEquals(Bruto.AUSENTE, raizLista.colaboradorId());
        assertTrue(raizLista.despesas().isEmpty());
        assertTrue(ler("null").despesas().isEmpty());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("PD-7: despesas [] é lista vazia; ausente, null, objeto e texto não são lista")
    void lista_vazia_e_diferente_de_lista_inexistente() {
        assertEquals(Optional.of(List.of()), ler("{\"despesas\":[]}").despesas());
        assertTrue(ler("{}").despesas().isEmpty());
        assertTrue(ler("{\"despesas\":null}").despesas().isEmpty());
        assertTrue(ler("{\"despesas\":{\"a\":1}}").despesas().isEmpty());
        assertTrue(ler("{\"despesas\":\"x\"}").despesas().isEmpty());
    }

    @Test
    @DisplayName("Item de despesas que não é objeto vira despesa sem campos, na posição correta")
    void item_que_nao_e_objeto() {
        List<DespesaBruta> ds = ler("{\"despesas\":[{\"id\":\"a\"}, 5, \"x\", null, [1]]}")
                .despesas().orElseThrow();
        assertEquals(5, ds.size());
        assertEquals(new Bruto.Texto("a"), ds.get(0).id());
        for (int i = 1; i < 5; i++) {
            assertEquals(i + 1, ds.get(i).posicao());
            assertEquals(Bruto.AUSENTE, ds.get(i).id());
            assertEquals(Bruto.AUSENTE, ds.get(i).valor());
        }
    }

    @Test
    @DisplayName("Posição das despesas começa em 1 e segue a ordem do arquivo")
    void posicao_segue_a_ordem() {
        List<DespesaBruta> ds = ler("{\"despesas\":[{\"id\":\"b\"},{\"id\":\"a\"},{\"id\":\"b\"}]}")
                .despesas().orElseThrow();
        assertEquals(List.of(1, 2, 3), ds.stream().map(DespesaBruta::posicao).toList());
        assertEquals(new Bruto.Texto("b"), ds.get(2).id(), "ids repetidos são preservados");
    }

    @Test
    @DisplayName("Campos desconhecidos são ignorados")
    void campos_desconhecidos_sao_ignorados() {
        DespesaBruta d = umaDespesa("\"id\":\"d-1\",\"campo_novo\":123,\"outro\":{\"x\":1}");
        assertEquals(new Bruto.Texto("d-1"), d.id());
    }

    @Test
    @DisplayName("D-002 (2), alterada pela D-005: colaborador.nome de qualquer tipo não tem efeito")
    void nome_nao_tem_efeito() {
        String base = "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\","
                + "\"fim\":\"2026-07-31\"},\"despesas\":[{\"id\":\"d-1\"}]";
        EntradaBruta sem = ler("{\"colaborador\":{\"id\":\"c-1\"}," + base + "}");
        for (String extras : new String[] {
            "\"nome\":\"Marina\"", "\"nome\":null", "\"nome\":123", "\"nome\":{\"a\":1}"
        }) {
            EntradaBruta com = ler("{\"colaborador\":{\"id\":\"c-1\"," + extras + "}," + base + "}");
            assertEquals(sem, com, extras);
        }
    }

    @Test
    @Tag("RN-014")
    @Tag("AMB-023")
    @Tag("AMB-024")
    @DisplayName("RN-014: o leitor entrega colaborador.centro_custo bruto (ausente, nulo, texto, outro)")
    void centro_de_custo_bruto() {
        String base = "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\","
                + "\"fim\":\"2026-07-31\"},\"despesas\":[]";
        assertEquals(Bruto.AUSENTE, ler("{\"colaborador\":{\"id\":\"c-1\"}," + base + "}").centroCusto());
        assertEquals(Bruto.NULO, ler("{\"colaborador\":{\"id\":\"c-1\",\"centro_custo\":null}," + base + "}").centroCusto());
        assertEquals(new Bruto.Texto("CC-1"),
                ler("{\"colaborador\":{\"id\":\"c-1\",\"centro_custo\":\"CC-1\"}," + base + "}").centroCusto());
        assertEquals(new Bruto.Texto(""),
                ler("{\"colaborador\":{\"id\":\"c-1\",\"centro_custo\":\"\"}," + base + "}").centroCusto());
        assertEquals(new Bruto.Numero(new BigDecimal("7"), true),
                ler("{\"colaborador\":{\"id\":\"c-1\",\"centro_custo\":7}," + base + "}").centroCusto());
        assertEquals(Bruto.OUTRO, ler("{\"colaborador\":{\"id\":\"c-1\",\"centro_custo\":[1]}," + base + "}").centroCusto());
        assertEquals(Bruto.AUSENTE, ler("{\"colaborador\":\"c-1\"," + base + "}").centroCusto());
    }

    // ---- Texto ---------------------------------------------------------------------------

    @Test
    @DisplayName("Acentos e caracteres não ASCII preservados em UTF-8")
    void acentos_preservados() {
        DespesaBruta d = umaDespesa("\"descricao\":\"Almoço — café ção ñ 日本\",\"categoria\":\"alimentação\"");
        assertEquals(new Bruto.Texto("Almoço — café ção ñ 日本"), d.descricao());
        assertEquals(new Bruto.Texto("alimentação"), d.categoria());
    }

    @Test
    @DisplayName("Marca de ordem de bytes (BOM) do UTF-8 é ignorada")
    void bom_e_ignorado() {
        byte[] json = "{\"despesas\":[]}".getBytes(StandardCharsets.UTF_8);
        byte[] comBom = new byte[json.length + 3];
        comBom[0] = (byte) 0xEF;
        comBom[1] = (byte) 0xBB;
        comBom[2] = (byte) 0xBF;
        System.arraycopy(json, 0, comBom, 3, json.length);
        assertEquals(Optional.of(List.of()), LeitorDeEntrada.ler(comBom).despesas());
    }

    // ---- JSON ilegível ---------------------------------------------------------------------

    @ParameterizedTest(name = "ilegível: {0}")
    @DisplayName("JSON malformado → ErroDeEntrada")
    @ValueSource(strings = {
        "{",
        "{\"despesas\":[}",
        "{\"despesas\":[1,]}",
        "{'a':1}",
        "{\"a\":1,}",
        "{\"a\":1 // comentario\n}",
        "{\"a\" 1}",
        "nao e json",
        "{\"valor\":01}"
    })
    void json_malformado(String json) {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> ler(json));
        assertTrue(e.getMessage().startsWith("Entrada ilegível"), e.getMessage());
    }

    @ParameterizedTest(name = "texto depois do JSON: {0}")
    @DisplayName("Texto depois do JSON → ErroDeEntrada")
    @ValueSource(strings = {
        "{\"despesas\":[]} lixo",
        "{\"despesas\":[]}{\"despesas\":[]}",
        "{\"despesas\":[]} ]"
    })
    void texto_depois_do_json(String json) {
        assertThrows(ErroDeEntrada.class, () -> ler(json));
    }

    @Test
    @DisplayName("Arquivo vazio ou só com espaços → ErroDeEntrada")
    void arquivo_vazio() {
        assertThrows(ErroDeEntrada.class, () -> ler(""));
        assertThrows(ErroDeEntrada.class, () -> ler("  \n\t "));
    }

    @Test
    @DisplayName("Bytes que não são UTF-8 válido → ErroDeEntrada")
    void utf8_invalido() {
        byte[] invalido = {'{', '"', 'a', '"', ':', '"', (byte) 0xE7, '"', '}'}; // 0xE7 solto (Latin-1)
        assertThrows(ErroDeEntrada.class, () -> LeitorDeEntrada.ler(invalido));
    }

    @Test
    @DisplayName("A mensagem de erro informa linha e coluna quando o Jackson as conhece")
    void mensagem_informa_linha_e_coluna() {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> ler("{\n  \"a\": ,\n}"));
        assertTrue(e.getMessage().contains("linha 2"), e.getMessage());
    }

    // ---- T-006: chave repetida ---------------------------------------------------------------

    private static final String PERIODO =
            "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}";

    @ParameterizedTest(name = "chave repetida: {0}")
    @DisplayName("PD-4: chave repetida em qualquer objeto rejeita o arquivo inteiro")
    @Tag("AMB-018")
    @ValueSource(strings = {
        // raiz
        "{\"colaborador\":{\"id\":\"c-1\"},\"colaborador\":{\"id\":\"c-2\"},\"despesas\":[]}",
        "{\"despesas\":[],\"despesas\":[]}",
        // colaborador (campo lido e campo informativo não lido)
        "{\"colaborador\":{\"id\":\"c-1\",\"id\":\"c-2\"},\"despesas\":[]}",
        "{\"colaborador\":{\"id\":\"c-1\",\"nome\":\"A\",\"nome\":\"B\"},\"despesas\":[]}",
        // periodo
        "{\"periodo\":{\"inicio\":\"2026-07-01\",\"inicio\":\"2026-07-02\"},\"despesas\":[]}",
        "{\"periodo\":{\"competencia\":\"2026-07\",\"competencia\":\"2026-07\"},\"despesas\":[]}",
        // despesa: valores iguais e diferentes
        "{\"despesas\":[{\"id\":\"d-1\",\"valor\":10.00,\"valor\":10.00}]}",
        "{\"despesas\":[{\"id\":\"d-1\",\"valor\":10.00,\"valor\":99.00}]}",
        "{\"despesas\":[{\"id\":\"d-1\"},{\"id\":\"d-2\",\"id\":\"d-2\"}]}",
        // campo desconhecido e objeto aninhado desconhecido
        "{\"despesas\":[{\"id\":\"d-1\",\"extra\":1,\"extra\":2}]}",
        "{\"extra\":{\"a\":{\"b\":1,\"b\":2}},\"despesas\":[]}"
    })
    void chave_repetida_rejeita_o_arquivo(String json) {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> ler(json));
        assertTrue(e.getMessage().startsWith("Entrada inválida: chave repetida '"), e.getMessage());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("PD-4: a mensagem cita a chave repetida e a posição")
    void mensagem_de_chave_repetida_cita_a_chave() {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class,
                () -> ler("{\n \"despesas\":[{\"id\":\"d-1\",\n \"valor\":1,\"valor\":1}]}"));
        assertTrue(e.getMessage().contains("'valor'"), e.getMessage());
        assertTrue(e.getMessage().contains("linha 3"), e.getMessage());
    }

    @Test
    @Tag("AMB-018")
    @DisplayName("PD-4: a mesma chave em objetos diferentes não é repetição")
    void mesma_chave_em_objetos_diferentes_e_valida() {
        EntradaBruta e = ler("{\"colaborador\":{\"id\":\"c-1\"}," + PERIODO
                + ",\"despesas\":[{\"id\":\"d-1\",\"valor\":1},{\"id\":\"d-2\",\"valor\":2}]}");
        assertEquals(new Bruto.Texto("c-1"), e.colaboradorId());
        assertEquals(2, e.despesas().orElseThrow().size());
    }

    // ---- T-006: números sem perda -----------------------------------------------------------

    private static BigDecimal arredondadoDoJson(String numeroJson) {
        Bruto.Numero n = assertInstanceOf(Bruto.Numero.class, valorDe(numeroJson));
        return Dinheiro.arredondar(n.valor());
    }

    @ParameterizedTest(name = "lido do JSON: {0} -> {1}")
    @DisplayName("RN-011: decimais lidos do JSON e arredondados dão o valor decimal exato")
    @Tag("RN-011")
    @Tag("AMB-014")
    @CsvSource({
        "33.335, 33.34",
        "100.005, 100.01",
        "100.004, 100.00",
        "2.675, 2.68",
        "1.005, 1.01",
        "0.145, 0.15",
        "-0.005, -0.01",
        "-45.005, -45.01",
        "33.333, 33.33",
        "72.50, 72.50"
    })
    void decimais_lidos_do_json_nao_passam_por_double(String json, String esperado) {
        assertEquals(0, new BigDecimal(esperado).compareTo(arredondadoDoJson(json)),
                json + " deveria virar " + esperado);
        assertEquals(2, arredondadoDoJson(json).scale());
    }

    @Test
    @Tag("RN-011")
    @DisplayName("RN-011: 0.1 mantém o valor exato (com double seria 0.1000000000000000055...)")
    void zero_ponto_um_mantem_o_valor_exato() {
        Bruto.Numero n = assertInstanceOf(Bruto.Numero.class, valorDe("0.1"));
        assertEquals(new BigDecimal("0.1"), n.valor());
        assertEquals(0, new BigDecimal("0.30").compareTo(
                assertInstanceOf(Bruto.Numero.class, valorDe("0.30")).valor()));
        assertEquals(new BigDecimal("33.335"), assertInstanceOf(Bruto.Numero.class, valorDe("33.335")).valor());
    }

    @Test
    @Tag("RN-011")
    @DisplayName("RN-011: decimal com muitas casas é lido sem perda de dígitos")
    void decimal_longo_sem_perda() {
        String longo = "123456789012345678901234567890.123456789012345678901234567890";
        // compareTo: o Jackson pode remover zeros à direita (escala), mas o valor é exato.
        assertEquals(0, new BigDecimal(longo).compareTo(
                assertInstanceOf(Bruto.Numero.class, valorDe(longo)).valor()));
        String semZeroFinal = "123456789012345678901234567890.123456789012345678901234567891";
        assertEquals(new BigDecimal(semZeroFinal),
                assertInstanceOf(Bruto.Numero.class, valorDe(semZeroFinal)).valor());
    }

    // ---- T-011 (D-003, AMB-022): tamanho dos números ------------------------------------------
    // Substitui os dois testes da T-006 que afirmavam "número com mais de 1000 caracteres é erro
    // de arquivo": agora o número bem formado é classificado individualmente.

    private static String digitos(int quantidade) {
        return "7".repeat(quantidade);
    }

    private static void assertExtremo(String escrito) {
        assertEquals(Bruto.NUMERO_EXTREMO, valorDe(escrito), escrito.length() > 40 ? "número longo" : escrito);
    }

    private static void assertNumero(String escrito) {
        assertInstanceOf(Bruto.Numero.class, valorDe(escrito),
                escrito.length() > 40 ? "número longo" : escrito);
    }

    @ParameterizedTest(name = "{0} → NumeroExtremo")
    @DisplayName("AMB-022: expoente extremo é classificado como NumeroExtremo, sem exceção e sem derrubar o arquivo")
    @ValueSource(strings = {
        "1E999999999", "-1E999999999", "1E-999999999", "1E-2147483648", "1E2147483648",
        "1E99999999999999999999999", "1e-99999999999999999999999", "1E+1001", "1e-1001", "1E1001",
        "0E1001", "5.5E-1001"})
    @Tag("AMB-022")
    void numero_de_expoente_extremo(String escrito) {
        assertExtremo(escrito);
    }

    @ParameterizedTest(name = "{0} → Numero (exatamente nos limites)")
    @DisplayName("AMB-022: exatamente nos limites o número é aceito como número comum")
    @ValueSource(strings = {
        "1E999", "1E-1000", "0.001E1000", "0.1E1000", "1.5E999", "9E-1000", "0E1000", "0E-1000",
        "1e0000000000000000000001", "1E+999", "-1E999", "60.00", "72.50", "0.1", "33.335", "2", "2.0", "1E2"})
    @Tag("AMB-022")
    void numero_nos_limites_e_aceito(String escrito) {
        assertNumero(escrito);
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022: 1.000 dígitos de coeficiente valem; 1.001 não (inteiro e decimal, com e sem sinal)")
    void coeficiente_de_mil_digitos_no_limite() {
        Bruto.Numero inteiro = assertInstanceOf(Bruto.Numero.class, valorDe(digitos(1000)));
        assertTrue(inteiro.escritoComoInteiro());
        assertExtremo(digitos(1001));
        assertExtremo("-" + digitos(1001));
        assertNumero("-" + digitos(1000));
        assertNumero("0." + digitos(999)); // "0" + 999 casas = 1.000 dígitos
        assertExtremo("0." + digitos(1000)); // 1.001 dígitos, mesmo com expoente 0
        assertExtremo("0." + "0".repeat(2000) + "1"); // os zeros contam como dígitos
        assertExtremo(digitos(600) + "." + digitos(401)); // só a soma passa do limite
        assertNumero(digitos(600) + "." + digitos(400));
    }

    @ParameterizedTest(name = "{0} → NumeroExtremo (parte inteira passa de 1.000 dígitos)")
    @DisplayName("AMB-022: mais de 1.000 dígitos na parte inteira, depois do expoente, mesmo com coeficiente e expoente pequenos")
    @ValueSource(strings = {"1E1000", "10E999", "1.5E1000", "-1E1000", "99E999", "0.0001E1004"})
    @Tag("AMB-022")
    void parte_inteira_acima_do_limite(String escrito) {
        // "0.0001E1004": o expoente 1004 também passa; os demais isolam o terceiro limite.
        assertExtremo(escrito);
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022: o valor zero nunca excede o limite da parte inteira; zeros à esquerda não contam")
    void zero_e_zeros_a_esquerda() {
        assertNumero("0E1000");
        assertNumero("0.000E1000");
        assertNumero("0.001E1000"); // vale 10^997
        assertNumero("0.0000000001E1000"); // vale 10^990
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022: número de milhões de dígitos é classificado em tempo curto, sem criar BigDecimal")
    void numero_gigante_em_tempo_curto() {
        String tres_milhoes = digitos(3_000_000);
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            assertExtremo(tres_milhoes);
            assertExtremo("-" + tres_milhoes + ".25");
            assertExtremo("0." + tres_milhoes);
        });
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022: número de tamanho extremo não derruba o arquivo nem a despesa vizinha")
    void arquivo_com_despesa_extrema_e_despesa_valida() {
        EntradaBruta entrada = ler("""
                {"colaborador":{"id":"c-1"},
                 "periodo":{"competencia":"2026-07","inicio":"2026-07-01","fim":"2026-07-31"},
                 "despesas":[
                   {"id":"d-x","data":"2026-07-03","categoria":"alimentacao","valor":1E999999999,"tem_nota_fiscal":true},
                   {"id":"d-006","data":"2026-07-09","categoria":"alimentacao","valor":54.90,"tem_nota_fiscal":true},
                   {"id":"d-y","data":"2026-07-10","categoria":"alimentacao","valor":-1E-2147483648,"tem_nota_fiscal":true}]}""");
        List<DespesaBruta> despesas = entrada.despesas().orElseThrow();
        assertEquals(3, despesas.size());
        assertEquals(Bruto.NUMERO_EXTREMO, despesas.get(0).valor());
        assertEquals(new Bruto.Texto("d-x"), despesas.get(0).id()); // o resto da despesa é lido
        assertEquals(0, new BigDecimal("54.90").compareTo(
                assertInstanceOf(Bruto.Numero.class, despesas.get(1).valor()).valor()));
        assertEquals(Bruto.NUMERO_EXTREMO, despesas.get(2).valor());
        assertEquals(List.of(1, 2, 3), despesas.stream().map(DespesaBruta::posicao).toList());
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022: número extremo em outros campos numéricos é só classificado (quem decide é o núcleo)")
    void numero_extremo_em_outros_campos() {
        assertEquals(Bruto.NUMERO_EXTREMO,
                umaDespesa("\"quantidade_diarias\":" + digitos(1001)).quantidadeDiarias());
        assertEquals(Bruto.NUMERO_EXTREMO, umaDespesa("\"quantidade_diarias\":1E1001").quantidadeDiarias());
        assertEquals(Bruto.NUMERO_EXTREMO, ler("""
                {"colaborador":{"id":1E999999999},"despesas":[]}""").colaboradorId());
        // um campo desconhecido com número extremo é ignorado
        assertEquals(Bruto.AUSENTE, umaDespesa("\"outro\":1E999999999").valor());
    }

    @ParameterizedTest(name = "{0} → arquivo ilegível")
    @DisplayName("AMB-022: número mal formado continua sendo erro de arquivo (sintaxe), diferente de número bem formado grande")
    @ValueSource(strings = {"1E", "1e+", "1.", ".5", "01", "+1", "-", "--1", "1.5.2", "1E1.5", "0x10", "NaN", "Infinity", "1_000"})
    @Tag("AMB-022")
    void numero_mal_formado_e_erro_de_arquivo(String escrito) {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> valorDe(escrito), escrito);
        assertTrue(e.getMessage().startsWith("Entrada ilegível"), e.getMessage());
    }

    @Test
    @Tag("AMB-022")
    @DisplayName("AMB-022: número mal formado ao lado de despesa válida ainda rejeita o arquivo inteiro")
    void numero_mal_formado_rejeita_o_arquivo() {
        String json = """
                {"colaborador":{"id":"c-1"},"despesas":[
                  {"id":"d-006","valor":54.90},{"id":"d-x","valor":1E}]}""";
        assertThrows(ErroDeEntrada.class, () -> ler(json));
    }

    @Test
    @DisplayName("JSON aninhado além do limite de profundidade do Jackson → ErroDeEntrada com mensagem própria")
    void profundidade_excessiva_e_ilegivel() {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> ler("[".repeat(1500)));
        assertTrue(e.getMessage().startsWith("Entrada ilegível: o arquivo excede"), e.getMessage());
    }

    // ---- Arquivo -------------------------------------------------------------------------

    @Test
    @DisplayName("Arquivo inexistente → ErroDeEntrada")
    void arquivo_inexistente(@TempDir Path dir) {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class,
                () -> LeitorDeEntrada.ler(dir.resolve("nao-existe.json")));
        assertTrue(e.getMessage().contains("não encontrado"), e.getMessage());
    }

    @Test
    @DisplayName("Lê de um arquivo em disco, inclusive em diretório com espaço no nome")
    void le_arquivo_em_disco(@TempDir Path dir) throws IOException {
        Path pasta = Files.createDirectory(dir.resolve("pasta com espaço"));
        Path arquivo = pasta.resolve("entrada.json");
        Files.writeString(arquivo, "{\"colaborador\":{\"id\":\"c-9\"},\"despesas\":[]}", StandardCharsets.UTF_8);
        EntradaBruta e = LeitorDeEntrada.ler(arquivo);
        assertEquals(new Bruto.Texto("c-9"), e.colaboradorId());
        assertEquals(Optional.of(List.of()), e.despesas());
    }

    // ---- Exemplo oficial -------------------------------------------------------------------

    @Test
    @DisplayName("O exemplo oficial é lido sem erro: 14 despesas, campos opcionais ausentes")
    void exemplo_oficial_e_lido_sem_erro() {
        EntradaBruta e = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        assertEquals(new Bruto.Texto("c-0417"), e.colaboradorId());
        assertEquals(new Bruto.Texto("2026-07"), e.competencia());
        assertEquals(new Bruto.Texto("2026-07-01"), e.inicio());
        assertEquals(new Bruto.Texto("2026-07-31"), e.fim());

        List<DespesaBruta> ds = e.despesas().orElseThrow();
        assertEquals(14, ds.size());
        for (DespesaBruta d : ds) {
            assertEquals(Bruto.AUSENTE, d.emViagem(), "formato original não tem em_viagem");
            assertEquals(Bruto.AUSENTE, d.quantidadeDiarias(), "formato original não tem quantidade_diarias");
            assertInstanceOf(Bruto.Numero.class, d.valor());
            assertInstanceOf(Bruto.Booleano.class, d.temNotaFiscal());
        }
        assertEquals(new Bruto.Texto("d-001"), ds.get(0).id());
        assertEquals(new Bruto.Texto("ALIMENTACAO"), ds.get(13).categoria());
        assertEquals(0, new BigDecimal("-45.00").compareTo(((Bruto.Numero) ds.get(8).valor()).valor()));
        assertEquals(0, new BigDecimal("33.333").compareTo(((Bruto.Numero) ds.get(10).valor()).valor()));
    }
}
