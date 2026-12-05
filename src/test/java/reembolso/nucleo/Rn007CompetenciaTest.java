package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reembolso.entrada.Bruto;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-008: aviso COMPETENCIA_INCONSISTENTE (parte "aviso" da RN-007). A parte "data da despesa
 * fora do período" vem na T-013.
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
}
