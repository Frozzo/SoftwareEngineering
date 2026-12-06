package unolegends.model;

import java.util.Set;

import unolegends.model.rules.IStrategiaAccumuloPenalita;
import unolegends.model.rules.IStrategiaCondizioneSconfitta;
import unolegends.model.rules.IStrategiaFinePartita;
import unolegends.model.rules.impl.StrategiaAccumuloValoreCrescente;
import unolegends.model.rules.impl.StrategiaCompatibilitaCarte;
import unolegends.model.rules.impl.StrategiaFinePartitaEndless;
import unolegends.model.rules.impl.StrategiaFinePartitaStandard;
import unolegends.model.rules.impl.StrategiaNessunAccumulo;
import unolegends.model.rules.impl.StrategiaPenalitaMancatoUno;
import unolegends.model.rules.impl.StrategiaPescaFinoAGiocabile;
import unolegends.model.rules.impl.StrategiaPescaSingola;
import unolegends.model.rules.impl.StrategiaSconfittaNoMercy;
import unolegends.model.rules.impl.StrategiaSconfittaStandard;
import unolegends.model.rules.impl.StrategiaVittoriaStandard;

/**
 * GRASP <b>Pure Fabrication / Simple Factory</b> per la creazione di
 * {@link RegoleDiGioco}.
 *
 * <p>
 * Separa la scelta e l'istanziazione delle strategie concrete
 * ({@code unolegends.model.rules.impl})
 * dal Context {@link RegoleDiGioco}, che dipende così esclusivamente dalle
 * interfacce
 * {@code IStrategia*} (Low Coupling e Open-Closed Principle). La strategia di
 * pesca
 * volontaria dipende dalla modalità, mentre sconfitta
 * ({@link OpzionePartita#MERCY_RULE}),
 * fine partita ({@link OpzionePartita#ENDLESS}) e accumulo
 * ({@link OpzionePartita#STACKING})
 * sono componibili liberamente.
 * </p>
 */
public final class RegoleFactory {
    /** Numero di carte che fa scattare l'eliminazione con l'opzione Mercy Rule. */
    public static final int SOGLIA_ELIMINAZIONE_NO_MERCY = 25;

    private RegoleFactory() {
    }

    /**
     * Crea il set di regole corrispondente alla modalità e alle opzioni
     * configurate.
     */
    public static RegoleDiGioco creaPer(ConfigurazionePartita config) {
        return switch (config.modalita()) {
            case NORMALE -> standard(config.opzioni());
            case NO_MERCY -> noMercy(config.opzioni());
        };
    }

    /** Regole della partita normale con le opzioni scelte (pesca singola). */
    public static RegoleDiGioco standard(Set<OpzionePartita> opzioni) {
        return new RegoleDiGioco(
                new StrategiaVittoriaStandard(),
                condizioneSconfitta(opzioni),
                new StrategiaCompatibilitaCarte(),
                new StrategiaPescaSingola(),
                new StrategiaPenalitaMancatoUno(),
                finePartita(opzioni),
                accumulo(opzioni));
    }

    /**
     * Regole della No Mercy con le opzioni scelte (pesca fino a carta giocabile).
     */
    public static RegoleDiGioco noMercy(Set<OpzionePartita> opzioni) {
        return new RegoleDiGioco(
                new StrategiaVittoriaStandard(),
                condizioneSconfitta(opzioni),
                new StrategiaCompatibilitaCarte(),
                new StrategiaPescaFinoAGiocabile(),
                new StrategiaPenalitaMancatoUno(),
                finePartita(opzioni),
                accumulo(opzioni));
    }

    private static IStrategiaCondizioneSconfitta condizioneSconfitta(Set<OpzionePartita> opzioni) {
        return opzioni.contains(OpzionePartita.MERCY_RULE)
                ? new StrategiaSconfittaNoMercy(SOGLIA_ELIMINAZIONE_NO_MERCY)
                : new StrategiaSconfittaStandard();
    }

    private static IStrategiaFinePartita finePartita(Set<OpzionePartita> opzioni) {
        return opzioni.contains(OpzionePartita.ENDLESS)
                ? new StrategiaFinePartitaEndless()
                : new StrategiaFinePartitaStandard();
    }

    private static IStrategiaAccumuloPenalita accumulo(Set<OpzionePartita> opzioni) {
        return opzioni.contains(OpzionePartita.STACKING)
                ? new StrategiaAccumuloValoreCrescente()
                : new StrategiaNessunAccumulo();
    }
}
