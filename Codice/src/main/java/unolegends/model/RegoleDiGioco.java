package unolegends.model;

import java.util.List;

import unolegends.model.rules.IStrategiaAccumuloPenalita;
import unolegends.model.rules.IStrategiaCompatibilitaCarte;
import unolegends.model.rules.IStrategiaCondizioneSconfitta;
import unolegends.model.rules.IStrategiaCondizioneVittoria;
import unolegends.model.rules.IStrategiaFinePartita;
import unolegends.model.rules.IStrategiaPenalitaUno;
import unolegends.model.rules.IStrategiaPesca;
import unolegends.model.legend.IPassiva;

/**
 * Contenitore unico delle regole di gioco e delle relative strategie.
 *
 * <p>
 * È il punto di variazione protetto: {@link Partita} conosce soltanto
 * questa astrazione concreta, mentre le singole regole restano sostituibili.
 * È anche il punto in cui verranno applicate le abilità passive dei Legend,
 * perché tutte le domande "si può fare?" e "quante carte?" passano da qui.
 * </p>
 *
 * <p>
 * Si crea tramite la Simple Factory {@link RegoleFactory}, che sceglie e
 * istanzia
 * le strategie concrete lasciando questo Context accoppiato soltanto alle
 * interfacce
 * {@code IStrategia*}.
 * </p>
 *
 * <p>
 * <b>Passive dei Legend (Step 6).</b> Qui si combinano la regola della partita
 * e
 * le passive del giocatore: prima si calcola il risultato "base" con la
 * strategia,
 * poi lo si fa passare dagli hook di {@link IPassiva} del giocatore coinvolto.
 * Le
 * regole non sanno quali passive esistono.
 * </p>
 */
public class RegoleDiGioco {
    private final IStrategiaCondizioneVittoria strategiaVittoria;
    private final IStrategiaCondizioneSconfitta strategiaSconfitta;
    private final IStrategiaCompatibilitaCarte strategiaCompatibilitaCarte;
    private final IStrategiaPesca strategiaPescaVolontaria;
    private final IStrategiaPenalitaUno strategiaPenalitaUno;
    private final IStrategiaFinePartita strategiaFinePartita;
    private final IStrategiaAccumuloPenalita strategiaAccumulo;

    public RegoleDiGioco(IStrategiaCondizioneVittoria strategiaVittoria,
            IStrategiaCondizioneSconfitta strategiaSconfitta,
            IStrategiaCompatibilitaCarte strategiaCompatibilitaCarte,
            IStrategiaPesca strategiaPescaVolontaria,
            IStrategiaPenalitaUno strategiaPenalitaUno,
            IStrategiaFinePartita strategiaFinePartita,
            IStrategiaAccumuloPenalita strategiaAccumulo) {
        this.strategiaVittoria = strategiaVittoria;
        this.strategiaSconfitta = strategiaSconfitta;
        this.strategiaCompatibilitaCarte = strategiaCompatibilitaCarte;
        this.strategiaPescaVolontaria = strategiaPescaVolontaria;
        this.strategiaPenalitaUno = strategiaPenalitaUno;
        this.strategiaFinePartita = strategiaFinePartita;
        this.strategiaAccumulo = strategiaAccumulo;
    }

    /**
     * Stabilisce se il giocatore può giocare la carta candidata. Il giocatore è
     * passato anche se la regola standard non lo usa: servirà alle abilità
     * passive che modificano la compatibilità (es. Daltonico).
     *
     * <p>
     * Se c'è un accumulo dello stacking in corso (Step 5) la domanda cambia: non
     * conta più la compatibilità con la carta in cima, ma solo se la carta può
     * rispondere all'accumulo ({@link IStrategiaAccumuloPenalita}). Resta un unico
     * metodo "si può giocare?", così {@link Partita} non deve sapere quale delle
     * due
     * regole vale in quel momento.
     * </p>
     */
    public boolean isGiocabile(Giocatore giocatore, Carta candidata, Carta inCima, Partita partita) {
        Accumulo accumulo = partita.getAccumulo();
        if (accumulo != null) {
            // Con lo stacking contano solo i valori di pesca: le passive sulla
            // compatibilità (Daltonico, Arcobaleno) non valgono (decisione presa).
            return strategiaAccumulo.puoRispondere(candidata, accumulo);
        }
        Colore coloreAttivo = partita.getColoreAttuale();
        if (strategiaCompatibilitaCarte.puoGiocare(candidata, inCima, coloreAttivo)) {
            return true;
        }
        // Le passive possono solo aggiungere giocate: "base OR passive".
        return giocatore.getPassive().stream().anyMatch(p -> p.consenteGiocata(candidata, inCima, coloreAttivo));
    }

