package reembolso;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;
import reembolso.nucleo.Aviso;
import reembolso.nucleo.Codigo;
import reembolso.nucleo.Motivo;
import reembolso.nucleo.Periodo;
import reembolso.nucleo.ResultadoDespesa;
import reembolso.nucleo.ResultadoGeral;
import reembolso.nucleo.Status;
import reembolso.nucleo.Totais;

/** T-003: estrutura dos modelos de dados (plan.md, seção 3). Nenhuma regra de negócio. */
class ModeloTest {

    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private static ResultadoDespesa resultado(
            BigDecimal original, BigDecimal aprovado, BigDecimal recusado, Boolean emViagem,
            BigDecimal limite, List<Motivo> motivos) {
        return new ResultadoDespesa(1, "d-001", LocalDate.of(2026, 7, 3), "alimentacao",
                original, aprovado, recusado, Status.APROVADA_PARCIAL, emViagem, limite, motivos);
    }

    // ---- Codigo -----------------------------------------------------------------------------

    @Test
    @Tag("RN-013")
    @DisplayName("Codigo: exatamente os códigos da seção 4.2 da spec 2.0 (D-005, D-006)")
    void codigo_tem_exatamente_os_codigos_da_spec() {
        String[] esperados = {
            "DADOS_INVALIDOS", "VALOR_NEGATIVO", "FORA_DA_COMPETENCIA",
            "CATEGORIA_NAO_REEMBOLSAVEL", "NOTA_FISCAL_AUSENTE", "DUPLICATA",
            "VIAGEM_INCONSISTENTE", "SALDO_DIARIO_ESGOTADO", "LIMITE_EXCEDIDO",
            "COMPETENCIA_INCONSISTENTE", "COTACAO_INDISPONIVEL", "CENTRO_CUSTO_SEM_POLITICA"
        };
        String[] atuais = Arrays.stream(Codigo.values()).map(Enum::name).toArray(String[]::new);
        assertArrayEquals(esperados, atuais);
    }

    @Test
    @Tag("RN-013")
    @DisplayName("Status: aprovada_integral, aprovada_parcial e recusada, com o texto da saída")
    void status_tem_os_tres_valores_e_os_textos_da_saida() {
        assertEquals(3, Status.values().length);
        assertEquals("aprovada_integral", Status.APROVADA_INTEGRAL.texto());
        assertEquals("aprovada_parcial", Status.APROVADA_PARCIAL.texto());
        assertEquals("recusada", Status.RECUSADA.texto());
    }

    // ---- ResultadoDespesa -------------------------------------------------------------------

    @Test
    @Tag("RN-013")
    @DisplayName("ResultadoDespesa: aceita nulo em valorOriginal, limiteAplicado e emViagem")
    void resultado_aceita_nulos_permitidos() {
        ResultadoDespesa r = assertDoesNotThrow(
                () -> resultado(null, ZERO, ZERO, null, null,
                        List.of(new Motivo(Codigo.DADOS_INVALIDOS, "valor ausente"))));
        assertNull(r.valorOriginal());
        assertNull(r.limiteAplicado());
        assertNull(r.emViagem());
    }

    @Test
    @Tag("RN-013")
    @DisplayName("ResultadoDespesa: aceita id, data e categoria nulos (despesa não lida)")
    void resultado_aceita_campos_nao_lidos_nulos() {
        ResultadoDespesa r = new ResultadoDespesa(3, null, null, null, null, ZERO, ZERO,
                Status.RECUSADA, null, null,
                List.of(new Motivo(Codigo.DADOS_INVALIDOS, "item não é objeto")));
        assertNull(r.id());
        assertNull(r.data());
        assertNull(r.categoria());
    }

    @Test
    @Tag("RN-013")
    @DisplayName("ResultadoDespesa: rejeita nulo em valorAprovado e em valorRecusado")
    void resultado_rejeita_nulo_em_aprovado_e_recusado() {
        assertThrows(NullPointerException.class,
                () -> resultado(new BigDecimal("10.00"), null, ZERO, false, null, List.of()));
        assertThrows(NullPointerException.class,
                () -> resultado(new BigDecimal("10.00"), ZERO, null, false, null, List.of()));
    }

