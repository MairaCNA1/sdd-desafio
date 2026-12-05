package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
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
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-008: aviso COMPETENCIA_INCONSISTENTE (parte "aviso" da RN-007). T-013: parte "data da
 * despesa fora do período" (passo 2a, FORA_DA_COMPETENCIA).
 */
@Tag("RN-007")
@Tag("AMB-010")
class Rn007CompetenciaTest {

    private final Processador processador = new Processador(Politica.v3());

    private static EntradaBruta entrada(String competencia, String inicio, String fim) {
        return new EntradaBruta(new Bruto.Texto("c-0417"), new Bruto.Texto(competencia),
                new Bruto.Texto(inicio), new Bruto.Texto(fim), Optional.of(List.of()));
    }

    private static Periodo periodo(String competencia, String inicio, String fim) {
        return new Periodo(YearMonth.parse(competencia), LocalDate.parse(inicio), LocalDate.parse(fim));
    }

    @Test
    @Tag("PD-5")
    @DisplayName("RN-007: competência 2026-07 com fim 2026-08-05 → aviso, e o cálculo segue com o período informado")
    void rn007_fim_em_agosto_gera_aviso_e_segue() {
        ResultadoGeral r = processador.processar(entrada("2026-07", "2026-07-01", "2026-08-05"));

        assertEquals(1, r.avisos().size());
        Aviso aviso = r.avisos().get(0);
        assertEquals(Codigo.COMPETENCIA_INCONSISTENTE, aviso.codigo());
        assertTrue(aviso.descricao().contains("2026-07"), aviso.descricao());
        assertTrue(aviso.descricao().contains("2026-08-05"), aviso.descricao());
        // o cálculo segue com inicio e fim informados, sem corrigi-los
        assertEquals(periodo("2026-07", "2026-07-01", "2026-08-05"), r.periodo());
        assertEquals("c-0417", r.colaboradorId());
    }

    @Test
    @Tag("PD-5")
    @DisplayName("RN-007: competência 2026-07 com período de 10/07 a 20/07 → sem aviso")
    void rn007_periodo_parcial_dentro_do_mes_nao_gera_aviso() {
        ResultadoGeral r = processador.processar(entrada("2026-07", "2026-07-10", "2026-07-20"));
        assertTrue(r.avisos().isEmpty());
        assertEquals(periodo("2026-07", "2026-07-10", "2026-07-20"), r.periodo());
    }

    @ParameterizedTest(name = "competência {0}, período {1} a {2} → sem aviso")
    @DisplayName("RN-007: período dentro do mês de competência (inclusive o mês inteiro e um único dia) → sem aviso")
    @CsvSource({
        "2026-07, 2026-07-01, 2026-07-31",
        "2026-07, 2026-07-15, 2026-07-15",
        "2026-07, 2026-07-01, 2026-07-01",
        "2026-07, 2026-07-31, 2026-07-31",
        "2026-02, 2026-02-01, 2026-02-28",
        "2024-02, 2024-02-01, 2024-02-29"
    })
    void rn007_sem_aviso_quando_o_periodo_esta_no_mes(String competencia, String inicio, String fim) {
        assertTrue(processador.processar(entrada(competencia, inicio, fim)).avisos().isEmpty());
    }

    @ParameterizedTest(name = "competência {0}, período {1} a {2} → aviso")
    @DisplayName("RN-007: inicio ou fim fora do mês de competência → aviso")
    @CsvSource({
        "2026-07, 2026-06-30, 2026-07-31",
        "2026-07, 2026-07-01, 2026-08-01",
        "2026-07, 2026-06-30, 2026-08-05",
        "2026-07, 2026-08-01, 2026-08-31",
        "2026-07, 2026-06-01, 2026-06-30",
        "2025-07, 2026-07-01, 2026-07-31",
        "2026-07, 2027-07-01, 2027-07-31"
    })
    void rn007_aviso_quando_inicio_ou_fim_fora_do_mes(String competencia, String inicio, String fim) {
        ResultadoGeral r = processador.processar(entrada(competencia, inicio, fim));
        assertEquals(1, r.avisos().size(), "um único aviso, mesmo se inicio e fim estiverem fora");
        assertEquals(Codigo.COMPETENCIA_INCONSISTENTE, r.avisos().get(0).codigo());
        assertEquals(periodo(competencia, inicio, fim), r.periodo(), "o período informado é preservado");
    }