    /**
     * true se le carte di pesca si accumulano (stacking) invece di far pescare
     * subito il giocatore successivo. Lo chiede {@link Partita} quando un effetto
     * di
     * pesca applica la sua penalità.
     */
    public boolean isAccumuloAttivo() {
        return strategiaAccumulo.isAccumuloAttivo();
    }

    /**
     * true se il giocatore ha completato la partita (nelle regole attuali: ha
     * finito le carte). In partita normale è il vincitore; in Endless prende il
     * prossimo posto in classifica e la partita continua.
     */
    public boolean isVincitore(Giocatore giocatore, Partita partita) {
        return strategiaVittoria.isVincitore(giocatore, partita);
    }

    /**
     * true se la partita deve finire. {@link Partita} lo chiede ogni volta che un
     * giocatore esce di scena (terminato o eliminato).
     */
    public boolean isPartitaTerminata(Partita partita) {
        return strategiaFinePartita.isPartitaTerminata(partita);
    }

    public boolean isEliminato(Giocatore giocatore, Partita partita) {
        return strategiaSconfitta.isEliminato(giocatore, partita);
    }

    /**
     * Esegue la pesca volontaria del giocatore secondo la strategia configurata
     * (una carta nelle regole standard, fino a una carta giocabile in No Mercy).
     */
    public List<Carta> pescaVolontaria(Giocatore giocatore, Partita partita) {
        return strategiaPescaVolontaria.pesca(giocatore, partita);
    }

    /**
     * true se una passiva del bersaglio annulla completamente la penalità di pesca
     * (0 carte pescate e nessun salto del turno, es. La Roccia sul +2 singolo).
     */
    public boolean isPenalitaAnnullata(ContestoPesca contesto) {
        return contesto.numeroCarte() > 0
                && contesto.bersaglio().getPassive().stream().anyMatch(p -> p.annullaPenalitaPesca(contesto));
    }

    /**
     * Calcola quante carte deve pescare davvero il bersaglio di una pesca forzata:
     * se la penalità è annullata vale 0; altrimenti applica in sequenza gli sconti
     * delle passive del bersaglio (es. Salesman: una in meno), senza scendere sotto 0.
     */
    public int calcolaCartePescaForzata(ContestoPesca contesto) {
        if (isPenalitaAnnullata(contesto)) {
            return 0;
        }
        int carte = contesto.numeroCarte();
        for (IPassiva passiva : contesto.bersaglio().getPassive()) {
            carte = Math.max(0, passiva.modificaPescaForzata(contesto, carte));
        }
        return carte;
    }

    /**
     * Fra quante carte sceglie il giocatore quando pesca volontariamente (1 = pesca
     * normale, senza scelta). Più di 1 solo se la strategia di pesca lo ammette
     * (partita normale) e una passiva lo chiede, il ramo if (Doppia pesca
     * dell'Acrobata), o anche per personaggi nuovi.
     */
    public int getCarteTraCuiScegliereInPesca(Giocatore giocatore) {
        if (!strategiaPescaVolontaria.ammettePescaConScelta()) {
            return 1;
        }
        return giocatore.getPassive().stream()
                .mapToInt(IPassiva::getCarteTraCuiScegliereInPesca)
                .max()
                .orElse(1);
    }

    /**
     * Applica la penalità se il giocatore è rimasto con una carta senza dichiarare
     * UNO.
     *
     * @return true se la penalità è stata applicata
     */
    public boolean mancatoUno(Giocatore giocatore, boolean unoDichiarato, Partita partita) {
        if (giocatore.getMano().size() == 1 && !unoDichiarato) {
            strategiaPenalitaUno.applica(giocatore, partita);
            return true;
        }
        return false;
    }
}