    @Test
    @Tag("AMB-019")
    @DisplayName("ResultadoDespesa: zero ou um motivo; dois motivos são rejeitados")
    void resultado_aceita_no_maximo_um_motivo() {
        Motivo m1 = new Motivo(Codigo.LIMITE_EXCEDIDO, "excede");
        Motivo m2 = new Motivo(Codigo.DUPLICATA, "repetida");
        assertDoesNotThrow(() -> resultado(ZERO, ZERO, ZERO, false, ZERO, List.of()));
        assertDoesNotThrow(() -> resultado(ZERO, ZERO, ZERO, false, ZERO, List.of(m1)));
        assertThrows(IllegalArgumentException.class,
                () -> resultado(ZERO, ZERO, ZERO, false, ZERO, List.of(m1, m2)));
    }

    @Test
    @Tag("RN-013")
    @DisplayName("ResultadoDespesa: posição começa em 1; status e motivos são obrigatórios")
    void resultado_valida_posicao_status_e_motivos() {
        assertThrows(IllegalArgumentException.class,
                () -> new ResultadoDespesa(0, "d", null, null, null, ZERO, ZERO,
                        Status.RECUSADA, null, null, List.of()));
        assertThrows(NullPointerException.class,
                () -> new ResultadoDespesa(1, "d", null, null, null, ZERO, ZERO,
                        null, null, null, List.of()));
        assertThrows(NullPointerException.class,
                () -> new ResultadoDespesa(1, "d", null, null, null, ZERO, ZERO,
                        Status.RECUSADA, null, null, null));
    }

    // ---- Imutabilidade ----------------------------------------------------------------------

