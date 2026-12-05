package reembolso.nucleo;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Leva uma despesa de teste pela passagem A real (período de julho de 2026, política v3) e devolve
 * a {@link Despesa} elegível: valor arredondado, categoria normalizada. Falha se a passagem A
 * recusar. Serve aos testes das passagens B e C, que só recebem despesas elegíveis.
 */
final class ElegivelDeTeste {

    static final Periodo JULHO = new Periodo(
            YearMonth.of(2026, 7), LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 31));

    private ElegivelDeTeste() {}

    static Despesa de(DespesaBrutaDeTeste bruta) {
        AvaliacaoDaDespesa a = new PassagemA(JULHO, Politica.v3()).avaliar(List.of(bruta.build())).get(0);
        return assertInstanceOf(AvaliacaoDaDespesa.Elegivel.class, a).despesa();
    }
}
