package reembolso.nucleo;

import java.time.LocalDate;
import java.time.YearMonth;
import reembolso.entrada.Bruto;
import reembolso.entrada.EntradaBruta;
import reembolso.entrada.ErroDeEntrada;

/**
 * Validação do arquivo inteiro, antes do passo 1 (spec 1.4, seção 8 e RN-012; T-007).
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
        throw erro("colaborador.id é obrigatório e deve ser texto" + Formatos.encontrado(id) + ".");
    }

    private static YearMonth competencia(Bruto competencia) {
        if (competencia instanceof Bruto.Texto texto) {
            var ano = Formatos.competencia(texto.valor());
            if (ano.isPresent()) {
                return ano.get();
            }
        }
        throw erro("periodo.competencia é obrigatório e deve ser texto no formato AAAA-MM "
                + "com mês de 01 a 12" + Formatos.encontrado(competencia) + ".");
    }

    private static LocalDate data(Bruto data, String campo) {
        if (data instanceof Bruto.Texto texto) {
            var valida = Formatos.data(texto.valor());
            if (valida.isPresent()) {
                return valida.get();
            }
        }
        throw erro(campo + " é obrigatório e deve ser uma data válida no formato AAAA-MM-DD"
                + Formatos.encontrado(data) + ".");
    }

    private static ErroDeEntrada erro(String mensagem) {
        return new ErroDeEntrada("Entrada inválida: " + mensagem);
    }
}