    @Test
    @DisplayName("Imutabilidade: listas recebidas são copiadas e as devolvidas não podem ser alteradas")
    void listas_sao_imutaveis() {
        List<Motivo> motivos = new ArrayList<>(List.of(new Motivo(Codigo.LIMITE_EXCEDIDO, "x")));
        ResultadoDespesa r = resultado(ZERO, ZERO, ZERO, false, ZERO, motivos);
        motivos.clear();
        assertEquals(1, r.motivos().size(), "alterar a lista original não pode afetar o resultado");
        assertThrows(UnsupportedOperationException.class, () -> r.motivos().add(
                new Motivo(Codigo.DUPLICATA, "y")));

        List<ResultadoDespesa> resultados = new ArrayList<>(List.of(r));
        List<Aviso> avisos = new ArrayList<>();
        ResultadoGeral g = new ResultadoGeral("c-0417",
                new Periodo(YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31)),
                avisos, resultados, new Totais(1, 0, 1, 0, ZERO, ZERO, ZERO));
        resultados.clear();
        avisos.add(new Aviso(Codigo.COMPETENCIA_INCONSISTENTE, "z"));
        assertEquals(1, g.resultados().size());
        assertTrue(g.avisos().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> g.resultados().clear());
        assertThrows(UnsupportedOperationException.class, () -> g.avisos().clear());
    }

    @Test
    @DisplayName("Imutabilidade: EntradaBruta copia a lista de despesas")
    void entrada_bruta_copia_a_lista() {
        List<DespesaBruta> lista = new ArrayList<>(List.of(DespesaBruta.semCampos(1)));
        EntradaBruta e = new EntradaBruta(new Bruto.Texto("c-0417"), new Bruto.Texto("2026-07"),
                new Bruto.Texto("2026-07-01"), new Bruto.Texto("2026-07-31"), Optional.of(lista));
        lista.clear();
        assertEquals(1, e.despesas().orElseThrow().size());
        assertThrows(UnsupportedOperationException.class, () -> e.despesas().orElseThrow().clear());
    }

    @Test
    @DisplayName("Modelos têm igualdade por valor (records)")
    void igualdade_por_valor() {
        assertEquals(new Motivo(Codigo.DUPLICATA, "a"), new Motivo(Codigo.DUPLICATA, "a"));
        assertNotEquals(new Motivo(Codigo.DUPLICATA, "a"), new Motivo(Codigo.DUPLICATA, "b"));
        assertEquals(new Bruto.Numero(new BigDecimal("2"), true), new Bruto.Numero(new BigDecimal("2"), true));
        assertNotEquals(new Bruto.Numero(new BigDecimal("2"), true), new Bruto.Numero(new BigDecimal("2"), false));
    }

    // ---- Entrada bruta ----------------------------------------------------------------------

    @Test
    @DisplayName("Bruto: seis variantes; ausente e nulo são distintos; número guarda escritoComoInteiro")
    void bruto_distingue_ausente_de_nulo_e_guarda_escrita_como_inteiro() {
        assertNotEquals(Bruto.AUSENTE, Bruto.NULO);
        assertNotEquals(Bruto.AUSENTE, Bruto.OUTRO);
        Bruto dois = new Bruto.Numero(new BigDecimal("2"), true);
        Bruto doisPontoZero = new Bruto.Numero(new BigDecimal("2.0"), false);
        assertTrue(((Bruto.Numero) dois).escritoComoInteiro());
        assertEquals(false, ((Bruto.Numero) doisPontoZero).escritoComoInteiro());
        assertEquals("x", ((Bruto.Texto) new Bruto.Texto("x")).valor());
        assertEquals(true, ((Bruto.Booleano) new Bruto.Booleano(true)).valor());
        assertThrows(NullPointerException.class, () -> new Bruto.Texto(null));
        assertThrows(NullPointerException.class, () -> new Bruto.Numero(null, true));
    }

    @Test
    @DisplayName("EntradaBruta: lista vazia é diferente de despesas ausente ou que não é lista")
    void entrada_bruta_distingue_lista_vazia_de_lista_inexistente() {
        Bruto t = new Bruto.Texto("x");
        EntradaBruta vazia = new EntradaBruta(t, t, t, t, Optional.of(List.of()));
        EntradaBruta semLista = new EntradaBruta(t, t, t, t, Optional.empty());
        assertTrue(vazia.despesas().isPresent());
        assertTrue(vazia.despesas().get().isEmpty());
        assertTrue(semLista.despesas().isEmpty());
    }

    @Test
    @DisplayName("DespesaBruta: item que não é objeto tem todos os campos ausentes; posição a partir de 1")
    void despesa_bruta_sem_campos_e_posicao() {
        DespesaBruta d = DespesaBruta.semCampos(4);
        assertEquals(4, d.posicao());
        assertEquals(Bruto.AUSENTE, d.id());
        assertEquals(Bruto.AUSENTE, d.valor());
        assertEquals(Bruto.AUSENTE, d.quantidadeDiarias());
        assertThrows(IllegalArgumentException.class, () -> DespesaBruta.semCampos(0));
    }

    // ---- Totais, período, erro --------------------------------------------------------------

    @Test
    @Tag("RN-013")
    @DisplayName("Totais e Periodo: estrutura simples, contagens não negativas, sem regra")
    void totais_e_periodo() {
        Totais t = new Totais(0, 0, 0, 0, ZERO, ZERO, ZERO);
        assertEquals(0, t.quantidadeDespesas());
        assertThrows(IllegalArgumentException.class,
                () -> new Totais(-1, 0, 0, 0, ZERO, ZERO, ZERO));
        assertThrows(NullPointerException.class,
                () -> new Totais(0, 0, 0, 0, null, ZERO, ZERO));
        Periodo p = new Periodo(YearMonth.of(2026, 7), LocalDate.of(2026, 7, 15), LocalDate.of(2026, 7, 15));
        assertEquals(p.inicio(), p.fim());
    }

    @Test
    @DisplayName("ErroDeEntrada: exceção não verificada com mensagem")
    void erro_de_entrada_e_excecao_com_mensagem() {
        ErroDeEntrada e = new ErroDeEntrada("JSON ilegível");
        assertTrue(e instanceof RuntimeException);
        assertEquals("JSON ilegível", e.getMessage());
    }
}
