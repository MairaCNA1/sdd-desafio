package reembolso;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Argumentos da linha de comando
 * {@code calcular --input despesas.json --output resultado.json [--politica politica.json] [--cambio cambio.json]}
 * (plan.md, DT-007; spec 2.0, AMB-036; T-025, T-038). Só interpreta os argumentos: não toca o disco, não
 * confere se o arquivo existe e não cria nada. As opções podem vir em qualquer ordem, cada uma no máximo
 * uma vez ({@code --input} e {@code --output} são obrigatórias, {@code --politica} e {@code --cambio}
 * opcionais); a forma {@code --input=arquivo} não existe.
 *
 * @param entrada caminho do JSON de despesas
 * @param saida caminho do JSON de resultado a gravar
 * @param politica caminho do JSON de política, ou nulo (vale a política v3 embutida)
 * @param cambio caminho do JSON de câmbio, ou nulo (vale só BRL)
 */
record Argumentos(Path entrada, Path saida, Path politica, Path cambio) {

    static final String COMANDO = "calcular";
    static final String USO = "Uso: java -jar motor-reembolso.jar " + COMANDO
            + " --input despesas.json --output resultado.json [--politica politica.json] [--cambio cambio.json]";

    private static final String INPUT = "--input";
    private static final String OUTPUT = "--output";
    private static final String POLITICA = "--politica";
    private static final String CAMBIO = "--cambio";

    Argumentos(Path entrada, Path saida) {
        this(entrada, saida, null, null);
    }

    /** Uso incorreto da linha de comando (código de saída 2). */
    static final class UsoIncorreto extends RuntimeException {
        private static final long serialVersionUID = 1L;

        UsoIncorreto(String mensagem) {
            super(mensagem);
        }
    }

    static Argumentos interpretar(String[] args) {
        if (args == null || args.length == 0) {
            throw new UsoIncorreto("Faltou o comando '" + COMANDO + "'.");
        }
        if (!COMANDO.equals(args[0])) {
            throw new UsoIncorreto("Comando desconhecido: '" + args[0] + "'. O único comando é '" + COMANDO + "'.");
        }
        Path entrada = null;
        Path saida = null;
        Path politica = null;
        Path cambio = null;
        int i = 1;
        while (i < args.length) {
            String opcao = args[i];
            if (!INPUT.equals(opcao) && !OUTPUT.equals(opcao) && !POLITICA.equals(opcao) && !CAMBIO.equals(opcao)) {
                throw new UsoIncorreto("Argumento desconhecido: '" + opcao + "'.");
            }
            if (i + 1 >= args.length) {
                throw new UsoIncorreto("A opção " + opcao + " precisa de um valor.");
            }
            String valor = args[i + 1];
            if (valor.startsWith("--")) {
                throw new UsoIncorreto("A opção " + opcao + " precisa de um valor, mas veio '" + valor + "'.");
            }
            Path caminho = caminho(opcao, valor);
            switch (opcao) {
                case INPUT -> {
                    repetida(opcao, entrada);
                    entrada = caminho;
                }
                case OUTPUT -> {
                    repetida(opcao, saida);
                    saida = caminho;
                }
                case POLITICA -> {
                    repetida(opcao, politica);
                    politica = caminho;
                }
                default -> {
                    repetida(opcao, cambio);
                    cambio = caminho;
                }
            }
            i += 2;
        }
        if (entrada == null) {
            throw new UsoIncorreto("Faltou a opção --input.");
        }
        if (saida == null) {
            throw new UsoIncorreto("Faltou a opção --output.");
        }
        return new Argumentos(entrada, saida, politica, cambio);
    }

    private static void repetida(String opcao, Path anterior) {
        if (anterior != null) {
            throw new UsoIncorreto("A opção " + opcao + " foi informada mais de uma vez.");
        }
    }

    private static Path caminho(String opcao, String valor) {
        if (valor.isBlank()) {
            throw new UsoIncorreto("A opção " + opcao + " precisa de um caminho de arquivo, mas veio vazia.");
        }
        try {
            return Path.of(valor);
        } catch (InvalidPathException e) {
            throw new UsoIncorreto("Caminho inválido em " + opcao + ": '" + valor + "'.");
        }
    }
}
