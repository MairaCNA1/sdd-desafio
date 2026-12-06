package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import reembolso.entrada.LeitorDeEntrada;

/**
 * T-029: propriedades transversais, sobre 300 arquivos gerados com semente fixa (o mesmo conjunto em
 * toda execução). Não há valor esperado por despesa: o que se confere são invariantes da spec que
 * valem para qualquer entrada: cada despesa aparece uma vez na saída, na ordem; só o primeiro
 * impedimento é informado (no máximo um motivo); {@code aprovado + recusado = original}; contagens e
 * totais batem com as linhas; o saldo diário nunca é ultrapassado; e a mesma entrada dá o mesmo
 * resultado. Os casos com valor esperado estão nos demais testes.
 */
class PropriedadesGeraisTest {

    private static final int ARQUIVOS = 300;
    private static final String[] CATEGORIAS = {
        "alimentacao", "alimentacao", "alimentacao", "transporte_urbano", "transporte_urbano", "hospedagem",
        "coworking", "ALIMENTACAO", "Transporte_Urbano", "outra"
    };
    private static final String[] DATAS = {
        "2026-06-30", "2026-07-01", "2026-07-02", "2026-07-02", "2026-07-03", "2026-07-03", "2026-07-15",
        "2026-07-31", "2026-08-01"
    };
    private static final String[] VALORES = {
        "0.00", "0.004", "-0.005", "-45.00", "1.00", "10.00", "33.333", "54.90", "54.90", "60.00", "60.01", "72.50",
        "80.00", "100.00", "100.001", "100.01", "250.00", "480.00", "690.00", "1E999", "1E999999999", "\"abc\""
    };

    private record Arquivo(String json, int quantidade) {}

    private static Arquivo gerar(Random r) {
        int n = r.nextInt(31);
        List<String> ids = new ArrayList<>();
        StringBuilder despesas = new StringBuilder("[");
        for (int i = 0; i < n; i++) {
            String id = ids.isEmpty() || r.nextInt(8) != 0 ? "d-" + i : ids.get(r.nextInt(ids.size()));
            ids.add(id);
            StringBuilder d = new StringBuilder("{\"id\":\"" + id + "\"");
            d.append(",\"data\":\"").append(DATAS[r.nextInt(DATAS.length)]).append('"');
            d.append(",\"categoria\":\"").append(CATEGORIAS[r.nextInt(CATEGORIAS.length)]).append('"');
            if (r.nextInt(25) != 0) {
                d.append(",\"valor\":").append(VALORES[r.nextInt(VALORES.length)]);
            }
            d.append(",\"tem_nota_fiscal\":").append(r.nextInt(4) != 0);
            switch (r.nextInt(6)) {
                case 0 -> d.append(",\"em_viagem\":true");
                case 1 -> d.append(",\"em_viagem\":false");
                case 2 -> d.append(r.nextInt(10) == 0 ? ",\"em_viagem\":null" : "");
                default -> { }
            }
            if (r.nextInt(5) == 0) {
                d.append(",\"quantidade_diarias\":").append(new String[] {"1", "2", "3", "0", "2.0"}[r.nextInt(5)]);
            }
            if (r.nextInt(6) == 0) {
                d.append(",\"fornecedor\":\"F").append(r.nextInt(2)).append('"');
            }
            despesas.append(i > 0 ? "," : "").append(d).append('}');
        }
        despesas.append(']');
        String json = "{\"colaborador\":{\"id\":\"c-1\"},\"periodo\":{\"competencia\":\"2026-07\","
                + "\"inicio\":\"2026-07-01\",\"fim\":\"2026-07-31\"},\"despesas\":" + despesas + "}";
        return new Arquivo(json, n);
    }

