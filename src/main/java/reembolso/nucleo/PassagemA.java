package reembolso.nucleo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import reembolso.entrada.DespesaBruta;

/**
 * Passagem A: elegibilidade (spec 2.0, seção 8, passos 1 a 4; AMB-015, AMB-019, D-001; plan.md,
 * DT-001; T-017).
 *
 * <p>Percorre as despesas na ordem do arquivo. Para cada uma aplica as etapas da lista declarada
 * em {@link #etapas}, <b>o único lugar onde a ordem da seção 8 existe</b>. Cada etapa responde
 * "segue" ou "recusa com este motivo"; a primeira recusa encerra a despesa e as seguintes não são
 * avaliadas, de modo que cada despesa tem no máximo um motivo. Uma despesa recusada não consome
 * saldo: esta passagem não toca em saldo, e só as {@link AvaliacaoDaDespesa.Elegivel} seguem.
 *
 * <p>A validação do arquivo inteiro vem antes (T-007, {@link ValidadorDeArquivo}): quem chama só
 * chega aqui com uma {@link Entrada} aceita. Os dois registros em memória (os {@code id} vistos e
 * as chaves de duplicata preservadas) nascem a cada chamada de {@link #avaliar}, então a mesma
 * instância pode ser reutilizada e o resultado só depende da entrada.
 */
final class PassagemA {

    /** Uma etapa da lista: segue (vazio) ou recusa com o motivo devolvido. */
    @FunctionalInterface
    private interface Etapa {
        Optional<Motivo> aplicar(Andamento andamento);
    }

    /** A despesa em andamento: a bruta e a lida pelo passo 1a, que as etapas seguintes refinam. */
    private static final class Andamento {
        private final DespesaBruta bruta;
        private Despesa despesa;

        private Andamento(DespesaBruta bruta) {
            this.bruta = bruta;
        }

        /** Aplica uma etapa que devolve {@link ResultadoDaValidacao}: guarda a despesa que segue. */
        private Optional<Motivo> seguir(ResultadoDaValidacao resultado) {
            return switch (resultado) {
                case ResultadoDaValidacao.Valida v -> {
                    despesa = v.despesa();
                    yield Optional.empty();
                }
                case ResultadoDaValidacao.Invalida i -> Optional.of(i.motivo());
            };
        }
    }

    private final Periodo periodo;
    private final Politica politica;
    private final TabelaDeCambio cambio;

    /** Sem tabela de câmbio: só despesas em BRL são calculadas (RN-015). */
    PassagemA(Periodo periodo, Politica politica) {
        this(periodo, politica, TabelaDeCambio.vazia());
    }

    PassagemA(Periodo periodo, Politica politica, TabelaDeCambio cambio) {
        this.periodo = Objects.requireNonNull(periodo, "periodo");
        this.politica = Objects.requireNonNull(politica, "politica");
        this.cambio = Objects.requireNonNull(cambio, "cambio");
    }

    /** Uma avaliação por despesa, na mesma ordem e com o mesmo tamanho da lista recebida. */
    List<AvaliacaoDaDespesa> avaliar(List<DespesaBruta> brutas) {
        List<Etapa> etapas = etapas();
        List<AvaliacaoDaDespesa> avaliacoes = new ArrayList<>(brutas.size());
        for (DespesaBruta bruta : brutas) {
            avaliacoes.add(avaliarUma(bruta, etapas));
        }
        return List.copyOf(avaliacoes);
    }

    private static AvaliacaoDaDespesa avaliarUma(DespesaBruta bruta, List<Etapa> etapas) {
        Andamento andamento = new Andamento(bruta);
        for (Etapa etapa : etapas) {
            Optional<Motivo> recusa = etapa.aplicar(andamento);
            if (recusa.isPresent()) {
                return new AvaliacaoDaDespesa.Recusada(bruta, Optional.ofNullable(andamento.despesa), recusa.get());
            }
        }
        return new AvaliacaoDaDespesa.Elegivel(bruta, andamento.despesa);
    }

    /**
     * A ordem da seção 8, passos 1 a 4, declarada aqui e só aqui. Os registros de {@code id} e de
     * duplicata são criados junto, para valerem por uma única execução.
     */
    private List<Etapa> etapas() {
        RegistroDeIds ids = new RegistroDeIds();
        RegistroDeDuplicatas duplicatas = new RegistroDeDuplicatas();
        return List.of(
                /* 1b */ a -> ids.registrar(a.bruta),
                /* 1a */ a -> a.seguir(ValidacaoDeCampos.validar(a.bruta)),
                /* 1c */ a -> a.seguir(ValidacaoDoValor.validar(a.despesa)),
                /* 1c' conversão (RN-015) */ a -> a.seguir(ValidacaoDeConversao.validar(a.despesa, cambio)),
                /* 1d */ a -> a.seguir(ValidacaoDeEstorno.validar(a.despesa)),
                /* 2a */ a -> a.seguir(ValidacaoDeCompetencia.validar(a.despesa, periodo)),
                /* 2b */ a -> a.seguir(ValidacaoDeCategoria.validar(a.despesa, politica)),
                /* 3  */ a -> a.seguir(ValidacaoDeNotaFiscal.validar(a.despesa, politica)),
                /* 4  */ a -> duplicatas.registrar(a.despesa));
    }
}
