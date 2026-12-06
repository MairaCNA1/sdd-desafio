package reembolso.nucleo;

import java.util.Locale;
import java.util.Optional;

/**
 * As três categorias da política v3 e seus nomes (spec 1.4, RN-009, AMB-012; T-014). Desde a
 * spec 2.0 o conjunto de categorias reembolsáveis vem da {@link Politica} aplicada (RN-014); este
 * enum é só o rótulo das três categorias da v3 e a normalização de caixa.
 *
 * <p>A comparação ignora diferenças de maiúsculas e minúsculas e nenhuma outra normalização é
 * feita: acento, espaço no fim e variações de escrita tornam a categoria desconhecida. A caixa é
 * tratada com {@link Locale#ROOT}, para o resultado não depender do idioma do computador (plan.md,
 * DT-011-A).
 */
enum Categoria {
    ALIMENTACAO("alimentacao"),
    TRANSPORTE_URBANO("transporte_urbano"),
    HOSPEDAGEM("hospedagem");

    private final String nome;

    Categoria(String nome) {
        this.nome = nome;
    }

    /** O nome da categoria como a spec o escreve (minúsculas). */
    String nome() {
        return nome;
    }

    /** A categoria do texto da entrada, ignorando só a caixa; vazio se não for reembolsável. */
    static Optional<Categoria> de(String texto) {
        String normalizado = normalizar(texto);
        for (Categoria categoria : values()) {
            if (categoria.nome.equals(normalizado)) {
                return Optional.of(categoria);
            }
        }
        return Optional.empty();
    }

    /** Minúsculas com {@link Locale#ROOT}; é a única normalização da categoria (RN-009). */
    static String normalizar(String texto) {
        return texto.toLowerCase(Locale.ROOT);
    }
}
