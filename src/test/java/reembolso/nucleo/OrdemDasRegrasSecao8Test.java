package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static reembolso.nucleo.DespesaBrutaDeTeste.bool;
import static reembolso.nucleo.DespesaBrutaDeTeste.numero;
import static reembolso.nucleo.DespesaBrutaDeTeste.texto;
import static reembolso.nucleo.DespesaBrutaDeTeste.umaDespesa;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.Bruto;
import reembolso.entrada.DespesaBruta;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-017: ordem das regras da seção 8 na passagem A (passos 1 a 4). A ordem das etapas vive em
 * {@link PassagemA}; aqui se confere o efeito dela sobre o motivo de cada despesa. T-023: a seção
 * "ordem de ponta a ponta" confere, pelo {@link Processador} com as três passagens ligadas, que a
 * nota vem antes do limite, que recusadas não consomem saldo, que a viagem é verificada no grupo
 * antes do saldo, que o primeiro impedimento define o motivo e que o id repetido vem antes de tudo.
 */
@Tag("RN-012")
@Tag("AMB-015")
@Tag("AMB-019")
@Tag("D-001")
class OrdemDasRegrasSecao8Test {

    private static final Periodo JULHO = new Periodo(
            YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));
    private static final PassagemA PASSAGEM = new PassagemA(JULHO, Politica.v3());

    private static List<AvaliacaoDaDespesa> avaliar(DespesaBrutaDeTeste... despesas) {
        List<DespesaBruta> brutas = new ArrayList<>();
        for (DespesaBrutaDeTeste d : despesas) {
            brutas.add(d.build());
        }
        return PASSAGEM.avaliar(brutas);
    }

    private static Codigo codigo(AvaliacaoDaDespesa a) {
        return assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, a).motivo().codigo();
    }

    private static void assertSegue(AvaliacaoDaDespesa a) {
        assertInstanceOf(AvaliacaoDaDespesa.Elegivel.class, a);
    }

    /** Despesa válida de alimentação em 07/07, 20,00, com nota; cada teste troca o que precisa. */
    private static DespesaBrutaDeTeste base(int posicao, String id) {
        return umaDespesa().posicao(posicao).id(texto(id)).data(texto("2026-07-07")).categoria("alimentacao")
                .valor(numero("20.00")).temNotaFiscal(bool(true))
                .fornecedor(texto("Tavola")).descricao(texto("Almoco"));
    }

    // ---- ordem entre as etapas ---------------------------------------------------------------

    @Test
    @DisplayName("RN-012/D-001: id repetido vem antes de duplicata: a cópia idêntica com o mesmo id é DADOS_INVALIDOS")
    void ordem_id_repetido_antes_de_duplicata() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-006"), base(2, "d-006"));
        assertSegue(r.get(0));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r.get(1)));
    }

    @Test
    @DisplayName("D-001: nota vem antes de duplicata: duas cópias de d-004, sem nota primeiro e com nota depois")
    void ordem_nota_antes_de_duplicata_sem_nota_primeiro() {
        DespesaBrutaDeTeste semNota = base(1, "d-004").categoria("transporte_urbano").valor(numero("100.01"))
                .temNotaFiscal(bool(false));
        DespesaBrutaDeTeste comNota = base(2, "d-004b").categoria("transporte_urbano").valor(numero("100.01"));
        List<AvaliacaoDaDespesa> r = avaliar(semNota, comNota);
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, codigo(r.get(0)));
        assertSegue(r.get(1));
    }

    @Test
    @DisplayName("D-001: nota vem antes de duplicata: ordem invertida, a segunda é NOTA_FISCAL_AUSENTE e não DUPLICATA")
    void ordem_nota_antes_de_duplicata_com_nota_primeiro() {
        DespesaBrutaDeTeste comNota = base(1, "d-004").categoria("transporte_urbano").valor(numero("100.01"));
        DespesaBrutaDeTeste semNota = base(2, "d-004b").categoria("transporte_urbano").valor(numero("100.01"))
                .temNotaFiscal(bool(false));
        List<AvaliacaoDaDespesa> r = avaliar(comNota, semNota);
        assertSegue(r.get(0));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, codigo(r.get(1)));
    }

    @Test
    @DisplayName("AMB-015: duas cópias idênticas, ambas sem nota: as duas são NOTA_FISCAL_AUSENTE, nenhuma DUPLICATA")
    void ordem_duas_copias_sem_nota() {
        DespesaBrutaDeTeste a = base(1, "d-004").valor(numero("100.01")).temNotaFiscal(bool(false));
        DespesaBrutaDeTeste b = base(2, "d-004b").valor(numero("100.01")).temNotaFiscal(bool(false));
        List<AvaliacaoDaDespesa> r = avaliar(a, b);
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, codigo(r.get(0)));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, codigo(r.get(1)));
    }

    @Test
    @DisplayName("RN-007/RN-009: competência vem antes da categoria: fora do período e categoria desconhecida → FORA_DA_COMPETENCIA")
    void ordem_competencia_antes_de_categoria() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-050").data(texto("2026-04-15")).categoria("coworking"));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, codigo(r.get(0)));
    }

    @Test
    @DisplayName("RN-007/RN-005: fora do período e sem nota (acima de 100,00) → FORA_DA_COMPETENCIA")
    void ordem_competencia_antes_de_nota() {
        List<AvaliacaoDaDespesa> r = avaliar(
                base(1, "d-051").data(texto("2026-08-01")).valor(numero("150.00")).temNotaFiscal(bool(false)));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, codigo(r.get(0)));
    }

    @Test
    @DisplayName("RN-009/RN-005: categoria vem antes da nota: coworking de 150,00 sem nota → CATEGORIA_NAO_REEMBOLSAVEL")
    void ordem_categoria_antes_de_nota() {
        List<AvaliacaoDaDespesa> r = avaliar(
                base(1, "d-052").categoria("coworking").valor(numero("150.00")).temNotaFiscal(bool(false)));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, codigo(r.get(0)));
    }

    @Test
    @DisplayName("RN-010/RN-011: valor que arredonda para zero é DADOS_INVALIDOS (1c), antes do estorno (1d)")
    void ordem_zero_antes_de_estorno() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-053").valor(numero("-0.004")));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r.get(0)));
    }

    @Test
    @DisplayName("RN-010/RN-007: estorno vem antes da competência: estorno fora do período → VALOR_NEGATIVO")
    void ordem_estorno_antes_de_competencia() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-054").data(texto("2026-04-15")).valor(numero("-45.00")));
        assertEquals(Codigo.VALOR_NEGATIVO, codigo(r.get(0)));
    }

    @Test
    @DisplayName("RN-012: campos e tipos vêm antes de tudo: despesa sem categoria e fora do período → DADOS_INVALIDOS")
    void ordem_campos_antes_de_competencia() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-055").data(texto("2026-04-15")).categoria(Bruto.AUSENTE));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r.get(0)));
    }

    @Test
    @DisplayName("AMB-019: só um motivo por despesa, o da primeira etapa: id repetido, fora do período, coworking, sem nota")
    void ordem_so_um_motivo_o_primeiro() {
        DespesaBrutaDeTeste primeira = base(1, "d-060");
        DespesaBrutaDeTeste muitos = base(2, "d-060").data(texto("2026-04-15")).categoria("coworking")
                .valor(numero("150.00")).temNotaFiscal(bool(false));
        List<AvaliacaoDaDespesa> r = avaliar(primeira, muitos);
        assertSegue(r.get(0));
        AvaliacaoDaDespesa.Recusada recusada = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, r.get(1));
        assertEquals(Codigo.DADOS_INVALIDOS, recusada.motivo().codigo());
        assertTrue(recusada.motivo().descricao().contains("d-060"), recusada.motivo().descricao());
    }

    // ---- id repetido -------------------------------------------------------------------------

    @Test
    @DisplayName("RN-012: o id repetido é visto antes dos campos: segunda despesa sem categoria e com id repetido é recusada pelo id")
    void id_repetido_antes_dos_campos() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-060"), base(2, "d-060").categoria(Bruto.AUSENTE));
        AvaliacaoDaDespesa.Recusada recusada = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, r.get(1));
        assertEquals(Codigo.DADOS_INVALIDOS, recusada.motivo().codigo());
        assertTrue(recusada.motivo().descricao().contains("repetido"), recusada.motivo().descricao());
    }

    @Test
    @DisplayName("RN-012: d-008 do exemplo (fora do período) seguida de outra d-008 de 07/07 com 20,00: a segunda é DADOS_INVALIDOS e a recusa da primeira não libera o id")
    void id_repetido_depois_de_primeira_recusada() {
        DespesaBrutaDeTeste primeira = base(1, "d-008").data(texto("2026-04-15")).valor(numero("41.00"));
        DespesaBrutaDeTeste segunda = base(2, "d-008");
        List<AvaliacaoDaDespesa> r = avaliar(primeira, segunda);
        assertEquals(Codigo.FORA_DA_COMPETENCIA, codigo(r.get(0)));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r.get(1)));
    }

    @Test
    @DisplayName("RN-012: a recusa de uma duplicata também não libera o id dela")
    void id_de_duplicata_continua_reservado() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-006"), base(2, "d-007"), base(3, "d-007").valor(numero("30.00")));
        assertSegue(r.get(0));
        assertEquals(Codigo.DUPLICATA, codigo(r.get(1)));
        assertEquals(Codigo.DADOS_INVALIDOS, codigo(r.get(2)));
    }

    // ---- o que a passagem entrega ------------------------------------------------------------

    @Test
    @DisplayName("RN-012: uma avaliação por despesa, na ordem e com as posições da entrada")
    void uma_avaliacao_por_despesa_na_ordem() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "a"), base(2, "b").categoria("coworking"),
                base(3, "c").valor(numero("21.00")));
        assertEquals(List.of(1, 2, 3), r.stream().map(AvaliacaoDaDespesa::posicao).toList());
        assertSegue(r.get(0));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, codigo(r.get(1)));
        assertSegue(r.get(2));
        assertTrue(PASSAGEM.avaliar(List.of()).isEmpty());
    }

    @Test
    @DisplayName("RN-011/RN-009: a despesa elegível sai com valor arredondado e categoria normalizada")
    void elegivel_sai_normalizada() {
        List<AvaliacaoDaDespesa> r = avaliar(base(1, "d-011").valor(numero("33.333")).categoria("ALIMENTACAO"));
        Despesa d = assertInstanceOf(AvaliacaoDaDespesa.Elegivel.class, r.get(0)).despesa();
        assertEquals(0, new BigDecimal("33.33").compareTo(d.valor()));
        assertEquals(2, d.valor().scale());
        assertEquals("alimentacao", d.categoria());
    }

    @Test
    @DisplayName("RN-012: a recusa traz a despesa lida quando os campos foram aceitos, e nada quando não foram")
    void recusada_traz_a_despesa_lida_se_houver() {
        List<AvaliacaoDaDespesa> r = avaliar(
                base(1, "d-070").data(texto("2026-04-15")),
                base(2, "d-071").categoria(Bruto.AUSENTE));
        AvaliacaoDaDespesa.Recusada fora = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, r.get(0));
        assertEquals("d-070", fora.lida().orElseThrow().id());
        AvaliacaoDaDespesa.Recusada invalida = assertInstanceOf(AvaliacaoDaDespesa.Recusada.class, r.get(1));
        assertTrue(invalida.lida().isEmpty());
        assertEquals(2, invalida.bruta().posicao());
    }

    @Test
    @DisplayName("RN-012: a passagem não guarda estado entre chamadas: avaliar duas vezes dá o mesmo resultado")
    void sem_estado_entre_chamadas() {
        List<DespesaBruta> brutas = List.of(base(1, "d-006").build(), base(2, "d-007").build());
        List<AvaliacaoDaDespesa> primeira = PASSAGEM.avaliar(brutas);
        List<AvaliacaoDaDespesa> segunda = PASSAGEM.avaliar(brutas);
        assertEquals(primeira, segunda);
        assertEquals(Codigo.DUPLICATA, codigo(primeira.get(1)));
    }

    // ---- validação do arquivo antes do passo 1 -----------------------------------------------

    @Test
    @DisplayName("RN-012: a validação do arquivo vem antes do passo 1: período inválido com despesas lidas → erro de arquivo, nenhum resultado")
    void arquivo_antes_do_passo_1() {
        String json = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\","
                + "\"inicio\":\"2026-07-31\",\"fim\":\"2026-07-01\"},"
                + "\"despesas\":[{\"id\":\"d-1\",\"data\":\"2026-07-07\",\"categoria\":\"alimentacao\","
                + "\"valor\":20.00,\"tem_nota_fiscal\":true},{\"id\":\"d-1\"}]}";
        EntradaBruta bruta = LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8));
        assertThrows(ErroDeEntrada.class, () -> new Processador(Politica.v3()).processar(bruta));
    }

    @Test
    @DisplayName("RN-012: reforço da T-023: a mesma lista de despesas, com período válido, é processada; com período inválido o erro de arquivo é lançado e não há resultado")
    void arquivo_antes_do_passo_1_com_o_processador_ligado() {
        String despesas = "\"despesas\":[{\"id\":\"d-1\",\"data\":\"2026-07-07\",\"categoria\":\"alimentacao\","
                + "\"valor\":20.00,\"tem_nota_fiscal\":true},{\"id\":\"d-1\"}]}";
        String valido = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\","
                + "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"}," + despesas;
        String invalido = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\","
                + "\"inicio\":\"2026-07-31\",\"fim\":\"2026-07-01\"}," + despesas;
        Processador processador = new Processador(Politica.v3());
        ResultadoGeral r = processador.processar(LeitorDeEntrada.ler(valido.getBytes(StandardCharsets.UTF_8)));
        assertEquals(2, r.resultados().size());
        assertEquals(Codigo.DADOS_INVALIDOS, r.resultados().get(1).motivos().get(0).codigo());
        EntradaBruta bruta = LeitorDeEntrada.ler(invalido.getBytes(StandardCharsets.UTF_8));
        assertThrows(ErroDeEntrada.class, () -> processador.processar(bruta));
    }

    // ---- ordem de ponta a ponta, com as três passagens (T-023) ---------------------------------

    private static final String CABECALHO = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\","
            + "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"},\"despesas\":[";

    private static String d(String id, String data, String categoria, String valor, boolean nota, boolean viagem) {
        return "{\"id\":\"" + id + "\",\"data\":\"" + data + "\",\"categoria\":\"" + categoria + "\",\"valor\":" + valor
                + ",\"tem_nota_fiscal\":" + nota + ",\"em_viagem\":" + viagem + "}";
    }

    private static List<ResultadoDespesa> processar(String... despesas) {
        String json = CABECALHO + String.join(",", despesas) + "]}";
        return new Processador(Politica.v3())
                .processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8))).resultados();
    }

    private static Codigo motivo(ResultadoDespesa r) {
        assertEquals(1, r.motivos().size(), r.id());
        return r.motivos().get(0).codigo();
    }

    private static BigDecimal v(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    @Tag("RN-005")
    @Tag("RN-004")
    @DisplayName("RN-005/AMB-015: nota antes de limite: transporte de 100,01 sem nota é NOTA_FISCAL_AUSENTE com 0,00, não 80,00; hospedagem de 690,00 sem nota idem")
    void ordem_nota_antes_de_limite() {
        List<ResultadoDespesa> r = processar(
                d("d-004", "2026-07-06", "transporte_urbano", "100.01", false, false),
                d("d-013", "2026-07-22", "hospedagem", "690.00", false, false));
        for (ResultadoDespesa x : r) {
            assertEquals(Codigo.NOTA_FISCAL_AUSENTE, motivo(x), x.id());
            assertEquals(v("0.00"), x.valorAprovado(), x.id());
            assertEquals(Status.RECUSADA, x.status(), x.id());
        }
        assertEquals(v("100.01"), r.get(0).valorRecusado());
    }

    @Test
    @Tag("RN-005")
    @Tag("RN-008")
    @Tag("RN-001")
    @DisplayName("RN-001/AMB-015: despesas recusadas (sem nota, duplicata, categoria) não consomem o saldo do dia: só b consome; a elegível seguinte, e, recebe os 30,00 que sobram")
    void ordem_recusadas_nao_consomem_saldo() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-07", "alimentacao", "150.00", false, false),
                d("b", "2026-07-07", "alimentacao", "30.00", true, false),
                d("c", "2026-07-07", "alimentacao", "30.00", true, false),
                d("e", "2026-07-07", "alimentacao", "60.00", true, false));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, motivo(r.get(0)));
        assertEquals(Status.APROVADA_INTEGRAL, r.get(1).status());
        assertEquals(Codigo.DUPLICATA, motivo(r.get(2)));
        assertEquals(v("0.00"), r.get(2).valorAprovado());
        // O saldo foi consumido só pela despesa b (30,00): sobram 30,00 para e, que pediu 60,00.
        assertEquals(v("30.00"), r.get(3).valorAprovado());
        assertEquals(Codigo.LIMITE_EXCEDIDO, motivo(r.get(3)));
    }

    @Test
    @Tag("RN-006")
    @Tag("RN-001")
    @DisplayName("RN-006/AMB-015: viagem verificada no grupo inteiro antes de consumir saldo: condições diferentes no mesmo dia e categoria recusam todas, mesmo as que caberiam no teto de 90,00")
    void ordem_viagem_no_grupo_antes_do_saldo() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-03", "alimentacao", "70.00", true, true),
                d("b", "2026-07-03", "alimentacao", "10.00", true, false),
                d("c", "2026-07-03", "alimentacao", "5.00", true, true),
                d("e", "2026-07-04", "alimentacao", "60.00", true, false));
        for (int i = 0; i < 3; i++) {
            assertEquals(Codigo.VIAGEM_INCONSISTENTE, motivo(r.get(i)), r.get(i).id());
            assertEquals(v("0.00"), r.get(i).valorAprovado(), r.get(i).id());
        }
        // O outro dia não foi afetado: saldo próprio, teto de 60,00.
        assertEquals(Status.APROVADA_INTEGRAL, r.get(3).status());
        assertEquals(v("60.00"), r.get(3).valorAprovado());
    }

    @Test
    @Tag("RN-006")
    @DisplayName("RN-006/AMB-015: viagem inconsistente vem antes do limite: duas despesas de transporte (100,00 e 90,00) com condições diferentes, de modo que a de 90,00 passaria de 80,00 se o limite viesse antes são VIAGEM_INCONSISTENTE, não LIMITE_EXCEDIDO")
    void ordem_viagem_antes_do_limite() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-06", "transporte_urbano", "100.00", true, true),
                d("b", "2026-07-06", "transporte_urbano", "90.00", true, false));
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, motivo(r.get(0)));
        assertEquals(Codigo.VIAGEM_INCONSISTENTE, motivo(r.get(1)));
    }

    @Test
    @Tag("RN-006")
    @Tag("RN-005")
    @DisplayName("RN-006/AMB-019: despesa recusada antes (sem nota) não entra no grupo da viagem: o primeiro impedimento é o dela e a outra do mesmo dia segue sem conflito")
    void ordem_recusada_antes_nao_entra_no_grupo_da_viagem() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-03", "alimentacao", "150.00", false, true),
                d("b", "2026-07-03", "alimentacao", "10.00", true, false));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, motivo(r.get(0)));
        assertEquals(Status.APROVADA_INTEGRAL, r.get(1).status());
        assertEquals(v("10.00"), r.get(1).valorAprovado());
    }

    @Test
    @Tag("RN-012")
    @Tag("RN-007")
    @Tag("RN-009")
    @Tag("RN-005")
    @DisplayName("AMB-019: o primeiro impedimento define o único motivo, de ponta a ponta: id repetido, depois fora do período, categoria e nota")
    void ordem_primeiro_impedimento_define_o_motivo() {
        List<ResultadoDespesa> r = processar(
                d("x", "2026-07-07", "alimentacao", "20.00", true, false),
                d("x", "2026-04-15", "coworking", "150.00", false, false),
                d("y", "2026-04-15", "coworking", "150.00", false, false),
                d("z", "2026-07-08", "coworking", "150.00", false, false),
                d("w", "2026-07-09", "transporte_urbano", "150.00", false, false));
        assertEquals(Status.APROVADA_INTEGRAL, r.get(0).status());
        assertEquals(Codigo.DADOS_INVALIDOS, motivo(r.get(1)));
        assertEquals(Codigo.FORA_DA_COMPETENCIA, motivo(r.get(2)));
        assertEquals(Codigo.CATEGORIA_NAO_REEMBOLSAVEL, motivo(r.get(3)));
        assertEquals(Codigo.NOTA_FISCAL_AUSENTE, motivo(r.get(4)));
    }

    @Test
    @Tag("RN-012")
    @DisplayName("RN-012/D-001: id repetido antes de tudo, de ponta a ponta: a segunda ocorrência é DADOS_INVALIDOS mesmo sendo elegível no resto, e não consome saldo")
    void ordem_id_repetido_antes_de_tudo() {
        List<ResultadoDespesa> r = processar(
                d("a", "2026-07-07", "alimentacao", "10.00", true, false),
                d("a", "2026-07-07", "alimentacao", "50.00", true, false),
                d("b", "2026-07-07", "alimentacao", "50.00", true, false));
        assertEquals(Codigo.DADOS_INVALIDOS, motivo(r.get(1)));
        assertEquals(v("0.00"), r.get(1).valorAprovado());
        assertEquals(Status.APROVADA_INTEGRAL, r.get(2).status());
        assertEquals(v("50.00"), r.get(2).valorAprovado());
    }

    // ---- exemplo oficial ---------------------------------------------------------------------

    @Test
    @DisplayName("RN-012/AMB-019: exemplo oficial, passagem A: recusadas d-004, d-005, d-007, d-008, d-009 e d-013 com o código da tabela 7.1; as outras seguem")
    void exemplo_oficial_passagem_a() {
        EntradaBruta bruta = LeitorDeEntrada.ler(Path.of("exemplos", "despesas-exemplo.json"));
        Entrada entrada = ValidadorDeArquivo.validar(bruta);
        List<AvaliacaoDaDespesa> r = new PassagemA(entrada.periodo(), Politica.v3()).avaliar(entrada.despesas());
        assertEquals(14, r.size());
        Map<String, Codigo> recusadas = new LinkedHashMap<>();
        List<String> seguem = new ArrayList<>();
        for (int i = 0; i < r.size(); i++) {
            String id = ((Bruto.Texto) entrada.despesas().get(i).id()).valor();
            switch (r.get(i)) {
                case AvaliacaoDaDespesa.Elegivel e -> seguem.add(e.despesa().id());
                case AvaliacaoDaDespesa.Recusada x -> recusadas.put(id, x.motivo().codigo());
            }
        }
        Map<String, Codigo> esperadas = new LinkedHashMap<>();
        esperadas.put("d-004", Codigo.NOTA_FISCAL_AUSENTE);
        esperadas.put("d-005", Codigo.CATEGORIA_NAO_REEMBOLSAVEL);
        esperadas.put("d-007", Codigo.DUPLICATA);
        esperadas.put("d-008", Codigo.FORA_DA_COMPETENCIA);
        esperadas.put("d-009", Codigo.VALOR_NEGATIVO);
        esperadas.put("d-013", Codigo.NOTA_FISCAL_AUSENTE);
        assertEquals(esperadas, recusadas);
        assertEquals(List.of("d-001", "d-002", "d-003", "d-006", "d-010", "d-011", "d-012", "d-014"), seguem);
    }
}
