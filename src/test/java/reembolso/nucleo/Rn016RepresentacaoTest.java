package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * T-031: representação (RN-016, AMB-027) pelo mesmo mecanismo do saldo diário, com a política de
 * {@code CC-COMERCIAL} (300,00 por dia). Cada caso passa pelas passagens A, B e C reais.
 */
@Tag("RN-016")
@Tag("RN-001")
@Tag("AMB-027")
class Rn016RepresentacaoTest {

    private static final Politica COMERCIAL = PoliticaDeReembolsoTest.v4().doCentro("CC-COMERCIAL").orElseThrow();
    private static final Politica PADRAO = PoliticaDeReembolsoTest.v4().padrao();
    private static final String DIA = "2026-07-10";

    private static DespesaBrutaDeTeste despesa(int posicao, String categoria, String valor, String fornecedor) {
        return umaDespesa().posicao(posicao).id(texto("r-" + posicao)).data(texto(DIA)).categoria(categoria)
                .fornecedor(texto(fornecedor)).valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static Decisao decisao(Desfecho d) {
        return assertInstanceOf(Desfecho.Decidida.class, d).decisao();
    }

    @Test
    @DisplayName("RN-016: representacao de 340,00 com nota recebe 300,00 e recusa 40,00 (LIMITE_EXCEDIDO, limite 300,00)")
    void rn016_340() {
        Decisao d = decisao(ElegivelDeTeste.desfechos(COMERCIAL, despesa(1, "representacao", "340.00", "Restaurante A")).get(0));
        assertEquals(new BigDecimal("300.00"), d.valorAprovado());
        assertEquals(new BigDecimal("40.00"), d.valorRecusado());
        assertEquals(Status.APROVADA_PARCIAL, d.status());
        assertEquals(Codigo.LIMITE_EXCEDIDO, d.motivo().orElseThrow().codigo());
        assertEquals(new BigDecimal("300.00"), d.limiteAplicado());
    }

    @Test
    @DisplayName("RN-016: duas de 200,00 no mesmo dia compartilham o saldo: 200,00 e 100,00 (parcial)")
    void rn016_duas_de_200() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(COMERCIAL,
                despesa(1, "representacao", "200.00", "Restaurante A"),
                despesa(2, "representacao", "200.00", "Restaurante B"));
        assertEquals(new BigDecimal("200.00"), decisao(r.get(0)).valorAprovado());
        assertEquals(new BigDecimal("100.00"), decisao(r.get(1)).valorAprovado());
        assertEquals(Codigo.LIMITE_EXCEDIDO, decisao(r.get(1)).motivo().orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-016: terceira despesa do dia depois de esgotar o saldo: SALDO_DIARIO_ESGOTADO")
    void rn016_saldo_esgotado() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(COMERCIAL,
                despesa(1, "representacao", "300.00", "Restaurante A"),
                despesa(2, "representacao", "10.00", "Restaurante B"));
        assertEquals(Codigo.SALDO_DIARIO_ESGOTADO, decisao(r.get(1)).motivo().orElseThrow().codigo());
        assertEquals(new BigDecimal("0.00"), decisao(r.get(1)).valorAprovado());
    }

    @Test
    @DisplayName("RN-016: com em_viagem verdadeiro nas duas o saldo é 450,00 (300,00 × 1,50)")
    void rn016_viagem() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(COMERCIAL,
                despesa(1, "representacao", "200.00", "Restaurante A").emViagem(bool(true)),
                despesa(2, "representacao", "300.00", "Restaurante B").emViagem(bool(true)));
        assertEquals(new BigDecimal("200.00"), decisao(r.get(0)).valorAprovado());
        assertEquals(new BigDecimal("250.00"), decisao(r.get(1)).valorAprovado());
        assertEquals(new BigDecimal("450.00"), decisao(r.get(0)).limiteAplicado());
    }

    @Test
    @DisplayName("RN-016: representacao não consome o saldo de alimentação do mesmo dia")
    void rn016_independente_da_alimentacao() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(COMERCIAL,
                despesa(1, "representacao", "300.00", "Restaurante A"),
                despesa(2, "alimentacao", "90.00", "Restaurante B"));
        assertEquals(new BigDecimal("300.00"), decisao(r.get(0)).valorAprovado());
        assertEquals(new BigDecimal("90.00"), decisao(r.get(1)).valorAprovado());
        assertEquals(Status.APROVADA_INTEGRAL, decisao(r.get(1)).status());
    }

    @Test
    @DisplayName("RN-016: representacao de 190,00 sem nota é recusada por NOTA_FISCAL_AUSENTE (RN-005 vale)")
    void rn016_sem_nota() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(COMERCIAL,
                despesa(1, "representacao", "190.00", "Restaurante A").temNotaFiscal(bool(false)));
        Desfecho.JaRecusada recusada = assertInstanceOf(Desfecho.JaRecusada.class, r.get(0));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusada.recusada().motivo().codigo());
    }

    @Test
    @DisplayName("RN-016 e RN-009: onde a política não declara representacao, ela é CATEGORIA_NAO_REEMBOLSAVEL")
    void rn016_fora_do_comercial() {
        List<Desfecho> r = ElegivelDeTeste.desfechos(PADRAO, despesa(1, "representacao", "50.00", "Restaurante A"));
        Desfecho.JaRecusada recusada = assertInstanceOf(Desfecho.JaRecusada.class, r.get(0));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, recusada.recusada().motivo().codigo());
        Politica eng = PoliticaDeReembolsoTest.v4().doCentro("CC-ENG-PLATAFORMA").orElseThrow();
        r = ElegivelDeTeste.desfechos(eng, despesa(1, "representacao", "50.00", "Restaurante A"));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL,
                assertInstanceOf(Desfecho.JaRecusada.class, r.get(0)).recusada().motivo().codigo());
    }

    @Test
    @DisplayName("RN-016: representacao não é por diária: quantidade_diarias é ignorada")
    void rn016_ignora_quantidade_diarias() {
        Decisao d = decisao(ElegivelDeTeste.desfechos(COMERCIAL,
                despesa(1, "representacao", "100.00", "Restaurante A").quantidadeDiarias(numero("5"))).get(0));
        assertEquals(new BigDecimal("100.00"), d.valorAprovado());
        assertEquals(new BigDecimal("300.00"), d.limiteAplicado());
    }
}
