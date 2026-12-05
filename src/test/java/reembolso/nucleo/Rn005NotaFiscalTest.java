package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-015: passo 3, nota fiscal. A etapa recebe a despesa depois dos passos 1 e 2; aqui ela é
 * testada isolada e encadeada depois dos passos 1a e 1c (valor arredondado).
 */
@Tag("RN-005")
@Tag("AMB-005")
@Tag("AMB-006")
class Rn005NotaFiscalTest {

    private static final Politica POLITICA = Politica.v3();

    /** Passos 1a, 1c e 3, nesta ordem; a primeira recusa encerra. */
    private static ResultadoDaValidacao passos(DespesaBruta bruta) {
        ResultadoDaValidacao campos = ValidacaoDeCampos.validar(bruta);
        if (!(campos instanceof ResultadoDaValidacao.Valida a)) {
            return campos;
        }
        ResultadoDaValidacao valor = ValidacaoDoValor.validar(a.despesa());
        if (!(valor instanceof ResultadoDaValidacao.Valida c)) {
            return valor;
        }
        return ValidacaoDeNotaFiscal.validar(c.despesa(), POLITICA);
    }

    private static DespesaBruta despesa(String categoria, String valor, boolean nota, boolean viagem) {
        return umaDespesa().categoria(categoria).valor(numero(valor)).temNotaFiscal(bool(nota))
                .emViagem(bool(viagem)).build();
    }

