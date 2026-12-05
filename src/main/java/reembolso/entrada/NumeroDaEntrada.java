package reembolso.entrada;

import java.math.BigDecimal;

/**
 * Classifica o tamanho de um número da entrada pelo texto, antes de qualquer conversão
 * (RN-012 e AMB-022 da spec 1.3; D-003; plan.md, DT-012).
 *
 * <p>Um número bem formado é "de tamanho extremo" se passar de qualquer um destes limites, nesta
 * ordem (a primeira falha encerra, e só o último passo cria um {@link BigDecimal}):
 *
 * <ol>
 *   <li>mais de {@value #LIMITE} dígitos no coeficiente: todos os dígitos escritos antes do
 *       expoente, os da parte decimal e os zeros inclusive, sem sinal nem ponto;
 *   <li>expoente escrito fora do intervalo de −{@value #LIMITE} a +{@value #LIMITE};
 *   <li>mais de {@value #LIMITE} dígitos na parte inteira do valor, depois de aplicado o
 *       expoente (o valor zero nunca excede este limite).
 * </ol>
 *
 * <p>O texto precisa ser um número JSON bem formado (garantido pelo analisador). Depois dos dois
 * primeiros passos o {@code BigDecimal} tem no máximo {@value #LIMITE} dígitos e escala limitada,
 * então criá-lo é barato e seguro. O custo total é linear no tamanho do texto.
 */
final class NumeroDaEntrada {

    /** Limite único de dígitos de coeficiente, de dígitos inteiros e de módulo do expoente. */
    static final int LIMITE = 1000;

    /** Algarismos do módulo do maior expoente aceito ({@code 1000} tem quatro). */
    private static final int ALGARISMOS_DO_LIMITE_DO_EXPOENTE = 4;

    private NumeroDaEntrada() {}

    /**
     * @param texto o número como escrito no JSON, por exemplo {@code -1.5E+3}
     * @param escritoComoInteiro verdadeiro se o token é inteiro (sem parte decimal nem expoente)
     * @return {@link Bruto.Numero} dentro dos limites; {@link Bruto#NUMERO_EXTREMO} fora deles
     */
    static Bruto classificar(String texto, boolean escritoComoInteiro) {
        int posicaoDoExpoente = posicaoDoExpoente(texto);
        int fimDaMantissa = posicaoDoExpoente < 0 ? texto.length() : posicaoDoExpoente;

        if (digitosDoCoeficiente(texto, fimDaMantissa) > LIMITE) {
            return Bruto.NUMERO_EXTREMO;
        }
        if (posicaoDoExpoente >= 0 && expoenteForaDoLimite(texto, posicaoDoExpoente + 1)) {
            return Bruto.NUMERO_EXTREMO;
        }
        BigDecimal valor = new BigDecimal(texto);
        if (valor.signum() != 0 && valor.precision() - valor.scale() > LIMITE) {
            return Bruto.NUMERO_EXTREMO;
        }
        return new Bruto.Numero(valor, escritoComoInteiro);
    }

    private static int posicaoDoExpoente(String texto) {
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == 'e' || c == 'E') {
                return i;
            }
        }
        return -1;
    }

    /** Conta os algarismos da mantissa, sem o sinal e sem o ponto decimal. */
    private static int digitosDoCoeficiente(String texto, int fimDaMantissa) {
        int digitos = 0;
        for (int i = texto.charAt(0) == '-' ? 1 : 0; i < fimDaMantissa; i++) {
            if (texto.charAt(i) != '.') {
                digitos++;
            }
        }
        return digitos;
    }

    /** O módulo do expoente escrito passa de {@value #LIMITE}? Não converte expoentes enormes. */
    private static boolean expoenteForaDoLimite(String texto, int inicio) {
        int i = inicio;
        if (texto.charAt(i) == '+' || texto.charAt(i) == '-') {
            i++;
        }
        while (i < texto.length() - 1 && texto.charAt(i) == '0') {
            i++; // zeros à esquerda do expoente não contam
        }
        int algarismos = texto.length() - i;
        if (algarismos > ALGARISMOS_DO_LIMITE_DO_EXPOENTE) {
            return true;
        }
        return Integer.parseInt(texto, i, texto.length(), 10) > LIMITE;
    }
}
