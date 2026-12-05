package reembolso.nucleo;

import java.util.Objects;

/** A justificativa de uma despesa não integral: um código e uma descrição legível (AMB-019). */
public record Motivo(Codigo codigo, String descricao) {

    public Motivo {
        Objects.requireNonNull(codigo, "codigo");
        Objects.requireNonNull(descricao, "descricao");
    }
}