    private static Motivo recusa(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Invalida.class, r).motivo();
    }

    private static void assertSegue(ResultadoDaValidacao r) {
        assertInstanceOf(ResultadoDaValidacao.Valida.class, r);
    }

    @Test
    @DisplayName("RN-005: d-003 (100,00 sem nota) não exige nota e segue")
    void rn005_d003_cem_exato_sem_nota() {
        assertSegue(passos(despesa("transporte_urbano", "100.00", false, false)));
    }

    @Test
    @DisplayName("RN-005: d-004 (100,01 sem nota) é recusada com NOTA_FISCAL_AUSENTE")
    void rn005_d004_cem_e_um_centavo_sem_nota() {
        Motivo m = recusa(passos(despesa("transporte_urbano", "100.01", false, false)));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, m.codigo());
        assertTrue(m.descricao().contains("posição 1") && m.descricao().contains("100.01")
                && m.descricao().contains("100.00"), m.descricao());
    }

    @Test
    @DisplayName("RN-005: d-013 (690,00 hospedagem sem nota) é recusada integralmente")
    void rn005_d013_hospedagem_sem_nota() {
        Motivo m = recusa(passos(despesa("hospedagem", "690.00", false, false)));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, m.codigo());
    }

    @Test
    @DisplayName("RN-005: d-010 (480,00 com nota) tem nota e segue para o limite")
    void rn005_d010_com_nota_segue() {
        assertSegue(passos(despesa("hospedagem", "480.00", true, false)));
    }

    @Test
    @DisplayName("RN-005: 100,004 sem nota arredonda para 100,00 e não exige nota")
    void rn005_100_004_sem_nota_segue() {
        assertSegue(passos(despesa("alimentacao", "100.004", false, false)));
    }

    @Test
    @DisplayName("RN-005: 100,005 sem nota arredonda para 100,01, exige nota e é recusado")
    void rn005_100_005_sem_nota_recusado() {
        Motivo m = recusa(passos(despesa("alimentacao", "100.005", false, false)));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, m.codigo());
        assertTrue(m.descricao().contains("100.01"), m.descricao());
    }

    @Test
    @DisplayName("RN-005: 110,00 de transporte sem nota em viagem continua recusada (o limiar não muda)")
    void rn005_viagem_nao_muda_o_limiar() {
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE,
                recusa(passos(despesa("transporte_urbano", "110.00", false, true))).codigo());
    }

    @Test
    @DisplayName("RN-005: 100,00 sem nota em viagem também segue")
    void rn005_viagem_cem_exato_segue() {
        assertSegue(passos(despesa("transporte_urbano", "100.00", false, true)));
    }

    @ParameterizedTest(name = "valor {0}, nota {1} → exige e recusa = {2}")
    @DisplayName("RN-005: fronteira de 100,00 sobre o valor arredondado")
    @CsvSource({
        "0.01,false,false", "99.99,false,false", "100,false,false", "100.0,false,false",
        "100.00,false,false", "100.004,false,false", "100.005,false,true", "100.01,false,true",
        "100.01,true,false", "100.005,true,false", "1000000.00,false,true", "1000000.00,true,false",
        "1E+2,false,false", "1.00001E+2,false,false", "1.0001E+2,false,true"})
    void rn005_fronteira(String valor, boolean nota, boolean recusada) {
        ResultadoDaValidacao r = passos(despesa("alimentacao", valor, nota, false));
        if (recusada) {
            assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(r).codigo());
        } else {
            assertSegue(r);
        }
    }

    @ParameterizedTest(name = "categoria {0}: 100,01 sem nota é recusada")
    @DisplayName("RN-005: a exigência é a mesma em todas as categorias")
    @CsvSource({"alimentacao", "transporte_urbano", "hospedagem"})
    void rn005_todas_as_categorias(String categoria) {
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE,
                recusa(passos(despesa(categoria, "100.01", false, false))).codigo());
    }

    @Test
    @DisplayName("RN-005: a etapa arredonda por conta própria: despesa com valor ainda bruto é avaliada pelo arredondado")
    void rn005_arredonda_por_conta_propria() {
        Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCampos.validar(despesa("alimentacao", "100.004", false, false))).despesa();
        assertSegue(ValidacaoDeNotaFiscal.validar(d, POLITICA));
        Despesa e = assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCampos.validar(despesa("alimentacao", "100.005", false, false))).despesa();
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(ValidacaoDeNotaFiscal.validar(e, POLITICA)).codigo());
    }

    @Test
    @DisplayName("RN-005: a etapa usa o limiar da política e devolve a mesma despesa quando ela segue")
    void rn005_usa_a_politica_e_nao_altera() {
        Politica limiarMaior = new Politica(POLITICA.limiteAlimentacao(), POLITICA.limiteTransporte(),
                POLITICA.limiteHospedagemPorDiaria(), POLITICA.fatorViagem(), new java.math.BigDecimal("150.00"));
        Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCampos.validar(despesa("alimentacao", "120.00", false, false))).despesa();
        assertEquals(d, assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeNotaFiscal.validar(d, limiarMaior)).despesa());
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(ValidacaoDeNotaFiscal.validar(d, POLITICA)).codigo());
    }

    @Test
    @DisplayName("RN-005: a nota decide pelo campo tem_nota_fiscal, sem olhar descrição nem fornecedor")
    void rn005_so_olha_o_campo() {
        DespesaBruta b = umaDespesa().valor(numero("150.00")).temNotaFiscal(bool(false))
                .descricao(texto("com nota fiscal anexa")).fornecedor(texto("NF Ltda")).build();
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(passos(b)).codigo());
    }

    @Test
    @DisplayName("RN-005: lido do JSON, 100.01 sem nota é recusado e 100.00 sem nota segue")
    void rn005_lido_do_json() {
        String json = "{\"despesas\":[{\"id\":\"d-003\",\"data\":\"2026-07-06\",\"categoria\":\"transporte_urbano\","
                + "\"valor\":100.00,\"tem_nota_fiscal\":false},{\"id\":\"d-004\",\"data\":\"2026-07-06\","
                + "\"categoria\":\"transporte_urbano\",\"valor\":100.01,\"tem_nota_fiscal\":false}]}";
        List<DespesaBruta> brutas = LeitorDeEntrada
                .ler(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)).despesas().orElseThrow();
        assertSegue(passos(brutas.get(0)));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(passos(brutas.get(1))).codigo());
    }

    @Test
    @DisplayName("RN-005: no exemplo oficial só d-004 e d-013 são recusadas por falta de nota")
    void rn005_exemplo_oficial() {
        EntradaBruta bruta = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        List<String> recusadas = new ArrayList<>();
        for (DespesaBruta b : bruta.despesas().orElseThrow()) {
            Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(b)).despesa();
            if (ValidacaoDeNotaFiscal.validar(d, POLITICA) instanceof ResultadoDaValidacao.Invalida i) {
                assertEquals(Codigo.NOTA_FISCAL_AUSENTE, i.motivo().codigo());
                recusadas.add(d.id());
            }
        }
        assertEquals(List.of("d-004", "d-013"), recusadas);
    }
}
