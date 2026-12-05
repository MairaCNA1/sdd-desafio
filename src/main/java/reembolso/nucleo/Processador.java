package reembolso.nucleo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;

/**
 * Ponto de entrada do núcleo (T-007; plan.md, seção 2): recebe a entrada bruta e devolve o
 * resultado. Só usa a biblioteca padrão do Java.
 *
 * <p>Ordem (spec, seção 8): primeiro a validação do arquivo inteiro ({@link ValidadorDeArquivo});
 * se falhar, lança {@link ErroDeEntrada} e <b>nenhuma despesa é examinada</b>. Depois vêm as
 * três passagens sobre as despesas.
 *
 * <p>Os avisos de competência ({@link AvisoDeCompetencia}, RN-007) são calculados aqui, a partir
 * do período, depois da validação do arquivo.
 *
 * <p>Estado desta task: com a lista de despesas vazia o resultado já é completo (PD-7). O
 * processamento de despesas (passos 1 a 7) é implementado pelas tasks T-009 a T-022; até lá, uma
 * lista não vazia lança {@link UnsupportedOperationException}. A CLI ainda não usa este ponto de
 * entrada (T-026).
 */
public final class Processador {

    private final Politica politica;

    public Processador(Politica politica) {
        this.politica = Objects.requireNonNull(politica, "politica");
    }

    public ResultadoGeral processar(EntradaBruta bruta) {
        Entrada entrada = ValidadorDeArquivo.validar(bruta);
        if (!entrada.despesas().isEmpty()) {
            throw new UnsupportedOperationException(
                    "Processamento de despesas ainda não implementado (tasks T-009 a T-022).");
        }
        BigDecimal zero = BigDecimal.ZERO.setScale(Dinheiro.ESCALA);
        List<Aviso> avisos =
                AvisoDeCompetencia.avaliar(entrada.periodo()).map(List::of).orElse(List.of());
        return new ResultadoGeral(
                entrada.colaboradorId(),
                entrada.periodo(),
                avisos,
                List.of(),
                new Totais(0, 0, 0, 0, zero, zero, zero));
    }
}
