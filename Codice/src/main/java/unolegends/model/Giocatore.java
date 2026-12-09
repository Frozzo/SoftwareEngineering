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
    /**
     * Passiva che vale adesso: quella del Legend, {@link IPassiva#NESSUNA} senza Legend,
     * oppure quella che la sostituisce fino a fine turno (Arcobaleno).
     */
    private IPassiva passiva;
    /** Abilità attiva del Legend con la sua ricarica, oppure {@code null} senza Legend. */
    private final AbilitaAttiva abilitaAttiva;
    private int turniCongelati;

    /** Giocatore senza Legend: nessuna passiva e nessuna abilità attiva. */
    public Giocatore(String nome, List<Carta> manoIniziale) {
        this.nome = nome;
        this.mano = new ArrayList<>(manoIniziale);
        this.legend = null;
        this.passiva = IPassiva.NESSUNA;
        this.abilitaAttiva = null;
    }

    /** Giocatore con il Legend scelto: ne riceve la passiva e una propria abilità attiva. */
    public Giocatore(String nome, List<Carta> manoIniziale, Legend legend) {
        this.nome = nome;
        this.mano = new ArrayList<>(manoIniziale);
        this.legend = legend;
        this.passiva = legend.getPassiva();
        this.abilitaAttiva = legend.creaAbilitaAttiva();
    }

    public Legend getLegend() {
        return legend;
    }

    public AbilitaAttiva getAbilitaAttiva() {
        return abilitaAttiva;
    }

    IPassiva getPassiva() {
        return passiva;
    }

    /**
     * Sostituisce la passiva del Legend fino a fine turno (Arcobaleno). La passiva del
     * Legend per quel turno non vale: va usata solo con una passiva che la comprende
     * (Colore libero comprende Daltonismo, perché permette qualsiasi carta).
     */
    public void sostituisciPassivaPerIlTurno(IPassiva passivaDelTurno) {
        passiva = passivaDelTurno;
    }

    /**
     * Si può scegliere come bersaglio degli effetti con scelta del giocatore? No se è
     * congelato (è "come se non ci fosse") o se una passiva lo protegge (Ghost).
     * Che sia in gioco e che non sia chi sceglie lo controlla Partita.
     */
    public boolean isBersagliabile() {
        return !isCongelato() && passiva.isBersagliabile();
    }

    /** true se la carta Blocca giocata contro di lui non ha effetto (Pelle di ghiaccio). */
    boolean isImmuneAlBlocca() {
        return passiva.isImmuneAlBlocca();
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

    /** Fine del turno: torna la passiva del Legend, se Arcobaleno l'aveva sostituita. */
    void terminaTurno() {
        passiva = legend == null ? IPassiva.NESSUNA : legend.getPassiva();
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
