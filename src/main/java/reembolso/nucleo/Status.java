package reembolso.nucleo;

/** Situação de uma despesa no resultado (spec 1.4, seção 4.2). */
public enum Status {
    APROVADA_INTEGRAL("aprovada_integral"),
    APROVADA_PARCIAL("aprovada_parcial"),
    RECUSADA("recusada");

    private final String texto;

    Status(String texto) {
        this.texto = texto;
    }

    /** Texto como sai no JSON de saída. */
    public String texto() {
        return texto;
    }
}
