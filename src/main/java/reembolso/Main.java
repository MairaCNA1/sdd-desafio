package reembolso;

/**
 * Ponto de entrada do jar: repassa os argumentos à {@link Cli} e sai com o código que ela devolve
 * (plan.md, DT-007; T-025).
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(Cli.executar(args, System.err));
    }
}
