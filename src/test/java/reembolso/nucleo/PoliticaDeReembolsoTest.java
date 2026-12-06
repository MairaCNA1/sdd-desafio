package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * T-031: política por categoria e por centro de custo (RN-014, RN-016, AMB-025 a AMB-028). Os números
 * abaixo são os da tabela da spec 2.0 escritos à mão no teste; a leitura do arquivo real é da T-032.
 */
@Tag("RN-014")
@Tag("RN-009")
@Tag("AMB-025")
@Tag("AMB-026")
@Tag("AMB-028")
class PoliticaDeReembolsoTest {

    private static RegraDeCategoria dia(String limite) {
        return new RegraDeCategoria(new BigDecimal(limite), Periodicidade.DIA);
    }

    private static RegraDeCategoria diaria(String limite) {
        return new RegraDeCategoria(new BigDecimal(limite), Periodicidade.DIARIA);
    }

    private static Map<String, RegraDeCategoria> mapa(Object... paresNomeRegra) {
        Map<String, RegraDeCategoria> mapa = new LinkedHashMap<>();
        for (int i = 0; i < paresNomeRegra.length; i += 2) {
            mapa.put((String) paresNomeRegra[i], (RegraDeCategoria) paresNomeRegra[i + 1]);
        }
        return mapa;
    }

    /** A estrutura do politica-v4.json, escrita à mão. */
    static PoliticaDeReembolso v4() {
        Map<String, Map<String, RegraDeCategoria>> centros = new LinkedHashMap<>();
        centros.put("CC-ENG-PLATAFORMA", mapa(
                "alimentacao", dia("75.00"), "transporte_urbano", dia("80.00"), "hospedagem", diaria("0.00")));
        centros.put("CC-COMERCIAL", mapa(
                "alimentacao", dia("90.00"), "transporte_urbano", dia("150.00"),
                "hospedagem", diaria("400.00"), "representacao", dia("300.00")));
        centros.put("CC-ADM", mapa("alimentacao", dia("45.00"), "transporte_urbano", dia("60.00")));
        return PoliticaDeReembolso.de(
                mapa("alimentacao", dia("60.00"), "transporte_urbano", dia("80.00"), "hospedagem", diaria("250.00")),
                centros, new BigDecimal("1.50"), new BigDecimal("100.00"));
    }

    @Test
    @DisplayName("RN-014: a política v3 é um padrão sem centros e dá 60, 80, 250 e 1,50")
    void v3_sem_centros() {
        PoliticaDeReembolso v3 = PoliticaDeReembolso.v3();
        assertFalse(v3.temCentros());
        assertEquals(Politica.v3(), v3.padrao());
        assertTrue(v3.doCentro("CC-COMERCIAL").isEmpty());
    }

    @Test
    @DisplayName("RN-014: centro cadastrado usa a sua tabela; limites do arquivo, não do código")
    void centro_cadastrado() {
        PoliticaDeReembolso v4 = v4();
        assertTrue(v4.temCentros());
        Politica comercial = v4.doCentro("CC-COMERCIAL").orElseThrow();
        assertEquals(new BigDecimal("90.00"), comercial.limite("alimentacao", false, BigInteger.ONE));
        assertEquals(new BigDecimal("135.00"), comercial.limite("alimentacao", true, BigInteger.ONE));
        assertEquals(new BigDecimal("150.00"), comercial.limite("transporte_urbano", false, BigInteger.ONE));
        assertEquals(new BigDecimal("1200.00"), comercial.limite("hospedagem", false, BigInteger.valueOf(3)));
        assertEquals(new BigDecimal("450.00"), comercial.limite("representacao", true, BigInteger.ONE));
    }

    @Test
    @DisplayName("AMB-025: categoria que o centro não declara cai no padrão (hospedagem de CC-ADM = 250,00)")
    void categoria_nao_declarada_cai_no_padrao() {
        Politica adm = v4().doCentro("CC-ADM").orElseThrow();
        assertEquals(new BigDecimal("250.00"), adm.limite("hospedagem", false, BigInteger.ONE));
        assertEquals(new BigDecimal("45.00"), adm.limite("alimentacao", false, BigInteger.ONE));
        assertFalse(adm.reembolsa("representacao"));
    }

    @Test
    @DisplayName("AMB-026: limite 0,00 declarado pelo centro vale no lugar do padrão e torna a categoria não reembolsável")
    void limite_zero_nao_reembolsavel() {
        Politica eng = v4().doCentro("CC-ENG-PLATAFORMA").orElseThrow();
        assertFalse(eng.reembolsa("hospedagem"));
        assertTrue(eng.regra("hospedagem").isPresent(), "declarada, mas com limite zero");
        assertEquals(new BigDecimal("0.00"), eng.regra("hospedagem").orElseThrow().limite());
        assertTrue(eng.reembolsa("alimentacao"));
        assertEquals(new BigDecimal("75.00"), eng.limite("alimentacao", false, BigInteger.ONE));
    }

    @Test
    @DisplayName("RN-016: representacao só existe onde a política a declara (padrão e outros centros não)")
    void representacao_so_onde_declarada() {
        PoliticaDeReembolso v4 = v4();
        assertTrue(v4.doCentro("CC-COMERCIAL").orElseThrow().reembolsa("representacao"));
        assertTrue(v4.doCentro("CC-COMERCIAL").orElseThrow().reembolsa("REPRESENTACAO"), "sem distinção de caixa");
        assertFalse(v4.padrao().reembolsa("representacao"));
        assertFalse(v4.doCentro("CC-ENG-PLATAFORMA").orElseThrow().reembolsa("representacao"));
    }

