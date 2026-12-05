package reembolso.entrada;

/**
 * Falha no nível do arquivo: entrada ilegível, chave repetida, estrutura ou período inválidos
 * (RN-012). Não há resultado; a CLI converte em mensagem legível e código de saída 1 (DT-007).
 *
 * <p>É não verificada: o leitor e o núcleo a lançam, e só a CLI a trata.
 */
public final class ErroDeEntrada extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ErroDeEntrada(String mensagem) {
        super(mensagem);
    }

    public ErroDeEntrada(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
