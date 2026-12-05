package reembolso;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Argumentos da linha de comando {@code calcular --input despesas.json --output resultado.json}
 * (plan.md, DT-007; T-025). Só interpreta os argumentos: não toca o disco, não confere se o arquivo
 * existe e não cria nada. As opções podem vir em qualquer ordem, cada uma exatamente uma vez; a
 * forma {@code --input=arquivo} não existe.
 *
 * @param entrada caminho do JSON de despesas
 * @param saida caminho do JSON de resultado a gravar
 */
record Argumentos(Path entrada, Path saida) {

    static final String COMANDO = "calcular";
    static final String USO = "Uso: java -jar motor-reembolso.jar " + COMANDO
            + " --input despesas.json --output resultado.json";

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
        int i = 1;
        while (i < args.length) {
            String opcao = args[i];
            boolean ehInput = "--input".equals(opcao);
            if (!ehInput && !"--output".equals(opcao)) {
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
            if (ehInput) {
                if (entrada != null) {
                    throw new UsoIncorreto("A opção --input foi informada mais de uma vez.");
                }
                entrada = caminho;
            } else {
                if (saida != null) {
                    throw new UsoIncorreto("A opção --output foi informada mais de uma vez.");
                }
                saida = caminho;
            }
            i += 2;
        }
        if (entrada == null) {
            throw new UsoIncorreto("Faltou a opção --input.");
        }
        if (saida == null) {
            throw new UsoIncorreto("Faltou a opção --output.");
        }
        return new Argumentos(entrada, saida);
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
