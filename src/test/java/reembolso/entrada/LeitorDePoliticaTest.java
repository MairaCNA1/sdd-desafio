package reembolso.entrada;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import reembolso.nucleo.Politica;
import reembolso.nucleo.PoliticaDeReembolso;

/**
 * T-032: leitor do arquivo de política (spec 2.0, seção 4.3, RN-012, RN-014, AMB-028, AMB-036,
 * AMB-038). Os limites esperados do arquivo real são os da tabela da spec, escritos à mão.
 */
@Tag("RN-014")
@Tag("RN-012")
@Tag("AMB-036")
class LeitorDePoliticaTest {

    private static final Path REAL = Path.of("exemplos", "envelope", "politica-v4.json");

    private static final String BASE = """
            {"versao":"v4","vigencia":"2026-07-01","moeda_base":"BRL",
             "padrao":{"alimentacao":{"limite":60.00,"periodicidade":"dia"},
                       "hospedagem":{"limite":250.00,"periodicidade":"diaria"}},
             "nota_fiscal_obrigatoria_acima_de":100.00,"acrescimo_em_viagem_percentual":50}
            """;

    private static PoliticaDeReembolso ler(String json) {
        return LeitorDePolitica.ler(json.getBytes(StandardCharsets.UTF_8));
    }