    @Test
    @DisplayName("AMB-024: a busca do centro é exata (caixa e espaços) e centro desconhecido não existe")
    void busca_exata() {
        PoliticaDeReembolso v4 = v4();
        assertTrue(v4.doCentro("CC-COMERCIAL").isPresent());
        assertTrue(v4.doCentro("cc-comercial").isEmpty());
        assertTrue(v4.doCentro(" CC-COMERCIAL").isEmpty());
        assertTrue(v4.doCentro("CC-SUPORTE-N2").isEmpty());
        assertEquals(new BigDecimal("60.00"), v4.padrao().limite("alimentacao", false, BigInteger.ONE));
    }

    @Test
    @DisplayName("AMB-023: centro desconhecido ou nulo devolve o padrão; v3 sem arquivo dá 60, 80 e 250")
    void centro_desconhecido_devolve_o_padrao() {
        PoliticaDeReembolso v4 = v4();
        assertEquals(v4.padrao(), v4.paraCentro("CC-SUPORTE-N2"));
        assertEquals(v4.padrao(), v4.paraCentro(null));
        assertEquals(v4.doCentro("CC-ADM").orElseThrow(), v4.paraCentro("CC-ADM"));
        Politica v3 = PoliticaDeReembolso.v3().paraCentro("CC-ENG-PLATAFORMA");
        assertEquals(new BigDecimal("60.00"), v3.limite("alimentacao", false, BigInteger.ONE));
        assertEquals(new BigDecimal("80.00"), v3.limite("transporte_urbano", false, BigInteger.ONE));
        assertEquals(new BigDecimal("250.00"), v3.limite("hospedagem", false, BigInteger.ONE));
    }

    @Test
    @Tag("AMB-037")
    @DisplayName("AMB-037: fator de viagem e limiar de nota são únicos do arquivo e valem para todos os centros")
    void fator_e_limiar_unicos() {
        PoliticaDeReembolso v4 = v4();
        for (String centro : new String[] {"CC-ENG-PLATAFORMA", "CC-COMERCIAL", "CC-ADM"}) {
            Politica p = v4.doCentro(centro).orElseThrow();
            assertEquals(new BigDecimal("1.50"), p.fatorViagem());
            assertEquals(new BigDecimal("100.00"), p.limiarNotaFiscal());
        }
        assertEquals(new BigDecimal("1.50"), v4.padrao().fatorViagem());
    }

    @Test
    @DisplayName("AMB-028: hospedagem deve ser por diária e outra categoria por dia")
    void periodicidade_por_categoria() {
        assertThrows(IllegalArgumentException.class, () -> new Politica(
                mapa("hospedagem", dia("250.00")), new BigDecimal("1.50"), new BigDecimal("100.00")));
        assertThrows(IllegalArgumentException.class, () -> new Politica(
                mapa("alimentacao", diaria("60.00")), new BigDecimal("1.50"), new BigDecimal("100.00")));
        assertThrows(IllegalArgumentException.class, () -> new Politica(
                mapa("representacao", diaria("60.00")), new BigDecimal("1.50"), new BigDecimal("100.00")));
    }

    @Test
    @DisplayName("RN-009: duas categorias que só diferem na caixa, no mesmo bloco, são recusadas")
    void categorias_repetidas_na_caixa() {
        assertThrows(IllegalArgumentException.class, () -> new Politica(
                mapa("alimentacao", dia("60.00"), "ALIMENTACAO", dia("70.00")),
                new BigDecimal("1.50"), new BigDecimal("100.00")));
        Map<String, Map<String, RegraDeCategoria>> centros = Map.of(
                "CC-X", mapa("alimentacao", dia("60.00"), "Alimentacao", dia("70.00")));
        assertThrows(IllegalArgumentException.class, () -> PoliticaDeReembolso.de(
                mapa("alimentacao", dia("60.00")), centros, new BigDecimal("1.50"), new BigDecimal("100.00")));
    }

    @Test
    @DisplayName("Regra: limite negativo ou com três casas é inválido; escala 2 sempre")
    void regra_valida_limite() {
        assertThrows(IllegalArgumentException.class, () -> dia("-0.01"));
        assertThrows(IllegalArgumentException.class, () -> dia("10.005"));
        assertEquals(2, dia("10").limite().scale());
        assertFalse(dia("0").reembolsavel());
        assertTrue(dia("0.01").reembolsavel());
    }

    @Test
    @DisplayName("Política: categoria fora dela lança IllegalArgumentException ao pedir o limite")
    void limite_de_categoria_fora() {
        assertThrows(IllegalArgumentException.class,
                () -> Politica.v3().limite("coworking", false, BigInteger.ONE));
        assertFalse(Politica.v3().reembolsa("coworking"));
    }

    @Test
    @DisplayName("Periodicidade: textos dia e diaria, sem distinção de caixa; outro texto é vazio")
    void periodicidade_texto() {
        assertEquals(Periodicidade.DIA, Periodicidade.de("dia").orElseThrow());
        assertEquals(Periodicidade.DIARIA, Periodicidade.de("DIARIA").orElseThrow());
        assertTrue(Periodicidade.de("mes").isEmpty());
    }
}
