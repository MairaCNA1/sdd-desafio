package reembolso.nucleo;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Parâmetros da política de reembolso (T-002; plan.md, seção 4 e DT-005).
 *
 * <p>Objeto imutável criado no código e injetado no motor. Reúne só os valores e o cálculo do
 * limite efetivo; não aplica regra de negócio a despesas (isso é das tasks seguintes). Todos os
 * valores monetários e fatores são {@link BigDecimal}, em escala 2.
 *
 * <ul>
 *   <li>RN-001: alimentação, saldo diário de 60,00
 *   <li>RN-002: transporte urbano, saldo diário de 80,00
 *   <li>RN-003: hospedagem, 250,00 por diária
 *   <li>RN-005: nota fiscal exigida acima de 100,00 (estritamente maior)
 *   <li>RN-006: fator de viagem 1,50 sobre o limite normal
 * </ul>
 */
public record Politica(
        BigDecimal limiteAlimentacao,
        BigDecimal limiteTransporte,
        BigDecimal limiteHospedagemPorDiaria,
        BigDecimal fatorViagem,
        BigDecimal limiarNotaFiscal) {

    private static final int ESCALA = 2;

    /** Valida e normaliza para escala 2, para que a igualdade e a saída sejam previsíveis. */
    public Politica {
        limiteAlimentacao = positivoEmEscala2(limiteAlimentacao, "limiteAlimentacao");
        limiteTransporte = positivoEmEscala2(limiteTransporte, "limiteTransporte");
        limiteHospedagemPorDiaria =
                positivoEmEscala2(limiteHospedagemPorDiaria, "limiteHospedagemPorDiaria");
        fatorViagem = positivoEmEscala2(fatorViagem, "fatorViagem");
        limiarNotaFiscal = positivoEmEscala2(limiarNotaFiscal, "limiarNotaFiscal");
    }

    /** A política v3 do RH, com os valores da spec 1.2. */
    public static Politica v3() {
        return new Politica(
                new BigDecimal("60.00"),
                new BigDecimal("80.00"),
                new BigDecimal("250.00"),
                new BigDecimal("1.50"),
                new BigDecimal("100.00"));
    }

    /** Limite diário de alimentação: 60,00, ou 90,00 em viagem (RN-001, RN-006). */
    public BigDecimal limiteAlimentacao(boolean emViagem) {
        return aplicarViagem(limiteAlimentacao, emViagem);
    }

    /** Limite diário de transporte urbano: 80,00, ou 120,00 em viagem (RN-002, RN-006). */
    public BigDecimal limiteTransporte(boolean emViagem) {
        return aplicarViagem(limiteTransporte, emViagem);
    }

    /**
     * Limite de uma despesa de hospedagem: 250,00 por diária, ou 375,00 em viagem, multiplicado
     * pela quantidade de diárias (RN-003, RN-006). Não há teto para a quantidade (plan.md, DT-011).
     *
     * @param quantidadeDiarias inteiro positivo, já validado pela RN-012
     */
    public BigDecimal limiteHospedagem(boolean emViagem, BigInteger quantidadeDiarias) {
        Objects.requireNonNull(quantidadeDiarias, "quantidadeDiarias");
        if (quantidadeDiarias.signum() <= 0) {
            throw new IllegalArgumentException("quantidadeDiarias deve ser positiva");
        }
        return aplicarViagem(limiteHospedagemPorDiaria, emViagem)
                .multiply(new BigDecimal(quantidadeDiarias))
                .setScale(ESCALA, RoundingMode.HALF_UP);
    }

    /**
     * Nota fiscal é exigida quando o valor, já arredondado, é estritamente maior que o limiar
     * (RN-005). Usa {@code compareTo}, nunca {@code equals}, para ignorar diferença de escala.
     */
    public boolean exigeNotaFiscal(BigDecimal valorArredondado) {
        Objects.requireNonNull(valorArredondado, "valorArredondado");
        return valorArredondado.compareTo(limiarNotaFiscal) > 0;
    }

    private BigDecimal aplicarViagem(BigDecimal base, boolean emViagem) {
        return emViagem ? base.multiply(fatorViagem).setScale(ESCALA, RoundingMode.HALF_UP) : base;
    }

    private static BigDecimal positivoEmEscala2(BigDecimal valor, String nome) {
        Objects.requireNonNull(valor, nome);
        if (valor.signum() <= 0) {
            throw new IllegalArgumentException(nome + " deve ser positivo");
        }
        return valor.setScale(ESCALA, RoundingMode.UNNECESSARY);
    }
}
