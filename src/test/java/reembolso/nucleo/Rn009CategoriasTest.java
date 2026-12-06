package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-014: passo 2b, categorias reembolsáveis. A categoria é comparada ignorando só a caixa; acento,
 * espaço e qualquer outra variação tornam a categoria desconhecida.
 */
@Tag("RN-009")
@Tag("AMB-012")
class Rn009CategoriasTest {

    private static Despesa despesa(String categoria) {
        DespesaBruta bruta = umaDespesa().categoria(categoria).build();
        return assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(bruta)).despesa();
    }

    private static ResultadoDaValidacao passo2b(String categoria) {
        return ValidacaoDeCategoria.validar(despesa(categoria));
    }

    private static Motivo recusa(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Invalida.class, r).motivo();
    }

    @Test
    @DisplayName("RN-009: d-005 (coworking, 89,00) → CATEGORIA_NAO_REEMBOLSAVEL")
    void rn009_d005_coworking() {
        DespesaBruta d005 = umaDespesa().id(texto("d-005")).data(texto("2026-07-07"))
                .categoria("coworking").valor(DespesaBrutaDeTeste.numero("89.00")).build();
        Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(d005)).despesa();
        Motivo m = recusa(ValidacaoDeCategoria.validar(d));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, m.codigo());
        assertTrue(m.descricao().contains("coworking") && m.descricao().contains("posição 1"), m.descricao());
    }

    @Test
    @DisplayName("RN-009: d-014 (ALIMENTACAO) é tratada como alimentacao e segue")
    void rn009_d014_maiusculas() {
        Despesa d = despesa("ALIMENTACAO");
        assertEquals("alimentacao", d.categoria());
        assertEquals(d, assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCategoria.validar(d)).despesa());
    }

    @ParameterizedTest(name = "categoria \"{0}\" é reembolsável")
    @DisplayName("RN-009: as três categorias, em qualquer combinação de maiúsculas e minúsculas, são aceitas")
    @ValueSource(strings = {
        "alimentacao", "Alimentacao", "ALIMENTACAO", "aLiMeNtAcAo",
        "transporte_urbano", "Transporte_Urbano", "TRANSPORTE_URBANO",
        "hospedagem", "Hospedagem", "HOSPEDAGEM"})
    void rn009_categorias_aceitas(String categoria) {
        assertInstanceOf(ResultadoDaValidacao.Valida.class, passo2b(categoria));
        assertTrue(Categoria.de(categoria).isPresent());
    }

    @ParameterizedTest(name = "categoria \"{0}\" → CATEGORIA_NAO_REEMBOLSAVEL")
    @DisplayName("RN-009: nenhuma outra normalização: acento, espaço no fim, no início e variações de escrita são recusados")
    @ValueSource(strings = {
        "coworking", "alimentação", "alimentacao ", " alimentacao", "alimentacao\t", "transporte urbano",
        "transporte-urbano", "transporte", "transporteurbano", "hospedagens", "hospedagem  ", "hotel",
        "refeicao", "", " ", "alimentacao1", "ALIMENTAÇÃO", "ALİMENTACAO"})
    void rn009_categorias_recusadas(String categoria) {
        Motivo m = recusa(passo2b(categoria));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, m.codigo());
        assertTrue(Categoria.de(categoria).isEmpty());
    }

    @Test
    @ResourceLock(Resources.LOCALE)
    @DisplayName("RN-009: a caixa não depende do idioma do computador (Locale.ROOT): com locale turco, ALIMENTACAO ainda vale")
    void rn009_caixa_independe_do_locale() {
        Locale padrao = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            // Com o locale turco, "I".toLowerCase() daria "ı" (i sem ponto) e a categoria não casaria.
            assertInstanceOf(ResultadoDaValidacao.Valida.class, passo2b("ALIMENTACAO"));
            assertInstanceOf(ResultadoDaValidacao.Valida.class, passo2b("HOSPEDAGEM"));
            assertInstanceOf(ResultadoDaValidacao.Valida.class, passo2b("TRANSPORTE_URBANO"));
            assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, recusa(passo2b("ALİMENTACAO")).codigo());
        } finally {
            Locale.setDefault(padrao);
        }
    }

    @Test
    @DisplayName("RN-009: o passo 2b também normaliza por conta própria (idempotente), sem depender de quem montou a despesa")
    void rn009_normaliza_por_conta_propria() {
        Despesa d = despesa("alimentacao");
        Despesa semNormalizar = new Despesa(d.posicao(), d.id(), d.data(), "ALIMENTACAO", d.valor(),
                d.temNotaFiscal(), d.emViagem(), d.quantidadeDiarias(), d.descricao(), d.fornecedor());
        assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCategoria.validar(semNormalizar));
        assertEquals(Optional.of(Categoria.ALIMENTACAO), Categoria.de("Alimentacao"));
        assertEquals(Optional.of(Categoria.TRANSPORTE_URBANO), Categoria.de("TRANSPORTE_URBANO"));
        assertEquals(Optional.of(Categoria.HOSPEDAGEM), Categoria.de("hOsPeDaGeM"));
    }

    @Test
    @DisplayName("RN-009: os nomes das categorias estão em um só lugar e batem com a spec")
    void rn009_nomes_da_spec() {
        assertEquals("alimentacao", Categoria.ALIMENTACAO.nome());
        assertEquals("transporte_urbano", Categoria.TRANSPORTE_URBANO.nome());
        assertEquals("hospedagem", Categoria.HOSPEDAGEM.nome());
        assertEquals(3, Categoria.values().length);
    }

    @Test
    @DisplayName("RN-009: a etapa não depende de estado e não altera a despesa que segue")
    void rn009_nao_altera_a_despesa() {
        Despesa boa = despesa("transporte_urbano");
        assertEquals(boa, assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCategoria.validar(boa)).despesa());
        recusa(passo2b("coworking"));
        assertEquals(boa, assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCategoria.validar(boa)).despesa());
    }

    @Test
    @DisplayName("RN-009: de ponta a ponta com o leitor real, ALIMENTACAO do JSON é aceita e coworking recusada")
    void rn009_lido_do_json() {
        String json = "{\"despesas\":[{\"id\":\"d-014\",\"data\":\"2026-07-31\",\"categoria\":\"ALIMENTACAO\","
                + "\"valor\":61.00,\"tem_nota_fiscal\":true},{\"id\":\"d-005\",\"data\":\"2026-07-07\","
                + "\"categoria\":\"coworking\",\"valor\":89.00,\"tem_nota_fiscal\":true}]}";
        List<DespesaBruta> brutas = LeitorDeEntrada.ler(json.getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .despesas().orElseThrow();
        assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCategoria.validar(
                assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(brutas.get(0))).despesa()));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, recusa(ValidacaoDeCategoria.validar(
                assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(brutas.get(1))).despesa())).codigo());
    }

    @Test
    @DisplayName("RN-009: no exemplo oficial só d-005 tem categoria não reembolsável")
    void rn009_exemplo_oficial_so_d005() {
        EntradaBruta bruta = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        List<String> recusadas = new ArrayList<>();
        for (DespesaBruta b : bruta.despesas().orElseThrow()) {
            Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(b)).despesa();
            if (ValidacaoDeCategoria.validar(d) instanceof ResultadoDaValidacao.Invalida) {
                recusadas.add(d.id());
            }
        }
        assertEquals(List.of("d-005"), recusadas);
    }

    // ---- T-031: categorias vindas da política (spec 2.0, RN-009, AMB-026) --------------------------

    @Test
    @Tag("AMB-026")
    @DisplayName("AMB-026: hospedagem de 690,00 sem nota em CC-ENG-PLATAFORMA: passo 2 antes da nota, sem limite_aplicado")
    void amb026_limite_zero_antes_da_nota_fiscal() {
        Politica eng = PoliticaDeReembolsoTest.v4().doCentro("CC-ENG-PLATAFORMA").orElseThrow();
        DespesaBruta sem = umaDespesa().id(texto("h-1")).categoria("hospedagem")
                .valor(DespesaBrutaDeTeste.numero("690.00")).temNotaFiscal(DespesaBrutaDeTeste.bool(false)).build();
        DespesaBruta com = umaDespesa().posicao(2).id(texto("h-2")).categoria("hospedagem")
                .valor(DespesaBrutaDeTeste.numero("100.00")).temNotaFiscal(DespesaBrutaDeTeste.bool(true)).build();
        List<Desfecho> r = ElegivelDeTeste.desfechos(eng, List.of(sem, com));
        for (Desfecho d : r) {
            var recusada = assertInstanceOf(Desfecho.JaRecusada.class, d).recusada();
            assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, recusada.motivo().codigo());
        }
        List<ResultadoDespesa> montados = MontadorDeResultado.montar(List.of(sem, com), r);
        assertEquals(null, montados.get(0).limiteAplicado());
        assertEquals(null, montados.get(1).limiteAplicado());
    }

    @Test
    @Tag("RN-014")
    @Tag("AMB-026")
    @DisplayName("RN-009 (2.0): categoria declarada com limite 0,00 é CATEGORIA_NAO_REEMBOLSAVEL no passo 2b")
    void rn009_limite_zero_nao_reembolsavel() {
        Politica eng = PoliticaDeReembolsoTest.v4().doCentro("CC-ENG-PLATAFORMA").orElseThrow();
        Motivo m = recusa(ValidacaoDeCategoria.validar(despesa("hospedagem"), eng));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, m.codigo());
        assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCategoria.validar(despesa("alimentacao"), eng));
    }

    @Test
    @Tag("RN-014")
    @Tag("RN-016")
    @DisplayName("RN-009 (2.0): representacao é aceita só na política que a declara; a caixa é ignorada")
    void rn009_representacao_depende_da_politica() {
        Politica comercial = PoliticaDeReembolsoTest.v4().doCentro("CC-COMERCIAL").orElseThrow();
        assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCategoria.validar(despesa("Representacao"), comercial));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL,
                recusa(ValidacaoDeCategoria.validar(despesa("representacao"), Politica.v3())).codigo());
    }

    @Test
    @Tag("RN-014")
    @DisplayName("RN-009 (2.0): a descrição lista só as categorias aceitas pela política aplicada")
    void rn009_descricao_lista_as_aceitas() {
        Politica eng = PoliticaDeReembolsoTest.v4().doCentro("CC-ENG-PLATAFORMA").orElseThrow();
        String descricao = recusa(ValidacaoDeCategoria.validar(despesa("hospedagem"), eng)).descricao();
        assertTrue(descricao.contains("alimentacao") && descricao.contains("transporte_urbano"), descricao);
        assertTrue(descricao.indexOf("hospedagem", descricao.indexOf("aceitas")) < 0, descricao);
    }
}