    private static ResultadoGeral processar(String json) {
        return new Processador(Politica.v3()).processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    @DisplayName("RN-013: para qualquer entrada, cada despesa aparece uma vez na saída, na mesma ordem, com posição 1..n")
    @Tag("RN-013")
    void propriedade_uma_saida_por_despesa_na_ordem() {
        Random r = new Random(20260705L);
        for (int k = 0; k < ARQUIVOS; k++) {
            Arquivo a = gerar(r);
            ResultadoGeral g = processar(a.json());
            assertEquals(a.quantidade(), g.resultados().size(), a.json());
            assertEquals(a.quantidade(), g.totais().quantidadeDespesas(), a.json());
            for (int i = 0; i < g.resultados().size(); i++) {
                assertEquals(i + 1, g.resultados().get(i).posicao(), a.json());
            }
        }
    }

    @Test
    @DisplayName("AMB-019: só o primeiro impedimento é informado: integral ⇔ nenhum motivo; parcial e recusada têm exatamente um")
    @Tag("RN-013")
    @Tag("AMB-019")
    void propriedade_no_maximo_um_motivo() {
        Random r = new Random(20260706L);
        for (int k = 0; k < ARQUIVOS; k++) {
            Arquivo a = gerar(r);
            for (ResultadoDespesa x : processar(a.json()).resultados()) {
                if (x.status() == Status.APROVADA_INTEGRAL) {
                    assertTrue(x.motivos().isEmpty(), a.json());
                } else {
                    assertEquals(1, x.motivos().size(), a.json());
                }
            }
        }
    }

    @Test
    @DisplayName("RN-004/RN-013: aprovado e recusado nunca são negativos; para valor positivo, aprovado + recusado = original; recusada aprova 0,00; parcial aprova entre 0 e o original")
    @Tag("RN-004")
    @Tag("RN-013")
    void propriedade_aprovado_mais_recusado_igual_ao_original() {
        Random r = new Random(20260707L);
        for (int k = 0; k < ARQUIVOS; k++) {
            Arquivo a = gerar(r);
            for (ResultadoDespesa x : processar(a.json()).resultados()) {
                assertTrue(x.valorAprovado().signum() >= 0, a.json());
                assertTrue(x.valorRecusado().signum() >= 0, a.json());
                if (x.valorOriginal() != null && x.valorOriginal().signum() > 0) {
                    assertEquals(0, x.valorOriginal().compareTo(x.valorAprovado().add(x.valorRecusado())), a.json());
                    assertTrue(x.valorAprovado().compareTo(x.valorOriginal()) <= 0, a.json());
                }
                if (x.status() == Status.RECUSADA) {
                    assertEquals(0, x.valorAprovado().signum(), a.json());
                }
                if (x.status() == Status.APROVADA_PARCIAL) {
                    assertTrue(x.valorAprovado().signum() > 0, a.json());
                    assertTrue(x.valorAprovado().compareTo(x.valorOriginal()) < 0, a.json());
                }
                if (x.status() == Status.APROVADA_INTEGRAL) {
                    assertEquals(0, x.valorOriginal().compareTo(x.valorAprovado()), a.json());
                }
            }
        }
    }

    @Test
    @DisplayName("RN-013: contagens somam o total e os totais monetários batem com a soma das linhas; estornos ignorados são só os VALOR_NEGATIVO e nunca positivos")
    @Tag("RN-013")
    void propriedade_totais_batem_com_as_linhas() {
        Random r = new Random(20260708L);
        for (int k = 0; k < ARQUIVOS; k++) {
            Arquivo a = gerar(r);
            ResultadoGeral g = processar(a.json());
            Totais t = g.totais();
            assertEquals(t.quantidadeDespesas(), t.aprovadasIntegralmente() + t.aprovadasParcialmente() + t.recusadas(), a.json());
            BigDecimal aprovado = BigDecimal.ZERO;
            BigDecimal recusado = BigDecimal.ZERO;
            BigDecimal estornos = BigDecimal.ZERO;
            int integrais = 0;
            int parciais = 0;
            int recusadas = 0;
            BigDecimal positivos = BigDecimal.ZERO;
            for (ResultadoDespesa x : g.resultados()) {
                aprovado = aprovado.add(x.valorAprovado());
                recusado = recusado.add(x.valorRecusado());
                if (x.valorOriginal() != null && x.valorOriginal().signum() > 0) {
                    positivos = positivos.add(x.valorOriginal());
                }
                switch (x.status()) {
                    case APROVADA_INTEGRAL -> integrais++;
                    case APROVADA_PARCIAL -> parciais++;
                    case RECUSADA -> recusadas++;
                }
                if (!x.motivos().isEmpty() && x.motivos().get(0).codigo() == Codigo.VALOR_NEGATIVO) {
                    estornos = estornos.add(x.valorOriginal());
                }
            }
            assertEquals(integrais, t.aprovadasIntegralmente(), a.json());
            assertEquals(parciais, t.aprovadasParcialmente(), a.json());
            assertEquals(recusadas, t.recusadas(), a.json());
            assertEquals(0, aprovado.compareTo(t.totalAprovado()), a.json());
            assertEquals(0, recusado.compareTo(t.totalRecusado()), a.json());
            assertEquals(0, estornos.compareTo(t.totalEstornosIgnorados()), a.json());
            // Critério da seção 9: total_aprovado + total_recusado = soma dos valores positivos da entrada.
            assertEquals(0, positivos.compareTo(t.totalAprovado().add(t.totalRecusado())), a.json());
            assertTrue(t.totalEstornosIgnorados().signum() <= 0, a.json());
        }
    }

    @Test
    @DisplayName("RN-001/RN-002: o saldo diário nunca é ultrapassado: por categoria e data, a soma aprovada não passa do limite_aplicado do dia; hospedagem nunca passa do limite da despesa")
    @Tag("RN-001")
    @Tag("RN-002")
    void propriedade_saldo_diario_nunca_ultrapassado() {
        Random r = new Random(20260709L);
        for (int k = 0; k < ARQUIVOS; k++) {
            Arquivo a = gerar(r);
            Map<String, BigDecimal> somaPorDia = new HashMap<>();
            Map<String, BigDecimal> tetoPorDia = new HashMap<>();
            for (ResultadoDespesa x : processar(a.json()).resultados()) {
                if (x.limiteAplicado() == null) {
                    continue;
                }
                assertTrue(x.valorAprovado().compareTo(x.limiteAplicado()) <= 0, a.json());
                // O saldo é compartilhado entre as grafias de uma categoria (RN-009, AMB-012): agrupa pela normalizada.
                String categoria = x.categoria().toLowerCase(java.util.Locale.ROOT);
                if (!"hospedagem".equals(categoria)) {
                    String chave = categoria + "|" + x.data();
                    somaPorDia.merge(chave, x.valorAprovado(), BigDecimal::add);
                    BigDecimal anterior = tetoPorDia.put(chave, x.limiteAplicado());
                    if (anterior != null) {
                        assertEquals(0, anterior.compareTo(x.limiteAplicado()), "mesmo teto no mesmo dia: " + a.json());
                    }
                }
            }
            somaPorDia.forEach((chave, soma) -> {
                assertNotNull(tetoPorDia.get(chave));
                assertTrue(soma.compareTo(tetoPorDia.get(chave)) <= 0, chave + " " + soma + " " + a.json());
            });
        }
    }

    @Test
    @DisplayName("RN-013: a mesma entrada dá o mesmo resultado, e o Processador pode ser reutilizado")
    @Tag("RN-013")
    void propriedade_determinismo() {
        Random r = new Random(20260710L);
        Processador processador = new Processador(Politica.v3());
        for (int k = 0; k < ARQUIVOS; k++) {
            String json = gerar(r).json();
            ResultadoGeral um = processador.processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
            ResultadoGeral dois = processador.processar(LeitorDeEntrada.ler(json.getBytes(StandardCharsets.UTF_8)));
            assertEquals(um, dois, json);
        }
    }

    @Test
    @DisplayName("RN-013: despesa recusada antes de o limite ser determinado sai com limite_aplicado nulo, aprovado 0,00 e status recusada")
    @Tag("RN-013")
    void propriedade_recusada_antes_do_limite_sai_com_limite_nulo() {
        Random r = new Random(20260711L);
        for (int k = 0; k < ARQUIVOS; k++) {
            Arquivo a = gerar(r);
            for (ResultadoDespesa x : processar(a.json()).resultados()) {
                if (x.limiteAplicado() == null) {
                    assertEquals(0, x.valorAprovado().signum(), a.json());
                    assertEquals(Status.RECUSADA, x.status(), a.json());
                }
            }
        }
    }

    @Test
    @DisplayName("Sanidade do gerador: os 300 arquivos exercitam os três status e todos os códigos de motivo (as propriedades não valem no vazio)")
    @Tag("RN-013")
    void gerador_exercita_todos_os_status_e_codigos() {
        Random r = new Random(20260705L);
        java.util.Set<Status> status = new java.util.HashSet<>();
        java.util.Set<Codigo> codigos = new java.util.HashSet<>();
        for (int k = 0; k < ARQUIVOS; k++) {
            for (ResultadoDespesa x : processar(gerar(r).json()).resultados()) {
                status.add(x.status());
                x.motivos().forEach(m -> codigos.add(m.codigo()));
            }
        }
        assertEquals(java.util.Set.of(Status.values()), status);
        java.util.Set<Codigo> esperados = new java.util.HashSet<>(List.of(Codigo.values()));
        esperados.remove(Codigo.COMPETENCIA_INCONSISTENTE); // é aviso, não motivo
        esperados.remove(Codigo.CENTRO_CUSTO_SEM_POLITICA); // é aviso, não motivo (spec 2.0)
        esperados.remove(Codigo.COTACAO_INDISPONIVEL); // o gerador do Desafio 1 só usa BRL; coberto na T-036
        assertEquals(esperados, codigos);
    }
}
