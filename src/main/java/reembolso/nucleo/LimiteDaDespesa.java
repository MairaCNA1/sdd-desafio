package reembolso.nucleo;

import java.math.BigDecimal;

/**
 * Passo 5, segunda metade: o limite que vale para uma despesa (spec 1.3, seção 8, passo 5; RN-001,
 * RN-002, RN-003, RN-006, AMB-008, AMB-017; T-019).
 *
 * <p>Alimentação e transporte: o teto do dia (60,00 ou 80,00; 90,00 ou 120,00 em viagem), que é o
 * valor de {@code limite_aplicado}; o saldo diário é consumido depois (T-020, T-021).
 * Hospedagem: o teto da despesa, 250,00 (375,00 em viagem) vezes a {@code quantidade_diarias}. Os
 * números vêm da {@link Politica}; esta classe só escolhe qual vale. A condição de viagem é a do
 * campo {@code em_viagem} (ausente vale falso), nunca deduzida de outro dado (AMB-007). Sem estado.
 */
final class LimiteDaDespesa {

    private LimiteDaDespesa() {}

    /**
     * Limite da despesa, em escala 2. A despesa já passou na passagem A, então a categoria é uma das
     * três da política; outra categoria é erro de programação e lança {@link IllegalArgumentException}.
     */
    static BigDecimal de(Despesa despesa, Politica politica) {
        Categoria categoria = Categoria.de(despesa.categoria())
                .orElseThrow(() -> new IllegalArgumentException(
                        "categoria fora da política: " + despesa.categoria()));
        return switch (categoria) {
            case ALIMENTACAO -> politica.limiteAlimentacao(despesa.emViagem());
            case TRANSPORTE_URBANO -> politica.limiteTransporte(despesa.emViagem());
            case HOSPEDAGEM -> politica.limiteHospedagem(despesa.emViagem(), despesa.quantidadeDiarias());
        };
    }
}
