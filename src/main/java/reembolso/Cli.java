package reembolso;

import java.io.PrintStream;
import java.util.Objects;

/**
 * Linha de comando (plan.md, DT-007; T-025). {@link #executar} recebe os argumentos e devolve o
 * código de saída, para ser testada sem iniciar outra JVM; {@link Main} só chama e sai.
 *
 * <p>Códigos: 0 sucesso, 1 entrada inválida, 2 uso incorreto, 3 erro de gravação ou interno. Nesta
 * task só o 2 existe: argumento faltando, desconhecido ou repetido, ou comando diferente de
 * {@code calcular}, imprime a mensagem e o uso em {@code stderr} e devolve 2, sem tocar o disco. Com
 * argumentos corretos, ler, calcular, serializar e gravar (códigos 0, 1 e 3) é a T-026.
 */
public final class Cli {

    static final int USO_INCORRETO = 2;

    private Cli() {}

    public static int executar(String[] args, PrintStream err) {
        Objects.requireNonNull(err, "err");
        Argumentos argumentos;
        try {
            argumentos = Argumentos.interpretar(args);
        } catch (Argumentos.UsoIncorreto e) {
            err.println("Erro: " + e.getMessage());
            err.println(Argumentos.USO);
            return USO_INCORRETO;
        }
        return calcular(argumentos);
    }

    /** Ligação com leitor, núcleo e escritor: T-026. */
    private static int calcular(Argumentos argumentos) {
        throw new UnsupportedOperationException("T-026: ligar leitor, núcleo e escritor");
    }
}
