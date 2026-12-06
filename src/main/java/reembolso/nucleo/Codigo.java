package reembolso.nucleo;

/**
 * Códigos de motivo e de aviso da saída (spec 2.0, seção 4.2). Nada além deles.
 *
 * <p>{@link #COMPETENCIA_INCONSISTENTE} e {@link #CENTRO_CUSTO_SEM_POLITICA} são códigos de aviso;
 * os demais são motivos ({@link #COTACAO_INDISPONIVEL}, RN-015, D-006).
 */
public enum Codigo {
    DADOS_INVALIDOS,
    VALOR_NEGATIVO,
    FORA_DA_COMPETENCIA,
    CATEGORIA_NAO_REEMBOLSAVEL,
    NOTA_FISCAL_AUSENTE,
    DUPLICATA,
    VIAGEM_INCONSISTENTE,
    SALDO_DIARIO_ESGOTADO,
    LIMITE_EXCEDIDO,
    COMPETENCIA_INCONSISTENTE,
    COTACAO_INDISPONIVEL,
    CENTRO_CUSTO_SEM_POLITICA
}
