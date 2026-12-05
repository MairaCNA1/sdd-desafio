package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-016: passo 4, duplicatas. A etapa é testada isolada ({@link RegistroDeDuplicatas}) e encadeada
 * depois dos passos 1 a 3, com um encadeamento local do teste; a lista única de etapas da passagem A
 * é da T-017.
 */
@Tag("RN-008")
@Tag("AMB-011")
class Rn008DuplicatasTest {

    private static final Politica POLITICA = Politica.v3();
    private static final Periodo JULHO = new Periodo(
            YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

    /** Passos 1b, 1a, 1c, 1d, 2a, 2b, 3 e 4, nesta ordem, para cada despesa; vazio = segue. */
    private static Map<Integer, Optional<Codigo>> cadeia(List<DespesaBruta> brutas) {
        RegistroDeIds ids = new RegistroDeIds();
        RegistroDeDuplicatas duplicatas = new RegistroDeDuplicatas();
        Map<Integer, Optional<Codigo>> resultado = new TreeMap<>();
        for (DespesaBruta b : brutas) {
            resultado.put(b.posicao(), codigoDaRecusa(b, ids, duplicatas));
        }
        return resultado;
    }

    private static Optional<Codigo> codigoDaRecusa(DespesaBruta b, RegistroDeIds ids, RegistroDeDuplicatas dup) {
        Optional<Motivo> repetido = ids.registrar(b);
        if (repetido.isPresent()) {
            return Optional.of(repetido.get().codigo());
        }
        ResultadoDaValidacao r = ValidacaoDeCampos.validar(b);
        if (r instanceof ResultadoDaValidacao.Valida v) {
            r = ValidacaoDoValor.validar(v.despesa());
        }
        if (r instanceof ResultadoDaValidacao.Valida v) {
            r = ValidacaoDeEstorno.validar(v.despesa());
        }
        if (r instanceof ResultadoDaValidacao.Valida v) {
            r = ValidacaoDeCompetencia.validar(v.despesa(), JULHO);
        }
        if (r instanceof ResultadoDaValidacao.Valida v) {
            r = ValidacaoDeCategoria.validar(v.despesa());
        }
        if (r instanceof ResultadoDaValidacao.Valida v) {
            r = ValidacaoDeNotaFiscal.validar(v.despesa(), POLITICA);
        }
        if (r instanceof ResultadoDaValidacao.Invalida i) {
            return Optional.of(i.motivo().codigo());
        }
        Despesa d = ((ResultadoDaValidacao.Valida) r).despesa();
        return dup.registrar(d).map(Motivo::codigo);
    }

    private static DespesaBrutaDeTeste cafe(int posicao, String id) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto("2026-07-09"))
                .categoria("alimentacao").fornecedor(texto("Padaria Sol")).descricao(texto("Cafe da manha"))
                .valor(numero("54.90")).temNotaFiscal(bool(true));
    }

    private static Despesa despesa(DespesaBruta bruta) {
        return ((ResultadoDaValidacao.Valida) ValidacaoDeCampos.validar(bruta)).despesa();
    }

    private static Optional<Motivo> passo4(RegistroDeDuplicatas registro, DespesaBrutaDeTeste b) {
        return registro.registrar(despesa(b.build()));
    }

    // ---- RN-008: critério da chave -----------------------------------------------------------

    @Test
    @DisplayName("RN-008: d-006 + d-007 idênticas → a segunda é DUPLICATA e cita a primeira")
    void rn008_d006_d007() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        Motivo m = passo4(registro, cafe(2, "d-007")).orElseThrow();
        assertEquals(Codigo.DUPLICATA, m.codigo());
        assertTrue(m.descricao().contains("d-006") && m.descricao().contains("posição 1")
                && m.descricao().contains("posição 2"), m.descricao());
    }

    @Test
    @DisplayName("RN-008: a terceira ocorrência idêntica também é DUPLICATA, da primeira")
    void rn008_terceira_ocorrencia() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        Motivo segunda = passo4(registro, cafe(2, "d-007")).orElseThrow();
        Motivo terceira = passo4(registro, cafe(3, "d-015")).orElseThrow();
        assertEquals(Codigo.DUPLICATA, segunda.codigo());
        assertEquals(Codigo.DUPLICATA, terceira.codigo());
        assertTrue(terceira.descricao().contains("d-006") && !terceira.descricao().contains("d-007"),
                terceira.descricao());
    }

    @Test
    @DisplayName("RN-008: fornecedor diferente → não é duplicata")
    void rn008_fornecedor_diferente() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        assertTrue(passo4(registro, cafe(2, "d-007").fornecedor(texto("Padaria Lua"))).isEmpty());
    }

    @Test
    @DisplayName("RN-008: valor 54,91 no lugar de 54,90 → não é duplicata")
    void rn008_valor_diferente() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        assertTrue(passo4(registro, cafe(2, "d-007").valor(numero("54.91"))).isEmpty());
    }

    @Test
    @DisplayName("RN-008: data, categoria ou descrição diferentes → não é duplicata")
    void rn008_outros_campos_da_chave() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        assertTrue(passo4(registro, cafe(2, "d-007").data(texto("2026-07-10"))).isEmpty());
        assertTrue(passo4(registro, cafe(3, "d-008").categoria("transporte_urbano")).isEmpty());
        assertTrue(passo4(registro, cafe(4, "d-009").descricao(texto("Almoco"))).isEmpty());
    }

    @Test
    @DisplayName("RN-008: texto exato em fornecedor e descrição: caixa e espaço no fim diferenciam")
    void rn008_comparacao_exata_de_texto() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        assertTrue(passo4(registro, cafe(2, "d-007").descricao(texto("cafe da manha"))).isEmpty());
        assertTrue(passo4(registro, cafe(3, "d-008").descricao(texto("Cafe da manha "))).isEmpty());
        assertTrue(passo4(registro, cafe(4, "d-009").fornecedor(texto("padaria sol"))).isEmpty());
        assertTrue(passo4(registro, cafe(5, "d-010").fornecedor(texto(" Padaria Sol"))).isEmpty());
    }

    @Test
    @DisplayName("RN-008: fornecedor e descrição ausentes valem vazio: ausente e \"\" são o mesmo, e duplicam")
    void rn008_ausente_vale_vazio() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        DespesaBrutaDeTeste semTextos = umaDespesa().posicao(1).id(texto("d-020")).valor(numero("10.00"))
                .fornecedor(Bruto.AUSENTE).descricao(Bruto.AUSENTE);
        assertTrue(passo4(registro, semTextos).isEmpty());
        DespesaBrutaDeTeste vazios = umaDespesa().posicao(2).id(texto("d-021")).valor(numero("10.00"))
                .fornecedor(texto("")).descricao(texto(""));
        assertEquals(Codigo.DUPLICATA, passo4(registro, vazios).orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-008: o valor entra arredondado: 54,904 e 54,90 são o mesmo valor; 54,905 é 54,91")
    void rn008_valor_apos_arredondamento() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        assertEquals(Codigo.DUPLICATA,
                passo4(registro, cafe(2, "d-007").valor(numero("54.904"))).orElseThrow().codigo());
        assertTrue(passo4(registro, cafe(3, "d-008").valor(numero("54.905"))).isEmpty());
        assertEquals(Codigo.DUPLICATA,
                passo4(registro, cafe(4, "d-009").valor(numero("54.91"))).orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-008: a escala do valor não importa: 54.9 e 54.90 são o mesmo valor")
    void rn008_escala_do_valor() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006").valor(numero("54.9"))).isEmpty());
        assertEquals(Codigo.DUPLICATA, passo4(registro, cafe(2, "d-007")).orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-008: a categoria entra normalizada (RN-009): ALIMENTACAO e alimentacao duplicam")
    void rn008_categoria_normalizada() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-006")).isEmpty());
        assertEquals(Codigo.DUPLICATA,
                passo4(registro, cafe(2, "d-007").categoria("ALIMENTACAO")).orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-008: tem_nota_fiscal, em_viagem e quantidade_diarias não entram na chave")
    void rn008_campos_fora_da_chave() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        DespesaBrutaDeTeste hotel = umaDespesa().posicao(1).id(texto("d-030")).categoria("hospedagem")
                .valor(numero("90.00")).temNotaFiscal(bool(true)).emViagem(bool(false))
                .quantidadeDiarias(numero("1"));
        assertTrue(passo4(registro, hotel).isEmpty());
        DespesaBrutaDeTeste igualExceto = umaDespesa().posicao(2).id(texto("d-031")).categoria("hospedagem")
                .valor(numero("90.00")).temNotaFiscal(bool(false)).emViagem(bool(true))
                .quantidadeDiarias(numero("2"));
        assertEquals(Codigo.DUPLICATA, passo4(registro, igualExceto).orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-008: o id não entra na chave (id repetido é outro caso, do passo 1b)")
    void rn008_id_fora_da_chave() {
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(passo4(registro, cafe(1, "d-001")).isEmpty());
        assertEquals(Codigo.DUPLICATA, passo4(registro, cafe(2, "outro-id")).orElseThrow().codigo());
    }

    @Test
    @DisplayName("RN-008: cada instância do registro tem a sua memória (sem estado compartilhado)")
    void rn008_registros_independentes_por_instancia() {
        RegistroDeDuplicatas a = new RegistroDeDuplicatas();
        RegistroDeDuplicatas b = new RegistroDeDuplicatas();
        assertTrue(passo4(a, cafe(1, "d-006")).isEmpty());
        assertTrue(passo4(b, cafe(1, "d-006")).isEmpty());
        assertEquals(Codigo.DUPLICATA, passo4(a, cafe(2, "d-007")).orElseThrow().codigo());
    }

    // ---- RN-008 encadeada nos passos 1 a 3 ---------------------------------------------------

    private static DespesaBrutaDeTeste taxi(int posicao, String id, boolean nota) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto("2026-07-06"))
                .categoria("transporte_urbano").descricao(texto("Corrida hotel")).fornecedor(texto("TaxiApp"))
                .valor(numero("100.01")).temNotaFiscal(bool(nota));
    }

    @Test
    @DisplayName("RN-008: duas cópias de d-004, a primeira sem nota e a segunda com nota → NOTA_FISCAL_AUSENTE e segue")
    void rn008_copias_de_d004_sem_nota_primeiro() {
        Map<Integer, Optional<Codigo>> r = cadeia(List.of(
                taxi(1, "d-004", false).build(), taxi(2, "d-004b", true).build()));
        assertEquals(Optional.of(Codigo.NOTA_FISCAL_AUSENTE), r.get(1));
        assertEquals(Optional.empty(), r.get(2));
    }

    @Test
    @DisplayName("RN-008: ordem invertida (com nota primeiro, sem nota depois) → a segunda é NOTA_FISCAL_AUSENTE, não DUPLICATA")
    void rn008_copias_de_d004_com_nota_primeiro() {
        Map<Integer, Optional<Codigo>> r = cadeia(List.of(
                taxi(1, "d-004", true).build(), taxi(2, "d-004b", false).build()));
        assertEquals(Optional.empty(), r.get(1));
        assertEquals(Optional.of(Codigo.NOTA_FISCAL_AUSENTE), r.get(2));
    }

    @Test
    @DisplayName("RN-008: duas cópias de d-004 ambas com nota → a segunda é DUPLICATA")
    void rn008_copias_de_d004_ambas_com_nota() {
        Map<Integer, Optional<Codigo>> r = cadeia(List.of(
                taxi(1, "d-004", true).build(), taxi(2, "d-004b", true).build()));
        assertEquals(Optional.empty(), r.get(1));
        assertEquals(Optional.of(Codigo.DUPLICATA), r.get(2));
    }

    @Test
    @Tag("RN-012")
    @DisplayName("RN-008: id repetido continua DADOS_INVALIDOS e não DUPLICATA, mesmo com o resto idêntico")
    void rn008_id_repetido_nao_e_duplicata() {
        Map<Integer, Optional<Codigo>> r = cadeia(List.of(
                cafe(1, "d-006").build(), cafe(2, "d-006").build()));
        assertEquals(Optional.empty(), r.get(1));
        assertEquals(Optional.of(Codigo.DADOS_INVALIDOS), r.get(2));
    }

    @Test
    @DisplayName("RN-008: despesa recusada antes do passo 4 não reserva a chave (fora do período, categoria)")
    void rn008_recusada_antes_nao_e_preservada() {
        Map<Integer, Optional<Codigo>> fora = cadeia(List.of(
                cafe(1, "d-040").data(texto("2026-06-30")).build(),
                cafe(2, "d-041").data(texto("2026-06-30")).build()));
        assertEquals(Optional.of(Codigo.FORA_DA_COMPETENCIA), fora.get(1));
        assertEquals(Optional.of(Codigo.FORA_DA_COMPETENCIA), fora.get(2));

        Map<Integer, Optional<Codigo>> categoria = cadeia(List.of(
                cafe(1, "d-042").categoria("coworking").build(),
                cafe(2, "d-043").categoria("coworking").build()));
        assertEquals(Optional.of(Codigo.CATEGORIA_NAO_REEMBOLSAVEL), categoria.get(1));
        assertEquals(Optional.of(Codigo.CATEGORIA_NAO_REEMBOLSAVEL), categoria.get(2));
    }

    @Test
    @DisplayName("RN-008: a recusa de uma duplicata não libera a chave: a terceira ocorrência também é DUPLICATA")
    void rn008_duplicata_nao_vira_preservada() {
        Map<Integer, Optional<Codigo>> r = cadeia(List.of(
                cafe(1, "d-006").build(), cafe(2, "d-007").build(), cafe(3, "d-015").build()));
        assertEquals(Optional.empty(), r.get(1));
        assertEquals(Optional.of(Codigo.DUPLICATA), r.get(2));
        assertEquals(Optional.of(Codigo.DUPLICATA), r.get(3));
    }

    @Test
    @DisplayName("RN-008: no exemplo oficial só d-007 é duplicata; as demais recusas dos passos 1 a 3 não mudam")
    void rn008_exemplo_oficial() {
        EntradaBruta entrada = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        List<DespesaBruta> brutas = entrada.despesas().orElseThrow();
        Map<Integer, Optional<Codigo>> r = cadeia(brutas);
        Map<String, Codigo> recusadas = new TreeMap<>();
        List<String> seguem = new ArrayList<>();
        for (DespesaBruta b : brutas) {
            String id = ((Bruto.Texto) b.id()).valor();
            r.get(b.posicao()).ifPresentOrElse(c -> recusadas.put(id, c), () -> seguem.add(id));
        }
        assertEquals(Map.of(
                "d-004", Codigo.NOTA_FISCAL_AUSENTE,
                "d-005", Codigo.CATEGORIA_NAO_REEMBOLSAVEL,
                "d-007", Codigo.DUPLICATA,
                "d-008", Codigo.FORA_DA_COMPETENCIA,
                "d-009", Codigo.VALOR_NEGATIVO,
                "d-013", Codigo.NOTA_FISCAL_AUSENTE), recusadas);
        assertEquals(List.of("d-001", "d-002", "d-003", "d-006", "d-010", "d-011", "d-012", "d-014"), seguem);
    }

    @Test
    @DisplayName("RN-008: lido do JSON, duas despesas idênticas: a segunda é recusada e cita a primeira")
    void rn008_lido_do_json() {
        String linha = "\"data\":\"2026-07-09\",\"categoria\":\"alimentacao\",\"descricao\":\"Almoco\","
                + "\"fornecedor\":\"Tavola\",\"valor\":54.90,\"tem_nota_fiscal\":true";
        String json = "{\"despesas\":[{\"id\":\"d-006\"," + linha + "},{\"id\":\"d-007\"," + linha + "}]}";
        List<DespesaBruta> brutas = LeitorDeEntrada
                .ler(json.getBytes(StandardCharsets.UTF_8)).despesas().orElseThrow();
        RegistroDeDuplicatas registro = new RegistroDeDuplicatas();
        assertTrue(registro.registrar(despesa(brutas.get(0))).isEmpty());
        Motivo m = registro.registrar(despesa(brutas.get(1))).orElseThrow();
        assertEquals(Codigo.DUPLICATA, m.codigo());
        assertTrue(m.descricao().contains("d-006"), m.descricao());
    }
}
