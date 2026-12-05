package reembolso.entrada;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.math.BigDecimal;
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
import org.junit.jupiter.params.provider.ValueSource;

/** T-005: o leitor só classifica o tipo de cada campo; não valida (RN-012 é do núcleo). */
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
    @DisplayName("D-002 (2): colaborador.nome e centro_custo de qualquer tipo não têm efeito")
    void nome_e_centro_de_custo_nao_tem_efeito() {
        String base = "\"periodo\":{\"competencia\":\"2026-07\",\"inicio\":\"2026-07-01\","
                + "\"fim\":\"2026-07-31\"},\"despesas\":[{\"id\":\"d-1\"}]";
        EntradaBruta sem = ler("{\"colaborador\":{\"id\":\"c-1\"}," + base + "}");
        for (String extras : new String[] {
            "\"nome\":\"Marina\",\"centro_custo\":\"CC-1\"",
            "\"nome\":null,\"centro_custo\":null",
            "\"nome\":123,\"centro_custo\":true",
            "\"nome\":{\"a\":1},\"centro_custo\":[1]"
        }) {
            EntradaBruta com = ler("{\"colaborador\":{\"id\":\"c-1\"," + extras + "}," + base + "}");
            assertEquals(sem, com, extras);
        }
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
