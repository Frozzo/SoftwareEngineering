package unolegends.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Gestisce tutte le operazioni di pesca dal mazzo, il rimescolamento automatico
 * dagli scarti, le penalità di pesca (con passive dei Legend) e l'{@link Accumulo}
 * dello stacking.
 *
 * <p>GRASP <b>Pure Fabrication</b> (Extract Class da {@link Partita}): isola una
 * responsabilità altamente coesa con dati propri ({@link Mazzo} e {@link Accumulo}),
 * snellendo {@link Partita} senza esporre nuovi tipi fuori dal package {@code model}.</p>
 */
final class GestorePesca {
    private final Mazzo mazzo;
    private final PilaDegliScarti pilaDegliScarti;
    private final RegoleDiGioco regole;
    private final RegistroEventi registro;
    /**
     * Accumulo dello stacking in corso, oppure {@code null}. Se presente, il turno
     * successivo si apre in {@link FasePartita#RISPOSTA_STACKING}.
     */
    private Accumulo accumulo;

    GestorePesca(Mazzo mazzo, PilaDegliScarti pilaDegliScarti, RegoleDiGioco regole, RegistroEventi registro) {
        this.mazzo = mazzo;
        this.pilaDegliScarti = pilaDegliScarti;
        this.regole = regole;
        this.registro = registro;
    }

    int getNumeroCarteNelMazzo() {
        return mazzo.getNumeroCarte();
    }

    Accumulo getAccumulo() {
        return accumulo;
    }

    boolean haAccumulo() {
        return accumulo != null;
    }

    void azzeraAccumulo() {
        accumulo = null;
    }

    /**
     * Preleva una carta dal mazzo e la aggiunge alla mano del giocatore; se il mazzo
     * è vuoto, rimescola prima la pila degli scarti.
     */
    Carta pescaSingola(Giocatore giocatore) {
        Carta carta = mazzo.prelevaCarta();
        if (carta == null) {
            mazzo.rimescolaDaScarti(pilaDegliScarti);
            carta = mazzo.prelevaCarta();
        }
        if (carta != null) {
            giocatore.aggiungiCarta(carta);
        }
        return carta;
    }

    /** Pesca fino a {@code numero} carte, fermandosi se mazzo e scarti si esauriscono. */
    List<Carta> pescaCarte(Giocatore giocatore, int numero) {
        List<Carta> cartePescate = new ArrayList<>();
        for (int i = 0; i < numero; i++) {
            Carta carta = pescaSingola(giocatore);
            if (carta == null) {
                break;
            }
            cartePescate.add(carta);
        }
        return cartePescate;
    }

    /**
     * Pesca carte una alla volta finché la condizione di arresto diventa vera,
     * il giocatore raggiunge la soglia di eliminazione o le carte finiscono.
     * Non registra eventi: il chiamante registra l'evento appropriato (volontaria o forzata).
     */
    List<Carta> pescaFinoA(Giocatore giocatore, Predicate<Carta> condizioneDiArresto, Partita partita) {
        List<Carta> cartePescate = new ArrayList<>();
        while (true) {
            Carta carta = pescaSingola(giocatore);
            if (carta == null) {
                break;
            }
            cartePescate.add(carta);
            if (condizioneDiArresto.test(carta) || regole.isEliminato(giocatore, partita)) {
                break;
            }
        }
        return cartePescate;
    }

    List<Carta> applicaPescaFinoA(Giocatore bersaglio, Predicate<Carta> condizioneDiArresto,
            OriginePesca origine, Partita partita) {
        List<Carta> cartePescate = pescaFinoA(bersaglio, condizioneDiArresto, partita);
        registro.registra(EventoPartita.pescaForzata(bersaglio, cartePescate.size(), origine));
        return cartePescate;
    }

    List<Carta> applicaPescaForzata(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
        ContestoPesca contesto = new ContestoPesca(bersaglio, numeroCarte, origine);
        return applicaPescaForzataInterna(contesto, regole.isPenalitaAnnullata(contesto));
    }

    /**
     * Applica una penalità di pesca dovuta a una carta: se lo stacking è attivo la
     * aggiunge all'accumulo; altrimenti fa pescare subito {@code prossimoGiocatore}.
     *
     * @return {@code true} se {@code prossimoGiocatore} deve saltare il turno
     *         (stacking disattivo e penalità non annullata dalla passiva)
     */
    boolean applicaPenalita(int numeroCarte, OriginePesca origine, Giocatore prossimoGiocatore) {
        if (!regole.isAccumuloAttivo()) {
            boolean annullata = eseguiPenalitaSingola(prossimoGiocatore, numeroCarte, origine);
            return !annullata;
        }
        accumulo = accumulo == null ? Accumulo.apri(numeroCarte, origine) : accumulo.aggiungi(numeroCarte);
        registro.registra(EventoPartita.accumuloAumentato(accumulo.totale()));
        return false;
    }

    /**
     * Il giocatore di turno accetta l'accumulo corrente: l'accumulo viene azzerato e
     * si applica la relativa pesca forzata (tenendo conto delle passive).
     *
     * @return {@code true} se la passiva ha annullato completamente la penalità
     */
    boolean consumaAccumulo(Giocatore giocatore) {
        Accumulo accettato = Objects.requireNonNull(accumulo, "nessun accumulo attivo");
        accumulo = null;
        registro.registra(EventoPartita.penalitaAccettata(giocatore));
        return eseguiPenalitaSingola(giocatore, accettato.totale(), accettato.getOriginePenalita());
    }

    void rimettiInFondo(Carta carta) {
        mazzo.aggiungiInFondo(carta);
    }

    void reinserisciERimescola(Collection<Carta> carte) {
        mazzo.aggiungiCarteERimescola(carte);
    }

    private boolean eseguiPenalitaSingola(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
        ContestoPesca contesto = new ContestoPesca(bersaglio, numeroCarte, origine);
        boolean annullata = regole.isPenalitaAnnullata(contesto);
        applicaPescaForzataInterna(contesto, annullata);
        return annullata;
    }

    private List<Carta> applicaPescaForzataInterna(ContestoPesca contesto, boolean annullata) {
        Giocatore bersaglio = contesto.bersaglio();
        int numeroCarte = contesto.numeroCarte();
        OriginePesca origine = contesto.origine();
        int carteDaPescare = annullata ? 0 : regole.calcolaCartePescaForzata(contesto);
        if (carteDaPescare < numeroCarte) {
            registro.registra(EventoPartita.pescaRidotta(bersaglio, numeroCarte - carteDaPescare));
        }
        List<Carta> cartePescate = pescaCarte(bersaglio, carteDaPescare);
        registro.registra(EventoPartita.pescaForzata(bersaglio, cartePescate.size(), origine));
        return cartePescate;
    }
}