    @Test
    @DisplayName("RN-007: exemplo oficial → nenhum aviso (inicio e fim em 2026-07)")
    void rn007_exemplo_oficial_nao_gera_aviso() {
        EntradaBruta bruta = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        Periodo periodo = ValidadorDeArquivo.validar(bruta).periodo();
        assertEquals(periodo("2026-07", "2026-07-01", "2026-07-31"), periodo);
        assertTrue(AvisoDeCompetencia.avaliar(periodo).isEmpty());
    }

    @Test
    @DisplayName("RN-007: o aviso não altera o resto do resultado (vazio, contagens 0, totais 0,00)")
    void rn007_aviso_nao_interfere_nos_totais() {
        ResultadoGeral r = processador.processar(entrada("2026-07", "2026-07-01", "2026-08-05"));
        assertTrue(r.resultados().isEmpty());
        assertEquals(0, r.totais().quantidadeDespesas());
        assertEquals("0.00", r.totais().totalAprovado().toPlainString());
    }

    // ---- T-013: parte "data da despesa" (passo 2a) -----------------------------------------------

    private static final Periodo JULHO = periodo("2026-07", "2026-07-01", "2026-07-31");

    private static Despesa despesaEm(String data, String categoria) {
        DespesaBruta bruta = umaDespesa().data(texto(data)).categoria(categoria).build();
        return assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(bruta)).despesa();
    }

    private static ResultadoDaValidacao passo2a(String data, Periodo periodo) {
        return ValidacaoDeCompetencia.validar(despesaEm(data, "alimentacao"), periodo);
    }

    private static void assertSegue(ResultadoDaValidacao r) {
        assertInstanceOf(ResultadoDaValidacao.Valida.class, r);
    }

    private static Motivo recusa(ResultadoDaValidacao r) {
        return assertInstanceOf(ResultadoDaValidacao.Invalida.class, r).motivo();
    }

    @Test
    @DisplayName("RN-007: d-008 (15/04, \"lançado com atraso\") → FORA_DA_COMPETENCIA")
    void rn007_d008_fora_do_periodo() {
        DespesaBruta d008 = umaDespesa().id(texto("d-008")).data(texto("2026-04-15"))
                .descricao(texto("Almoco - lancado com atraso")).valor(numero("41.00")).build();
        Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(d008)).despesa();
        Motivo m = recusa(ValidacaoDeCompetencia.validar(d, JULHO));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, m.codigo());
        assertTrue(m.descricao().contains("2026-04-15") && m.descricao().contains("2026-07-01")
                && m.descricao().contains("2026-07-31") && m.descricao().contains("posição 1"), m.descricao());
    }

    @Test
    @DisplayName("RN-007: d-014 (31/07) está dentro do período e segue")
    void rn007_d014_dentro_do_periodo() {
        assertSegue(passo2a("2026-07-31", JULHO));
    }

    @ParameterizedTest(name = "data {0} no período 01/07 a 31/07 → {1}")
    @DisplayName("RN-007: as pontas do período valem (01/07 e 31/07); 30/06 e 01/08 são recusadas")
    @CsvSource({
        "2026-06-30, false",
        "2026-07-01, true",
        "2026-07-02, true",
        "2026-07-15, true",
        "2026-07-30, true",
        "2026-07-31, true",
        "2026-08-01, false",
        "2026-04-15, false",
        "2025-07-15, false",
        "2027-07-15, false"
    })
    void rn007_pontas_do_periodo(String data, boolean aceita) {
        ResultadoDaValidacao r = passo2a(data, JULHO);
        if (aceita) {
            assertSegue(r);
        } else {
            assertEquals(Codigo.FORA_DA_COMPETENCIA, recusa(r).codigo());
        }
    }

    @ParameterizedTest(name = "inicio = fim = 15/07, data {0} → {1}")
    @DisplayName("RN-007: inicio igual a fim aceita só aquele dia")
    @CsvSource({"2026-07-14, false", "2026-07-15, true", "2026-07-16, false"})
    void rn007_inicio_igual_a_fim(String data, boolean aceita) {
        Periodo umDia = periodo("2026-07", "2026-07-15", "2026-07-15");
        ResultadoDaValidacao r = passo2a(data, umDia);
        if (aceita) {
            assertSegue(r);
        } else {
            assertEquals(Codigo.FORA_DA_COMPETENCIA, recusa(r).codigo());
        }
    }

    @Test
    @DisplayName("RN-007: o período informado decide, não o mês da competência (período que cruza o mês)")
    void rn007_periodo_informado_decide() {
        Periodo cruza = periodo("2026-07", "2026-06-25", "2026-08-05"); // gera aviso, mas decide a aceitação
        assertSegue(passo2a("2026-06-25", cruza));
        assertSegue(passo2a("2026-08-05", cruza));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, recusa(passo2a("2026-08-06", cruza)).codigo());
        Periodo parcial = periodo("2026-07", "2026-07-10", "2026-07-20");
        assertEquals(Codigo.FORA_DA_COMPETENCIA, recusa(passo2a("2026-07-09", parcial)).codigo());
        assertSegue(passo2a("2026-07-10", parcial));
    }

    @ParameterizedTest(name = "categoria \"{0}\" fora do período → FORA_DA_COMPETENCIA")
    @DisplayName("RN-007/RN-009: fora do período, a competência vem antes da categoria: categoria desconhecida também dá FORA_DA_COMPETENCIA")
    @ValueSource(strings = {"coworking", "alimentação", "alimentacao ", "", "hospedagem", "ALIMENTACAO"})
    @Tag("RN-009")
    void rn007_competencia_antes_da_categoria(String categoria) {
        Motivo m = recusa(ValidacaoDeCompetencia.validar(despesaEm("2026-04-15", categoria), JULHO));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, m.codigo());
    }

    @Test
    @Tag("RN-009")
    @DisplayName("RN-007/RN-009: dentro do período a etapa não recusa categoria desconhecida (isso é do passo 2b)")
    void rn007_dentro_do_periodo_nao_olha_a_categoria() {
        assertSegue(ValidacaoDeCompetencia.validar(despesaEm("2026-07-07", "coworking"), JULHO));
    }

    @Test
    @DisplayName("RN-007: a etapa não altera a despesa que segue nem depende de estado")
    void rn007_nao_altera_a_despesa() {
        Despesa d = despesaEm("2026-07-10", "transporte_urbano");
        assertEquals(d, assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCompetencia.validar(d, JULHO)).despesa());
        recusa(ValidacaoDeCompetencia.validar(despesaEm("2026-04-15", "alimentacao"), JULHO));
        assertEquals(d, assertInstanceOf(ResultadoDaValidacao.Valida.class,
                ValidacaoDeCompetencia.validar(d, JULHO)).despesa());
    }

    @Test
    @DisplayName("RN-007: no exemplo oficial só d-008 está fora do período; as outras 13 passam o passo 2a")
    void rn007_exemplo_oficial_so_d008_fora_do_periodo() {
        EntradaBruta bruta = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        Periodo periodo = ValidadorDeArquivo.validar(bruta).periodo();
        List<String> recusadas = new ArrayList<>();
        for (DespesaBruta b : bruta.despesas().orElseThrow()) {
            Despesa d = assertInstanceOf(ResultadoDaValidacao.Valida.class, ValidacaoDeCampos.validar(b)).despesa();
            if (ValidacaoDeCompetencia.validar(d, periodo) instanceof ResultadoDaValidacao.Invalida) {
                recusadas.add(d.id());
            }
        }
        assertEquals(List.of("d-008"), recusadas);
    }
}
