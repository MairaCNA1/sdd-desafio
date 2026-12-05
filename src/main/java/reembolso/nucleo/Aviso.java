package reembolso.nucleo;

import java.util.Objects;

/** Observação que não impede o cálculo (hoje, só {@code COMPETENCIA_INCONSISTENTE}; RN-007). */
public record Aviso(Codigo codigo, String descricao) {

    public Aviso {
        Objects.requireNonNull(codigo, "codigo");
        Objects.requireNonNull(descricao, "descricao");
    }
}
