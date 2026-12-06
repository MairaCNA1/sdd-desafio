package reembolso.nucleo;

/**
 * Códigos de motivo e de aviso da saída (spec 1.4, seção 4.2). Nada além deles.
 *
 * <p>{@link #COMPETENCIA_INCONSISTENTE} é o único código de aviso; os demais são motivos.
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
    COMPETENCIA_INCONSISTENTE
}
