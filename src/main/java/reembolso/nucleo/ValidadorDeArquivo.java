package reembolso.nucleo;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.regex.Pattern;
import reembolso.entrada.Bruto;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;

/**
 * Validação do arquivo inteiro, antes do passo 1 (spec 1.2, seção 8 e RN-012; T-007).
 *
 * <p>Falha → {@link ErroDeEntrada} legível e nenhum resultado. Exige: {@code colaborador.id} como
 * texto; {@code periodo.competencia} como texto {@code AAAA-MM} com mês 01 a 12; {@code inicio} e
 * {@code fim} como datas {@code AAAA-MM-DD} válidas, {@code inicio} não posterior a {@code fim}
 * ({@code inicio} igual a {@code fim} vale); {@code despesas} como lista (vazia vale).
 *
 * <p>{@code colaborador} ou {@code periodo} que não sejam objetos chegam aqui como campos
 * {@link Bruto#AUSENTE} (o leitor os trata como ausência) e caem na mesma rejeição. Divergência
 * entre {@code competencia} e {@code inicio}/{@code fim} <b>não</b> é erro (gera aviso, T-008).
 */
final class ValidadorDeArquivo {

    private static final Pattern COMPETENCIA = Pattern.compile("\\d{4}-(0[1-9]|1[0-2])");
    private static final Pattern DATA = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

    private ValidadorDeArquivo() {}

    static Entrada validar(EntradaBruta bruta) {
        String colaboradorId = colaboradorId(bruta.colaboradorId());
        YearMonth competencia = competencia(bruta.competencia());
        LocalDate inicio = data(bruta.inicio(), "periodo.inicio");
        LocalDate fim = data(bruta.fim(), "periodo.fim");
        if (inicio.isAfter(fim)) {
            throw erro("periodo.inicio (" + inicio + ") não pode ser posterior a periodo.fim (" + fim + ").");
        }
        var despesas = bruta.despesas().orElseThrow(
                () -> erro("despesas é obrigatório e deve ser uma lista (pode estar vazia)."));
        return new Entrada(colaboradorId, new Periodo(competencia, inicio, fim), despesas);
    }

    private static String colaboradorId(Bruto id) {
        if (id instanceof Bruto.Texto texto) {
            return texto.valor();
        }
        throw erro("colaborador.id é obrigatório e deve ser texto" + encontrado(id) + ".");
    }

    private static YearMonth competencia(Bruto competencia) {
        if (competencia instanceof Bruto.Texto texto && COMPETENCIA.matcher(texto.valor()).matches()) {
            return YearMonth.parse(texto.valor());
        }
        throw erro("periodo.competencia é obrigatório e deve ser texto no formato AAAA-MM "
                + "com mês de 01 a 12" + encontrado(competencia) + ".");
    }

    private static LocalDate data(Bruto data, String campo) {
        if (data instanceof Bruto.Texto texto && DATA.matcher(texto.valor()).matches()) {
            try {
                return LocalDate.parse(texto.valor());
            } catch (DateTimeException e) {
                // data de calendário inexistente, como 2026-02-30: cai na rejeição abaixo
            }
        }
        throw erro(campo + " é obrigatório e deve ser uma data válida no formato AAAA-MM-DD"
                + encontrado(data) + ".");
    }

    /** Descreve o que foi encontrado, para a mensagem de erro ser útil. */
    private static String encontrado(Bruto valor) {
        return switch (valor) {
            case Bruto.Ausente a -> " (ausente)";
            case Bruto.Nulo n -> " (encontrado null)";
            case Bruto.Texto t -> " (encontrado \"" + t.valor() + "\")";
            case Bruto.Numero n -> " (encontrado número " + n.valor().toPlainString() + ")";
            case Bruto.Booleano b -> " (encontrado " + b.valor() + ")";
            case Bruto.Outro o -> " (encontrado objeto ou lista)";
        };
    }

    private static ErroDeEntrada erro(String mensagem) {
        return new ErroDeEntrada("Entrada inválida: " + mensagem);
    }
}
