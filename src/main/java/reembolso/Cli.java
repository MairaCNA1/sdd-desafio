package reembolso;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.function.Function;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;
import reembolso.entrada.LeitorDeEntrada;
import reembolso.entrada.LeitorDeCambio;
import reembolso.entrada.LeitorDePolitica;
import reembolso.nucleo.PoliticaDeReembolso;
import reembolso.nucleo.Processador;
import reembolso.nucleo.ResultadoGeral;
import reembolso.nucleo.TabelaDeCambio;
import reembolso.saida.EscritorDeSaida;

/**
 * Linha de comando (plan.md, DT-006 e DT-007; T-025, T-026). {@link #executar} recebe os argumentos
 * e devolve o código de saída, para ser testada sem iniciar outra JVM; {@link Main} só chama e sai.
 *
 * <p>Códigos de saída:
 *
 * <ul>
 *   <li>0: sucesso, inclusive com despesas recusadas e com lista de despesas vazia (são resultado,
 *       não erro);
 *   <li>1: entrada, política ({@code --politica}) ou câmbio ({@code --cambio}) inexistente, ilegível
 *       ou inválido no nível do arquivo (RN-012, AMB-036): mensagem em
 *       {@code stderr} e nenhum arquivo de saída criado;
 *   <li>2: uso incorreto (argumento faltando, desconhecido ou repetido, comando diferente de
 *       {@code calcular}, ou {@code --output} igual a {@code --input}, {@code --politica} ou
 *       {@code --cambio}): mensagem e uso em
 *       {@code stderr}, nada tocado em disco;
 *   <li>3: erro ao gravar a saída (por exemplo, diretório inexistente) ou erro interno inesperado:
 *       mensagem curta em {@code stderr}, sem pilha de chamadas.
 * </ul>
 *
 * <p>Ordem (DT-006): ler, calcular e serializar tudo em memória; só então gravar o arquivo de saída
 * (criado ou sobrescrito, em UTF-8). Um erro antes da gravação nunca deixa saída parcial. A entrada
 * nunca é alterada.
 */
public final class Cli {

    static final int SUCESSO = 0;
    static final int ENTRADA_INVALIDA = 1;
    static final int USO_INCORRETO = 2;
    static final int ERRO_DE_GRAVACAO_OU_INTERNO = 3;

    private Cli() {}

    public static int executar(String[] args, PrintStream err) {
        return executar(args, err, null);
    }

    /**
     * Variante com o cálculo injetado, para testar o erro interno inesperado; com {@code calculo}
     * nulo, usa o {@link Processador} montado com a política e o câmbio dos argumentos.
     */
    static int executar(String[] args, PrintStream err, Function<EntradaBruta, ResultadoGeral> calculo) {
        Objects.requireNonNull(err, "err");
        Argumentos argumentos;
        try {
            argumentos = Argumentos.interpretar(args);
        } catch (Argumentos.UsoIncorreto e) {
            return usoIncorreto(err, e.getMessage());
        }
        for (Path protegido : new Path[] {argumentos.entrada(), argumentos.politica(), argumentos.cambio()}) {
            if (protegido != null && mesmoArquivo(protegido, argumentos.saida())) {
                return usoIncorreto(err, "--output não pode ser o mesmo arquivo de "
                        + (protegido == argumentos.entrada() ? "--input"
                                : protegido == argumentos.politica() ? "--politica" : "--cambio")
                        + ": os arquivos lidos nunca são alterados.");
            }
        }

        byte[] saida;
        try {
            // Política e câmbio são lidos antes de examinar qualquer despesa (AMB-036).
            PoliticaDeReembolso politica = argumentos.politica() == null
                    ? PoliticaDeReembolso.v3() : LeitorDePolitica.ler(argumentos.politica());
            TabelaDeCambio tabela = argumentos.cambio() == null
                    ? TabelaDeCambio.vazia() : LeitorDeCambio.ler(argumentos.cambio());
            EntradaBruta bruta = LeitorDeEntrada.ler(argumentos.entrada());
            Function<EntradaBruta, ResultadoGeral> efetivo =
                    calculo != null ? calculo : Processador.de(politica, tabela)::processar;
            saida = EscritorDeSaida.serializar(efetivo.apply(bruta));
        } catch (ErroDeEntrada e) {
            err.println("Erro na entrada: " + e.getMessage());
            return ENTRADA_INVALIDA;
        } catch (RuntimeException | StackOverflowError e) {
            err.println("Erro interno inesperado: " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " (" + e.getMessage() + ")") + ". Nenhuma saída foi gravada.");
            return ERRO_DE_GRAVACAO_OU_INTERNO;
        }

        try {
            Files.write(argumentos.saida(), saida);
        } catch (IOException | RuntimeException e) {
            err.println("Erro ao gravar a saída em " + argumentos.saida() + ": " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " (" + e.getMessage() + ")") + ".");
            return ERRO_DE_GRAVACAO_OU_INTERNO;
        }
        return SUCESSO;
    }

    private static int usoIncorreto(PrintStream err, String mensagem) {
        err.println("Erro: " + mensagem);
        err.println(Argumentos.USO);
        return USO_INCORRETO;
    }

    /** Mesmo caminho, ou mesmo arquivo quando os dois existem (links, caminhos relativos). */
    private static boolean mesmoArquivo(Path entrada, Path saida) {
        if (entrada.toAbsolutePath().normalize().equals(saida.toAbsolutePath().normalize())) {
            return true;
        }
        try {
            return Files.exists(entrada) && Files.exists(saida) && Files.isSameFile(entrada, saida);
        } catch (IOException e) {
            return false;
        }
    }
}
