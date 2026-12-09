package unolegends.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import unolegends.model.legend.AbilitaAttiva;
import unolegends.model.legend.IPassiva;
import unolegends.model.legend.Legend;


public class Giocatore {
    private final String nome;
    private final List<Carta> mano;
    private StatoGiocatore stato = StatoGiocatore.IN_GIOCO;
    /** Legend scelto nel menu, oppure {@code null} se la partita è senza Legend. */
    private final Legend legend;
    /** Passiva del Legend (vuota senza Legend): non cambia per tutta la partita. */
    private final List<IPassiva> passive;
    /** Passive che valgono fino alla fine del turno (Arcobaleno). */
    private final List<IPassiva> passiveTemporanee = new ArrayList<>();
    /** Abilità attiva del Legend con la sua ricarica, oppure {@code null} senza Legend. */
    private final AbilitaAttiva abilitaAttiva;
    private int turniCongelati;

    /** Giocatore senza Legend: nessuna passiva e nessuna abilità attiva. */
    public Giocatore(String nome, List<Carta> manoIniziale) {
        this.nome = nome;
        this.mano = new ArrayList<>(manoIniziale);
        this.legend = null;
        this.passive = List.of();
        this.abilitaAttiva = null;
    }

    /** Giocatore con il Legend scelto: ne riceve la passiva e una propria abilità attiva. */
    public Giocatore(String nome, List<Carta> manoIniziale, Legend legend) {
        this.nome = nome;
        this.mano = new ArrayList<>(manoIniziale);
        this.legend = legend;
        this.passive = List.of(legend.getPassiva());
        this.abilitaAttiva = legend.creaAbilitaAttiva();
    }

    public Legend getLegend() {
        return legend;
    }

    public AbilitaAttiva getAbilitaAttiva() {
        return abilitaAttiva;
    }

    List<IPassiva> getPassive() {
        if (passiveTemporanee.isEmpty()) {
            return passive;
        }
        List<IPassiva> tutte = new ArrayList<>(passive);
        tutte.addAll(passiveTemporanee);
        return tutte;
    }

    /** Aggiunge una passiva che vale fino alla fine del turno (Arcobaleno). */
    public void aggiungiPassivaTemporanea(IPassiva passiva) {
        passiveTemporanee.add(Objects.requireNonNull(passiva, "passiva non puo essere null"));
    }

    /**
     * Si può scegliere come bersaglio degli effetti con scelta del giocatore? No se è
     * congelato (è "come se non ci fosse") o se una passiva lo protegge (Ghost).
     * Che sia in gioco e che non sia chi sceglie lo controlla Partita.
     */
    public boolean isBersagliabile() {
        return !isCongelato() && getPassive().stream().allMatch(IPassiva::isBersagliabile);
    }

    /** true se la carta Blocca giocata contro di lui non ha effetto (Pelle di ghiaccio). */
    boolean isImmuneAlBlocca() {
        return getPassive().stream().anyMatch(IPassiva::isImmuneAlBlocca);
    }

    /** true se deve ancora saltare almeno un turno per il congelamento. */
    public boolean isCongelato() {
        return turniCongelati > 0;
    }

    /** Partecipa ai turni: è in gioco e non è congelato. */
    boolean partecipaAiTurni() {
        return isInGioco() && !isCongelato();
    }

    /** Il giocatore salterà i suoi prossimi {@code turni} turni (Congela). */
    public void congela(int turni) {
        turniCongelati += turni;
    }

    /** Il turno del congelato è passato: un turno di congelamento in meno. */
    void consumaTurnoCongelato() {
        if (turniCongelati > 0) {
            turniCongelati--;
        }
    }

    /** Inizio di un turno giocato davvero: la ricarica dell'abilità scende di 1. */
    void iniziaTurno() {
        if (abilitaAttiva != null) {
            abilitaAttiva.scalaRicarica();
        }
    }

    /** Fine del turno: le passive temporanee (Arcobaleno) smettono di valere. */
    void terminaTurno() {
        passiveTemporanee.clear();
    }

    public String getNome() {
        return nome;
    }

    public StatoGiocatore getStato() {
        return stato;
    }

    /** true se il giocatore partecipa ancora ai turni. */
    public boolean isInGioco() {
        return stato == StatoGiocatore.IN_GIOCO;
    }

    void segnaComeTerminato() {
        stato = StatoGiocatore.TERMINATO;
    }

    void segnaComeEliminato() {
        stato = StatoGiocatore.ELIMINATO;
    }

    /**
     * Toglie tutte le carte dalla mano e le restituisce. Serve all'eliminazione
     * (le carte dell'eliminato tornano subito nel mazzo) e alla rotazione delle mani
     * della carta 0.
     */
    public List<Carta> svuotaMano() {
        List<Carta> carte = new ArrayList<>(mano);
        mano.clear();
        return carte;
    }

    /**
     * Aggiunge alla mano un gruppo di carte: le mani ruotate dalla carta 0 e le
     * carte regalate con Gifted card.
     */
    public void riceviCarte(List<Carta> carte) {
        mano.addAll(carte);
    }

    /**
     * Scambia l'intera mano con quella di {@code altro} (carta 7 e Scambia mazzo).
     * Sta qui e non in Partita perché riguarda solo le mani dei due giocatori
     * (Information Expert, decisione 4.B).
     */
    public void scambiaManoCon(Giocatore altro) {
        List<Carta> manoAltro = altro.svuotaMano();
        altro.riceviCarte(svuotaMano());
        riceviCarte(manoAltro);
    }

    public List<Carta> getMano() {
        return Collections.unmodifiableList(mano);
    }

    public Carta getCartaInPosizione(int indiceCarta) {
        if (indiceCarta < 0 || indiceCarta >= mano.size()) {
            return null;
        }
        return mano.get(indiceCarta);
    }

    /**
     * Toglie dalla mano proprio la carta indicata (confronto per identità, non per
     * valore: due "5 Rosso" sono carte diverse). Serve quando una giocata viene
     * completata in un secondo momento, dopo una risposta del giocatore: si
     * conserva il riferimento alla carta invece dell'indice.
     *
     * @return true se la carta era nella mano ed è stata tolta
     */
    public boolean rimuoviCarta(Carta carta) {
        for (int i = 0; i < mano.size(); i++) {
            if (mano.get(i) == carta) {
                mano.remove(i);
                return true;
            }
        }
        return false;
    }

    public void aggiungiCarta(Carta carta) {
        mano.add(Objects.requireNonNull(carta, "carta non puo essere null"));
    }
}
