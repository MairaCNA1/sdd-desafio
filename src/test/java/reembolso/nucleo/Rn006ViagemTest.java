package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-018: passagem B, consistência da condição de viagem (parte conflito). A parte do limite
 * ampliado (90,00, 120,00, 375,00) entra neste mesmo teste na T-019. Cada caso passa antes pela
 * passagem A real, porque o grupo só vale para as despesas que sobreviveram a ela.
 */
@Tag("RN-006")
@Tag("AMB-007")
@Tag("AMB-009")
class Rn006ViagemTest {

    private static final Periodo JULHO = new Periodo(
            YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

    private static List<AvaliacaoDaDespesa> passagemB(DespesaBrutaDeTeste... despesas) {
        List<DespesaBruta> brutas = new ArrayList<>();
        for (DespesaBrutaDeTeste d : despesas) {
            brutas.add(d.build());
        }
        return passagemB(brutas);
    }

    private static List<AvaliacaoDaDespesa> passagemB(List<DespesaBruta> brutas) {
        List<AvaliacaoDaDespesa> daA = new PassagemA(JULHO, Politica.v3()).avaliar(brutas);
        return new PassagemB().avaliar(daA);
    }

    /** Alimentação em 03/07, 20,00 (cada despesa tem valor próprio para não ser duplicata). */
    private static DespesaBrutaDeTeste alimentacao(int posicao, String id, String valor) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto("2026-07-03")).categoria("alimentacao")
                .valor(numero(valor)).temNotaFiscal(bool(true));
    }

    private static DespesaBrutaDeTeste viagem(DespesaBrutaDeTeste d, boolean emViagem) {
        return d.emViagem(bool(emViagem));
    }

    private static Motivo recusa(AvaliacaoDaDespesa a) {
        AvaliacaoDaDespesa.Recusada r = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, a);
        return r.motivo();
    }

    private static void assertViagemInconsistente(AvaliacaoDaDespesa a) {
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, recusa(a).codigo());
    }

    private static void assertSegue(AvaliacaoDaDespesa a) {
        assertInstanceOf(AvaliacaoDaDespesa.Elegivel.class, a);
    }

    // ---- conflito ----------------------------------------------------------------------------

    @Test
    @DisplayName("RN-006: duas despesas de alimentação no mesmo dia, uma com em_viagem verdadeiro e outra falso → ambas VIAGEM_INCONSISTENTE")
    void rn006_conflito_verdadeiro_e_falso() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true), viagem(alimentacao(2, "d-002", "38.00"), false));
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
    }

    @Test
    @DisplayName("RN-006: d-001 verdadeiro e d-002 ausente (vale falso) → ambas VIAGEM_INCONSISTENTE; outra data não é afetada")
    void rn006_conflito_verdadeiro_e_ausente() {
        DespesaBrutaDeTeste outraData = alimentacao(3, "d-006", "54.90").data(texto("2026-07-09"));
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true), alimentacao(2, "d-002", "38.00"), outraData);
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
        assertSegue(r.get(2));
    }

    @Test
    @DisplayName("RN-006: conflito detectado também quando a divergente vem depois no arquivo (e a primeira vem antes)")
    void rn006_conflito_independe_da_posicao() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "b", "11.00"), true),
                alimentacao(3, "c", "12.00").data(texto("2026-07-04")),
                viagem(alimentacao(4, "d", "13.00"), false));
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
        assertSegue(r.get(2));
        assertViagemInconsistente(r.get(3));
    }

    @Test
    @DisplayName("RN-006: a divergente primeiro e as concordantes depois: o grupo inteiro é recusado")
    void rn006_divergente_primeiro() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), false),
                viagem(alimentacao(2, "b", "11.00"), true),
                viagem(alimentacao(3, "c", "12.00"), true));
        r.forEach(Rn006ViagemTest::assertViagemInconsistente);
    }

    @Test
    @DisplayName("RN-006: grupo em que todas concordam segue: todas verdadeiras, todas falsas, todas ausentes, uma só")
    void rn006_grupo_coerente_segue() {
        passagemB(viagem(alimentacao(1, "a", "10.00"), true), viagem(alimentacao(2, "b", "11.00"), true))
                .forEach(Rn006ViagemTest::assertSegue);
        passagemB(viagem(alimentacao(1, "a", "10.00"), false), viagem(alimentacao(2, "b", "11.00"), false))
                .forEach(Rn006ViagemTest::assertSegue);
        passagemB(alimentacao(1, "a", "10.00"), alimentacao(2, "b", "11.00")).forEach(Rn006ViagemTest::assertSegue);
        passagemB(alimentacao(1, "a", "10.00"), viagem(alimentacao(2, "b", "11.00"), false))
                .forEach(Rn006ViagemTest::assertSegue);
        passagemB(viagem(alimentacao(1, "a", "10.00"), true)).forEach(Rn006ViagemTest::assertSegue);
    }

    @Test
    @DisplayName("RN-006: despesa recusada antes do passo 5 (falta de nota) não entra no grupo e não gera conflito nas demais")
    void rn006_recusada_antes_nao_entra_no_grupo() {
        DespesaBrutaDeTeste semNota = viagem(alimentacao(2, "b", "150.00"), false).temNotaFiscal(bool(false));
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true), semNota, viagem(alimentacao(3, "c", "12.00"), true));
        assertSegue(r.get(0));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, recusa(r.get(1)).codigo());
        assertSegue(r.get(2));
    }

    @Test
    @DisplayName("RN-008/RN-006: uma duplicata (recusada no passo 4) com em_viagem diferente não entra no grupo")
    void rn006_duplicata_nao_entra_no_grupo() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true), viagem(alimentacao(2, "b", "10.00"), false));
        assertSegue(r.get(0));
        assertEquals(Codigo.DUPLICATA, recusa(r.get(1)).codigo());
    }

    @Test
    @DisplayName("RN-006: id repetido, categoria desconhecida e fora do período também ficam fora do grupo")
    void rn006_outras_recusas_ficam_fora_do_grupo() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "a", "11.00"), false),
                viagem(alimentacao(3, "c", "12.00"), true),
                viagem(alimentacao(4, "d", "13.00"), false).data(texto("2026-04-15")));
        assertSegue(r.get(0));
        assertEquals(Codigo.DADOS_INVALIDOS, recusa(r.get(1)).codigo());
        assertSegue(r.get(2));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, recusa(r.get(3)).codigo());
    }

    @Test
    @DisplayName("RN-006: categorias diferentes no mesmo dia não conflitam")
    void rn006_categorias_diferentes_nao_conflitam() {
        DespesaBrutaDeTeste taxi = umaDespesa().posicao(2).id(texto("t")).data(texto("2026-07-03"))
                .categoria("transporte_urbano").valor(numero("30.00")).temNotaFiscal(bool(true))
                .emViagem(bool(false));
        List<AvaliacaoDaDespesa> r = passagemB(viagem(alimentacao(1, "a", "10.00"), true), taxi);
        r.forEach(Rn006ViagemTest::assertSegue);
    }

    @Test
    @DisplayName("RN-006: datas diferentes na mesma categoria não conflitam")
    void rn006_datas_diferentes_nao_conflitam() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "b", "10.00"), false).data(texto("2026-07-04")));
        r.forEach(Rn006ViagemTest::assertSegue);
    }

    @Test
    @DisplayName("RN-006/RN-009: a categoria do grupo é a normalizada: ALIMENTACAO e alimentacao são o mesmo grupo")
    void rn006_categoria_normalizada_no_grupo() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                viagem(alimentacao(2, "b", "11.00"), false).categoria("ALIMENTACAO"));
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
    }

    @Test
    @DisplayName("RN-006: a regra vale para qualquer categoria: duas hospedagens do mesmo dia divergentes são recusadas")
    void rn006_hospedagem_tambem() {
        DespesaBrutaDeTeste a = umaDespesa().posicao(1).id(texto("h1")).data(texto("2026-07-14"))
                .categoria("hospedagem").valor(numero("200.00")).temNotaFiscal(bool(true)).emViagem(bool(true));
        DespesaBrutaDeTeste b = umaDespesa().posicao(2).id(texto("h2")).data(texto("2026-07-14"))
                .categoria("hospedagem").valor(numero("210.00")).temNotaFiscal(bool(true));
        List<AvaliacaoDaDespesa> r = passagemB(a, b);
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
    }

    // ---- o que a passagem entrega ------------------------------------------------------------

    @Test
    @DisplayName("RN-006: a descrição cita os id de todas as despesas do grupo; o motivo é um só por despesa")
    void rn006_descricao_cita_os_ids() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true),
                viagem(alimentacao(2, "d-002", "38.00"), false),
                viagem(alimentacao(3, "d-099", "5.00"), true));
        for (AvaliacaoDaDespesa a : r) {
            String descricao = recusa(a).descricao();
            assertTrue(descricao.contains("d-001") && descricao.contains("d-002") && descricao.contains("d-099"),
                    descricao);
        }
    }

    @Test
    @DisplayName("RN-006: a saída tem o mesmo tamanho e a mesma ordem; as despesas já recusadas passam intactas")
    void rn006_ordem_e_passagem_das_recusadas() {
        List<DespesaBruta> brutas = new ArrayList<>();
        brutas.add(viagem(alimentacao(1, "a", "10.00"), true).build());
        brutas.add(alimentacao(2, "b", "11.00").categoria("coworking").build());
        brutas.add(viagem(alimentacao(3, "c", "12.00"), false).build());
        List<AvaliacaoDaDespesa> daA = new PassagemA(JULHO, Politica.v3()).avaliar(brutas);
        List<AvaliacaoDaDespesa> daB = new PassagemB().avaliar(daA);
        assertEquals(List.of(1, 2, 3), daB.stream().map(AvaliacaoDaDespesa::posicao).toList());
        assertSame(daA.get(1), daB.get(1));
        assertViagemInconsistente(daB.get(0));
        assertViagemInconsistente(daB.get(2));
    }

    @Test
    @DisplayName("RN-006: a recusa por viagem traz a despesa lida (id, data, em_viagem) e a bruta")
    void rn006_recusa_traz_a_despesa_lida() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "d-001", "72.50"), true), viagem(alimentacao(2, "d-002", "38.00"), false));
        AvaliacaoDaDespesa.Recusada primeira = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, r.get(0));
        assertEquals("d-001", primeira.lida().orElseThrow().id());
        assertTrue(primeira.lida().orElseThrow().emViagem());
        assertEquals(1, primeira.bruta().posicao());
    }

    @Test
    @DisplayName("RN-006: sem estado: mesma entrada, mesmo resultado; lista vazia dá lista vazia")
    void rn006_sem_estado() {
        List<DespesaBruta> brutas = List.of(
                viagem(alimentacao(1, "a", "10.00"), true).build(), viagem(alimentacao(2, "b", "11.00"), false).build());
        assertEquals(passagemB(brutas), passagemB(brutas));
        assertTrue(new PassagemB().avaliar(List.of()).isEmpty());
    }

    @Test
    @DisplayName("RN-006: o texto de descricao e fornecedor nunca vira condição de viagem (AMB-007)")
    void rn006_nada_e_deduzido() {
        DespesaBrutaDeTeste hotel = alimentacao(1, "a", "10.00").descricao(texto("viagem a trabalho")).fornecedor(texto("Hotel"));
        DespesaBrutaDeTeste cafe = alimentacao(2, "b", "11.00").descricao(texto("cafe do hotel"));
        List<AvaliacaoDaDespesa> r = passagemB(hotel, cafe);
        r.forEach(Rn006ViagemTest::assertSegue);
        assertEquals(false, ((AvaliacaoDaDespesa.Elegivel) r.get(0)).despesa().emViagem());
    }

    @Test
    @DisplayName("RN-006: em_viagem com tipo errado é DADOS_INVALIDOS (passagem A) e fica fora do grupo")
    void rn006_em_viagem_invalido_fica_fora() {
        List<AvaliacaoDaDespesa> r = passagemB(
                viagem(alimentacao(1, "a", "10.00"), true),
                alimentacao(2, "b", "11.00").emViagem(texto("sim")));
        assertSegue(r.get(0));
        assertEquals(Codigo.DADOS_INVALIDOS, recusa(r.get(1)).codigo());
    }

    @Test
    @DisplayName("RN-006: o exemplo oficial, sem o campo, não tem conflito: tudo que passou na passagem A segue")
    void rn006_exemplo_oficial_sem_conflito() {
        EntradaBruta bruta = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        Entrada entrada = ValidadorDeArquivo.validar(bruta);
        List<AvaliacaoDaDespesa> daA = new PassagemA(entrada.periodo(), Politica.v3()).avaliar(entrada.despesas());
        assertEquals(daA, new PassagemB().avaliar(daA));
    }

    @Test
    @DisplayName("RN-006: lido do JSON, d-001 com em_viagem true e d-002 sem o campo → ambas VIAGEM_INCONSISTENTE")
    void rn006_lido_do_json() {
        String json = "{\"despesas\":["
                + "{\"id\":\"d-001\",\"data\":\"2026-07-03\",\"categoria\":\"alimentacao\",\"valor\":72.50,"
                + "\"tem_nota_fiscal\":true,\"em_viagem\":true},"
                + "{\"id\":\"d-002\",\"data\":\"2026-07-03\",\"categoria\":\"alimentacao\",\"valor\":38.00,"
                + "\"tem_nota_fiscal\":true}]}";
        List<DespesaBruta> brutas = LeitorDeEntrada
                .ler(json.getBytes(java.nio.charset.StandardCharsets.UTF_8)).despesas().orElseThrow();
        List<AvaliacaoDaDespesa> r = passagemB(brutas);
        assertViagemInconsistente(r.get(0));
        assertViagemInconsistente(r.get(1));
        assertEquals(Bruto.AUSENTE, brutas.get(1).emViagem());
    }
}
