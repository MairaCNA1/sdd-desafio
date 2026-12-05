package reembolso.nucleo;

import java.time.YearMonth;
import java.util.Optional;

/**
 * Aviso {@code COMPETENCIA_INCONSISTENTE} (RN-007, AMB-010, PD-5; T-008).
 *
 * <p>Se {@code inicio} ou {@code fim} não pertencem ao mês de {@code competencia}, emite-se um
 * único aviso e o cálculo continua com {@code inicio} e {@code fim}: a competência é só um
 * rótulo. Período que cobre apenas parte do mês, dentro dele, não gera aviso. O período já foi
 * validado ({@link ValidadorDeArquivo}) quando chega aqui.
 */
final class AvisoDeCompetencia {

    private AvisoDeCompetencia() {}

    static Optional<Aviso> avaliar(Periodo periodo) {
        YearMonth competencia = periodo.competencia();
        boolean inicioDentro = YearMonth.from(periodo.inicio()).equals(competencia);
        boolean fimDentro = YearMonth.from(periodo.fim()).equals(competencia);
        if (inicioDentro && fimDentro) {
            return Optional.empty();
        }
        return Optional.of(new Aviso(
                Codigo.COMPETENCIA_INCONSISTENTE,
                TextosDeMotivo.competenciaInconsistente(periodo)));
    }
}