    private static void invalido(String json) {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> ler(json), json);
        assertTrue(e.getMessage().startsWith("Arquivo de política"), e.getMessage());
    }

    /** Troca um trecho do JSON base. */
    private static String base(String de, String para) {
        assertTrue(BASE.contains(de), "trecho não encontrado: " + de);
        return BASE.replace(de, para);
    }

    private static BigDecimal limite(Politica p, String categoria, boolean viagem, int diarias) {
        return p.limite(categoria, viagem, BigInteger.valueOf(diarias));
    }

    @Test
    @DisplayName("RN-014: o politica-v4.json real dá os limites da tabela da spec")
    void arquivo_real() {
        PoliticaDeReembolso v4 = LeitorDePolitica.ler(REAL);
        assertTrue(v4.temCentros());
        Politica padrao = v4.padrao();
        assertEquals(new BigDecimal("60.00"), limite(padrao, "alimentacao", false, 1));
        assertEquals(new BigDecimal("80.00"), limite(padrao, "transporte_urbano", false, 1));
        assertEquals(new BigDecimal("250.00"), limite(padrao, "hospedagem", false, 1));
        assertEquals(new BigDecimal("1.50"), padrao.fatorViagem());
        assertEquals(new BigDecimal("100.00"), padrao.limiarNotaFiscal());

        Politica eng = v4.doCentro("CC-ENG-PLATAFORMA").orElseThrow();
        assertEquals(new BigDecimal("75.00"), limite(eng, "alimentacao", false, 1));
        assertEquals(new BigDecimal("80.00"), limite(eng, "transporte_urbano", false, 1));
        assertFalse(eng.reembolsa("hospedagem"));
        assertFalse(eng.reembolsa("representacao"));

        Politica comercial = v4.doCentro("CC-COMERCIAL").orElseThrow();
        assertEquals(new BigDecimal("90.00"), limite(comercial, "alimentacao", false, 1));
        assertEquals(new BigDecimal("150.00"), limite(comercial, "transporte_urbano", false, 1));
        assertEquals(new BigDecimal("400.00"), limite(comercial, "hospedagem", false, 1));
        assertEquals(new BigDecimal("300.00"), limite(comercial, "representacao", false, 1));

        Politica adm = v4.doCentro("CC-ADM").orElseThrow();
        assertEquals(new BigDecimal("45.00"), limite(adm, "alimentacao", false, 1));
        assertEquals(new BigDecimal("60.00"), limite(adm, "transporte_urbano", false, 1));
        assertEquals(new BigDecimal("250.00"), limite(adm, "hospedagem", false, 1), "cai no padrão");
        assertTrue(v4.doCentro("CC-SUPORTE-N2").isEmpty());
    }

    @Test
    @DisplayName("RN-014: política mínima sem centros_custo vale; centros_custo vazio também")
    void sem_centros() {
        assertFalse(ler(BASE).temCentros());
        assertFalse(ler(base("\"nota_fiscal", "\"centros_custo\":{},\"nota_fiscal")).temCentros());
    }

    @Test
    @Tag("AMB-038")
    @DisplayName("AMB-038: observacao, vigencia e campos desconhecidos não alteram o cálculo")
    void campos_informativos_e_desconhecidos() {
        PoliticaDeReembolso a = ler(BASE);
        PoliticaDeReembolso b = ler(base("\"versao\":\"v4\"", "\"versao\":\"outra\",\"extra\":[1,2],\"fonte\":null")
                .replace("2026-07-01", "2030-01-31")
                .replace("\"limite\":60.00,", "\"limite\":60.00,\"observacao\":\"x\","));
        assertEquals(a.padrao(), b.padrao());
    }

    @Test
    @Tag("RN-006")
    @DisplayName("RN-006: o percentual vira fator (50 → 1,50; 0 → 1,00; 100 → 2,00)")
    void percentual_vira_fator() {
        assertEquals(new BigDecimal("1.50"), ler(BASE).padrao().fatorViagem());
        assertEquals(new BigDecimal("1.00"), ler(base("percentual\":50", "percentual\":0")).padrao().fatorViagem());
        assertEquals(new BigDecimal("2.00"), ler(base("percentual\":50", "percentual\":100")).padrao().fatorViagem());
    }

    @Test
    @Tag("AMB-039")
    @DisplayName("AMB-039: limite escrito como 60, 60.5 e 60.00 vale; 60.000 e percentual 50.0 ou 5E1 não")
    void inteiro_e_duas_casas_pelo_texto() {
        assertEquals(new BigDecimal("60.00"),
                limite(ler(base("\"limite\":60.00", "\"limite\":60")).padrao(), "alimentacao", false, 1));
        assertEquals(new BigDecimal("60.50"),
                limite(ler(base("\"limite\":60.00", "\"limite\":60.5")).padrao(), "alimentacao", false, 1));
        invalido(base("\"limite\":60.00", "\"limite\":60.000"));
        invalido(base("percentual\":50", "percentual\":50.0"));
        invalido(base("percentual\":50", "percentual\":5E1"));
        invalido(base("acima_de\":100.00", "acima_de\":100.000"));
    }

    @Test
    @Tag("AMB-024")
    @DisplayName("AMB-024: centros CC-A e cc-a no mesmo arquivo são centros distintos e válidos")
    void centros_que_so_diferem_na_caixa() {
        PoliticaDeReembolso p = ler(base("\"nota_fiscal", "\"centros_custo\":{\"CC-A\":{\"alimentacao\":"
                + "{\"limite\":10,\"periodicidade\":\"dia\"}},\"cc-a\":{\"alimentacao\":"
                + "{\"limite\":20,\"periodicidade\":\"dia\"}}},\"nota_fiscal"));
        assertEquals(new BigDecimal("10.00"), limite(p.doCentro("CC-A").orElseThrow(), "alimentacao", false, 1));
        assertEquals(new BigDecimal("20.00"), limite(p.doCentro("cc-a").orElseThrow(), "alimentacao", false, 1));
        assertTrue(p.doCentro("Cc-A").isEmpty());
    }

    @Test
    @DisplayName("RN-012: limiar negativo, limiar de tamanho extremo e moeda_base não textual")
    void outros_invalidos() {
        invalido(base("acima_de\":100.00", "acima_de\":-100.00"));
        invalido(base("acima_de\":100.00", "acima_de\":1e5000"));
        invalido(base("\"moeda_base\":\"BRL\"", "\"moeda_base\":1"));
    }

    @ParameterizedTest(name = "[{index}] inválido: {0}")
    @ValueSource(strings = {
            "moeda_base\":\"BRL\"|moeda_base\":\"USD\"",
            "moeda_base\":\"BRL\"|moeda_base\":\"brl\"",
            "moeda_base\":\"BRL\",|",
            "\"versao\":\"v4\",|",
            "\"vigencia\":\"2026-07-01\",|",
            "\"vigencia\":\"2026-07-01\"|\"vigencia\":\"2026-02-30\"",
            "\"vigencia\":\"2026-07-01\"|\"vigencia\":\"01/07/2026\"",
            "\"vigencia\":\"2026-07-01\"|\"vigencia\":20260701",
            "\"limite\":60.00|\"limite\":-1",
            "\"limite\":60.00|\"limite\":60.005",
            "\"limite\":60.00|\"limite\":\"60\"",
            "\"limite\":60.00|\"limite\":null",
            "\"limite\":60.00,|",
            "\"periodicidade\":\"dia\"|\"periodicidade\":\"semana\"",
            "\"periodicidade\":\"dia\"|\"periodicidade\":1",
            "\"periodicidade\":\"dia\"}|}",
            "\"periodicidade\":\"diaria\"|\"periodicidade\":\"dia\"",
            "\"alimentacao\":{\"limite\":60.00,\"periodicidade\":\"dia\"}|\"alimentacao\":{\"limite\":60.00,\"periodicidade\":\"diaria\"}",
            "\"alimentacao\":{\"limite\":60.00,\"periodicidade\":\"dia\"}|\"alimentacao\":5",
            "\"alimentacao\":{\"limite\":60.00,\"periodicidade\":\"dia\"}|\"alimentacao\":{\"limite\":60.00,\"periodicidade\":\"dia\"},\"ALIMENTACAO\":{\"limite\":1,\"periodicidade\":\"dia\"}",
            "\"nota_fiscal_obrigatoria_acima_de\":100.00|\"nota_fiscal_obrigatoria_acima_de\":0",
            "\"nota_fiscal_obrigatoria_acima_de\":100.00|\"nota_fiscal_obrigatoria_acima_de\":100.005",
            "\"nota_fiscal_obrigatoria_acima_de\":100.00,|",
            "percentual\":50|percentual\":50.5",
            "percentual\":50|percentual\":-1",
            "percentual\":50|percentual\":\"50\"",
            "\"acrescimo_em_viagem_percentual\":50|\"x\":1"
    })
    void formato_invalido(String par) {
        String[] partes = par.split("\\|", -1);
        invalido(base(partes[0], partes[1]));
    }

    @Test
    @DisplayName("RN-012: raiz, padrao ou centros_custo com tipo errado, e padrao ausente")
    void estruturas_invalidas() {
        invalido("[]");
        invalido("5");
        invalido("\"texto\"");
        invalido(base("\"padrao\":{", "\"padrao\":[],\"x\":{"));
        invalido(base("\"padrao\":{", "\"padrao_\":{"));
        invalido(base("\"nota_fiscal", "\"centros_custo\":[],\"nota_fiscal"));
        invalido(base("\"nota_fiscal", "\"centros_custo\":null,\"nota_fiscal"));
        invalido(base("\"nota_fiscal", "\"centros_custo\":{\"CC-A\":7},\"nota_fiscal"));
    }

    @Test
    @Tag("AMB-028")
    @DisplayName("AMB-028: hospedagem por dia e centro com categoria repetida na caixa são recusados")
    void regras_do_centro_invalidas() {
        invalido(base("\"nota_fiscal", "\"centros_custo\":{\"CC-A\":{\"hospedagem\":"
                + "{\"limite\":1,\"periodicidade\":\"dia\"}}},\"nota_fiscal"));
        invalido(base("\"nota_fiscal", "\"centros_custo\":{\"CC-A\":{\"representacao\":"
                + "{\"limite\":1,\"periodicidade\":\"diaria\"}}},\"nota_fiscal"));
        invalido(base("\"nota_fiscal", "\"centros_custo\":{\"CC-A\":{\"representacao\":"
                + "{\"limite\":1,\"periodicidade\":\"dia\"},\"Representacao\":"
                + "{\"limite\":2,\"periodicidade\":\"dia\"}}},\"nota_fiscal"));
    }

    @Test
    @DisplayName("RN-012: chave repetida, JSON ilegível, vazio, texto depois do JSON e número extremo")
    void json_ilegivel() {
        invalido(base("\"versao\":\"v4\"", "\"versao\":\"v4\",\"versao\":\"v5\""));
        invalido(base("\"periodicidade\":\"dia\"", "\"periodicidade\":\"dia\",\"limite\":1"));
        invalido("");
        invalido("{");
        invalido(BASE + " {}");
        invalido(base("\"limite\":60.00", "\"limite\":1e5000"));
        invalido(base("percentual\":50", "percentual\":1e5000"));
        invalido(base("\"limite\":60.00", "\"limite\":" + "9".repeat(1100)));
    }

    @Test
    @DisplayName("RN-012: arquivo em UTF-8 inválido é recusado e a marca BOM é aceita")
    void utf8() {
        assertThrows(ErroDeEntrada.class, () -> LeitorDePolitica.ler(new byte[] {'{', (byte) 0xFF, '}'}));
        byte[] json = BASE.getBytes(StandardCharsets.UTF_8);
        byte[] comBom = new byte[json.length + 3];
        comBom[0] = (byte) 0xEF;
        comBom[1] = (byte) 0xBB;
        comBom[2] = (byte) 0xBF;
        System.arraycopy(json, 0, comBom, 3, json.length);
        assertEquals(ler(BASE).padrao(), LeitorDePolitica.ler(comBom).padrao());
    }

    @Test
    @DisplayName("RN-012: arquivo inexistente ou diretório → ErroDeEntrada legível")
    void arquivo_inexistente(@TempDir Path pasta) {
        ErroDeEntrada e = assertThrows(ErroDeEntrada.class, () -> LeitorDePolitica.ler(pasta.resolve("nao-existe.json")));
        assertTrue(e.getMessage().contains("não encontrado"), e.getMessage());
        assertThrows(ErroDeEntrada.class, () -> LeitorDePolitica.ler(pasta));
    }
}
