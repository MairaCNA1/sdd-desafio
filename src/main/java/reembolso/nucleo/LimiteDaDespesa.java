package reembolso.nucleo;

import java.math.BigDecimal;

/**
 * Passo 5, segunda metade: o limite que vale para uma despesa (spec 2.0, seção 8, passo 5; RN-001,
 * RN-002, RN-003, RN-006, RN-016, AMB-008, AMB-017; T-019, T-031).
 *
 * <p>O limite vem da regra da categoria na {@link Politica}: o limite base, vezes o fator quando a
 * despesa é em viagem, e, se a categoria é por diária, vezes a {@code quantidade_diarias}. Para
 * categorias por dia esse é o teto do dia, o valor de {@code limite_aplicado}; o saldo diário é
 * consumido depois (T-020, T-021). A condição de viagem é a do campo {@code em_viagem} (ausente vale
 * falso), nunca deduzida de outro dado (AMB-007). Sem estado.
 */
final class LimiteDaDespesa {

    private LimiteDaDespesa() {}

    /**
     * Limite da despesa, em escala 2. A despesa já passou na passagem A, então a categoria está na
     * política; outra categoria é erro de programação e lança {@link IllegalArgumentException}.
     */
    static BigDecimal de(Despesa despesa, Politica politica) {
        return politica.limite(despesa.categoria(), despesa.emViagem(), despesa.quantidadeDiarias());
    }
}
