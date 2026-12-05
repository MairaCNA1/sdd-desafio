package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-012: passo 1d, estorno (valor negativo depois de arredondado). Testa a etapa isolada e
 * encadeada depois dos passos 1a e 1c. A soma em {@code total_estornos_ignorados} e o saldo do
 * mesmo dia são conferidos nas tasks T-022 e T-021.
 */
@Tag("RN-010")
@Tag("AMB-013")
class Rn010EstornosTest {

    /** Passos 1a, 1c e 1d, nesta ordem; a primeira recusa encerra. */
    private static ResultadoDaValidacao passos(DespesaBruta bruta) {
        ResultadoDaValidacao campos = ValidacaoDeCampos.validar(bruta);
        if (!(campos instanceof ResultadoDaValidacao.Valida a)) {
            return campos;
        }
        ResultadoDaValidacao valor = ValidacaoDoValor.validar(a.despesa());
        if (!(valor instanceof ResultadoDaValidacao.Valida c)) {
            return valor;
        }
        return ValidacaoDeEstorno.validar(c.despesa());
    }

    private static DespesaBruta despesaDoJson(String corpo) {
        String json = "{\"despesas\":[{" + corpo + "}]}";
        return LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)).despesas().orElseThrow().get(0);
    }

    private static Motivo recusa(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Invalida.class, r).motivo();
    }

    private static Despesa segue(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Valida.class, r).despesa();
    }

    private static Despesa arredondada(String valor) {
        DespesaBruta bruta = umaDespesa().valor(numero(valor)).build();
        return segue(ValidacaoDoValor.validar(segue(ValidacaoDeCampos.validar(bruta))));
    }

    @Test
    @DisplayName("RN-010: d-009 (−45,00, transporte, 11/07) → VALOR_NEGATIVO, aprovado 0,00, recusado 0,00, estorno −45,00")
    void rn010_d009() {
        DespesaBruta d009 = despesaDoJson("""
                "id":"d-009","data":"2026-07-11","categoria":"transporte_urbano",
                "descricao":"Corrida cancelada","fornecedor":"App Taxi","valor":-45.00,"tem_nota_fiscal":false""");
        ResultadoDaValidacao r = passos(d009);
        Motivo m = recusa(r);
        assertEquals(Codigo.VALOR_NEGATIVO, m.codigo());
        assertTrue(m.descricao().contains("posição 1") && m.descricao().contains("-45.00"), m.descricao());

        ValoresDeRecusa v = ValoresDeRecusa.de(d009.valor());
        assertEquals(new BigDecimal("-45.00"), v.valorOriginal());
        assertEquals(new BigDecimal("0.00"), v.valorAprovado());
        assertEquals(new BigDecimal("0.00"), v.valorRecusado());

        Despesa estorno = arredondada("-45.00");
        assertEquals(Optional.of(new BigDecimal("-45.00")), ValidacaoDeEstorno.valorDoEstorno(estorno));
    }

    @ParameterizedTest(name = "valor {0} → estorno de {1}")
    @DisplayName("RN-010/RN-011: o estorno é arredondado a duas casas com o empate se afastando do zero (PD-6)")
    @CsvSource({
        "-0.005, -0.01",
        "-0.01, -0.01",
        "-0.0051, -0.01",
        "-45.005, -45.01",
        "-45.004, -45.00",
        "-33.335, -33.34",
        "-100.00, -100.00",
        "-1E3, -1000.00"
    })
    @Tag("AMB-014")
    @Tag("RN-011")
    @Tag("PD-6")
    void rn010_estorno_arredondado(String escrito, String esperado) {
        DespesaBruta bruta = umaDespesa().valor(numero(escrito)).build();
        Motivo m = recusa(passos(bruta));
        assertEquals(Codigo.VALOR_NEGATIVO, m.codigo());
        Optional<BigDecimal> estorno = ValidacaoDeEstorno.valorDoEstorno(arredondada(escrito));
        assertEquals(new BigDecimal(esperado), estorno.orElseThrow());
        assertEquals(2, estorno.orElseThrow().scale());
        assertEquals(new BigDecimal(esperado), ValoresDeRecusa.de(bruta.valor()).valorOriginal());
    }

    @ParameterizedTest(name = "valor {0} não é estorno e segue")
    @DisplayName("RN-010: valor positivo segue sem alteração e não informa valor de estorno")
    // 0.005 vira +0,01 (segue) e é o contraponto de −0,005, que vira estorno de −0,01.
    @ValueSource(strings = {"0.005", "0.01", "50.00", "72.50", "100.01", "1E3"})
    void rn010_valor_positivo_segue(String escrito) {
        Despesa d = arredondada(escrito);
        assertEquals(d, segue(ValidacaoDeEstorno.validar(d)));
        assertEquals(Optional.empty(), ValidacaoDeEstorno.valorDoEstorno(d));
    }

    @ParameterizedTest(name = "valor {0} → zero depois de arredondado: DADOS_INVALIDOS, não estorno")
    @DisplayName("RN-010/RN-012: valor que arredonda para zero (−0,004) é recusado como dados inválidos, nunca como estorno")
    @ValueSource(strings = {"-0.004", "-0.0049", "-0.00", "-1E-3", "0", "0.004"})
    @Tag("RN-012")
    void rn010_zero_nao_e_estorno(String escrito) {
        Motivo m = recusa(passos(umaDespesa().valor(numero(escrito)).build()));
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        ValoresDeRecusa v = ValoresDeRecusa.de(numero(escrito));
        assertEquals(new BigDecimal("0.00"), v.valorRecusado());
    }

    @ParameterizedTest(name = "valor {0} arredonda para zero: valorDoEstorno é vazio")
    @DisplayName("RN-010: valor que arredonda para zero não informa valor de estorno")
    @ValueSource(strings = {"-0.004", "-0.0049", "0", "0.004"})
    void rn010_zero_nao_informa_valor_de_estorno(String escrito) {
        // A despesa do passo 1a (valor ainda sem arredondar): a etapa arredonda por conta própria.
        Despesa semArredondar = segue(ValidacaoDeCampos.validar(umaDespesa().valor(numero(escrito)).build()));
        assertEquals(Optional.empty(), ValidacaoDeEstorno.valorDoEstorno(semArredondar), escrito);
    }

    @Test
    @Tag("AMB-020")
    @Tag("AMB-022")
    @Tag("RN-012")
    @DisplayName("RN-010/D-003: valor não lido e valor negativo de tamanho extremo não são estorno e não informam valor")
    void rn010_valor_nao_lido_e_extremo_negativo_nao_sao_estorno() {
        for (String corpo : List.of(
                "\"valor\":-1E999999999", "\"valor\":-1E-2147483648", "\"valor\":-1E1000",
                "\"valor\":\"-45.00\"", "\"valor\":null", "\"sem_valor\":1")) {
            String completo = "\"id\":\"d-9\",\"data\":\"2026-07-11\",\"categoria\":\"transporte_urbano\","
                    + "\"tem_nota_fiscal\":false," + corpo;
            DespesaBruta bruta = despesaDoJson(completo);
            Motivo m = recusa(passos(bruta));
            assertEquals(Codigo.DADOS_INVALIDOS, m.codigo(), corpo);
            assertEquals(null, ValoresDeRecusa.de(bruta.valor()).valorOriginal(), corpo);
            assertEquals(new BigDecimal("0.00"), ValoresDeRecusa.de(bruta.valor()).valorRecusado(), corpo);
        }
    }

    @Test
    @Tag("RN-012")
    @DisplayName("RN-010: despesa inválida por outro campo com valor negativo legível não é estorno (só VALOR_NEGATIVO conta)")
    void rn010_invalida_por_outro_campo_nao_e_estorno() {
        DespesaBruta dataInvalida = umaDespesa().data(texto("2026-02-30")).valor(numero("-45.00")).build();
        Motivo m = recusa(passos(dataInvalida));
        assertEquals(Codigo.DADOS_INVALIDOS, m.codigo());
        ValoresDeRecusa v = ValoresDeRecusa.de(dataInvalida.valor());
        assertEquals(new BigDecimal("-45.00"), v.valorOriginal()); // valor lido, arredondado
        assertEquals(new BigDecimal("0.00"), v.valorAprovado());
        assertEquals(new BigDecimal("0.00"), v.valorRecusado());
    }

    @Test
    @DisplayName("RN-010: a etapa não tem estado — o estorno não abate nem altera a despesa seguinte do mesmo dia")
    void rn010_estorno_nao_altera_a_despesa_seguinte() {
        DespesaBruta estorno = umaDespesa().posicao(1).id(texto("d-009")).data(texto("2026-07-11"))
                .categoria("transporte_urbano").valor(numero("-45.00")).build();
        DespesaBruta cinquenta = umaDespesa().posicao(2).id(texto("d-020")).data(texto("2026-07-11"))
                .categoria("transporte_urbano").valor(numero("50.00")).build();
        Despesa antes = segue(passos(cinquenta));
        recusa(passos(estorno));
        Despesa depois = segue(passos(cinquenta));
        assertEquals(antes, depois);
        assertEquals(new BigDecimal("50.00"), depois.valor());
    }

    @Test
    @DisplayName("RN-010: a etapa é determinística — a mesma despesa dá sempre o mesmo resultado")
    void rn010_determinismo() {
        DespesaBruta estorno = umaDespesa().valor(numero("-45.005")).build();
        assertEquals(passos(estorno), passos(estorno));
    }

    @Test
    @DisplayName("RN-010: estorno pode ter qualquer categoria; a etapa não olha a categoria (a recusa por categoria é do passo 2)")
    void rn010_independe_da_categoria() {
        for (String categoria : List.of("alimentacao", "transporte_urbano", "hospedagem", "coworking")) {
            DespesaBruta bruta = umaDespesa().categoria(categoria).valor(numero("-10.00")).build();
            assertEquals(Codigo.VALOR_NEGATIVO, recusa(passos(bruta)).codigo(), categoria);
        }
    }

    @Test
    @DisplayName("RN-010: de ponta a ponta com o leitor real, −0,005 lido do JSON vira estorno de −0,01")
    void rn010_lido_do_json() {
        DespesaBruta bruta = despesaComValor("-0.005");
        assertEquals(Codigo.VALOR_NEGATIVO, recusa(passos(bruta)).codigo());
        assertEquals(Optional.of(new BigDecimal("-0.01")),
                ValidacaoDeEstorno.valorDoEstorno(segue(ValidacaoDoValor.validar(
                        segue(ValidacaoDeCampos.validar(bruta))))));
        Bruto lido = bruta.valor();
        assertInstanceOf(Bruto.Numero.class, lido);
    }

    private static DespesaBruta despesaComValor(String valor) {
        return despesaDoJson("\"id\":\"d-1\",\"data\":\"2026-07-11\",\"categoria\":\"transporte_urbano\","
                + "\"valor\":" + valor + ",\"tem_nota_fiscal\":false");
    }
}
