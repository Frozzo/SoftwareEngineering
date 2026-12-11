package unolegends.model;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import unolegends.model.effetti.IEffetto;
import unolegends.model.stati.StatoAttesaInput;
import unolegends.model.stati.StatoRispostaStacking;
import unolegends.model.stati.StatoInizioTurno;
import unolegends.model.stati.StatoTerminata;
import unolegends.model.stati.StatoPartita;

/**
 * Coordinatore di dominio della partita e {@code Context} del pattern GoF <b>State</b>
 * ({@link StatoPartita}).
 *
 * <p>Delega le aree specialistiche a collaboratori altamente coesi:
 * {@link StatoPartita} (comportamento e transizioni delle fasi della partita),
 * {@link GestorePesca} (mazzo, rimescolamento, penalità e {@link Accumulo}),
 * {@link OrdineDiGioco}, {@link Classifica}, {@link RegistroEventi} e
 * {@link RegoleDiGioco}.</p>
 */
public class Partita {
    private final List<Giocatore> giocatori;
    private final PilaDegliScarti pilaDegliScarti;
    private final RegoleDiGioco regole;
    private final RegistroEventi registro = new RegistroEventi();
    private final OrdineDiGioco ordine;
    private final Classifica classifica = new Classifica();
    private final GestorePesca gestorePesca;
    private StatoPartita stato = StatoInizioTurno.INSTANCE;
    private boolean giocoIniziato;
    private Colore coloreAttuale;

    public Partita(List<Giocatore> giocatori, Mazzo mazzo, PilaDegliScarti pilaDegliScarti, RegoleDiGioco regole) {
        this.giocatori = List.copyOf(giocatori);
        this.pilaDegliScarti = pilaDegliScarti;
        this.regole = regole;
        this.ordine = new OrdineDiGioco(this.giocatori, registro);
        this.gestorePesca = new GestorePesca(mazzo, pilaDegliScarti, regole, registro);
        this.coloreAttuale = pilaDegliScarti.getCartaInCima().getColore();
    }

    /**
     * Applica l'effetto della carta iniziale (una volta sola). Se richiede input,
     * risponde il primo giocatore; poi il turno si chiude con {@link #chiudiTurno()}.
     */
    public void iniziaGioco() {
        if (giocoIniziato) {
            return;
        }
        this.giocoIniziato = true;
        IEffetto effetto = pilaDegliScarti.getCartaInCima().getEffetto();
        if (effetto.richiedeInput(this)) {
            ordine.iniziaDalPrimo();
            mettiInAttesa(effetto, risposta -> {
                effetto.attivaEffetto(this, risposta);
                verificaEliminazioni();
                chiudiTurno();
            });
            return;
        }
        effetto.attivaEffetto(this);
        verificaEliminazioni();
        chiudiTurno();
    }

    // ------------------------------------------------------------------
    // Query sullo stato della partita
    // ------------------------------------------------------------------

    public Giocatore getGiocatoreAttivo() { return ordine.getAttivo(); }
    public String getNomeGiocatoreAttivo() { return getGiocatoreAttivo().getNome(); }
    public List<Carta> getManoGiocatoreAttivo() { return getGiocatoreAttivo().getMano(); }
    public int getNumeroCarteNelMazzo() { return gestorePesca.getNumeroCarteNelMazzo(); }
    public Accumulo getAccumulo() { return gestorePesca.getAccumulo(); }
    public FasePartita getFase() { return stato.getFase(); }
    public Carta getCartaAppenaPescata() { return stato.getCartaAppenaPescata(); }
    public RichiestaInput getRichiestaInputInAttesa() { return stato.getRichiestaInput(this); }
    public List<Giocatore> getGiocatori() { return giocatori; }
    public int getNumeroGiocatoriTerminati() { return classifica.getNumeroTerminati(); }
    public List<Giocatore> getGiocatoriTerminati() { return classifica.getTerminati(); }
    public List<Giocatore> getClassifica() { return classifica.getFinale(); }
    public boolean isSensoOrario() { return ordine.isSensoOrario(); }
    public PilaDegliScarti getPilaDegliScarti() { return pilaDegliScarti; }
    public Colore getColoreAttuale() { return coloreAttuale; }
    public Giocatore getProssimoGiocatore() { return ordine.getProssimo(); }
    public RegoleDiGioco getRegole() { return regole; }

    public String getNomeVincitore() {
        Giocatore vincitore = classifica.getVincitore();
        return vincitore == null ? null : vincitore.getNome();
    }

    public List<Giocatore> getBersagliSelezionabili() {
        Giocatore attivo = getGiocatoreAttivo();
        return giocatori.stream().filter(g -> g != attivo && g.isInGioco() && g.isBersagliabile()).toList();
    }

    public int getNumeroGiocatoriInGioco() {
        return (int) giocatori.stream().filter(Giocatore::isInGioco).count();
    }

    /** Partecipanti ai turni a partire da quello di turno, nel senso di gioco (carta 0). */
    public List<Giocatore> getGiocatoriPartecipantiNelSensoDiGioco() {
        return ordine.getPartecipantiNelSenso();
    }

    public boolean isCartaGiocabile(Giocatore giocatore, Carta carta) {
        return regole.isGiocabile(giocatore, carta, pilaDegliScarti.getCartaInCima(), this);
    }

    public boolean isDaEliminare(Giocatore giocatore) {
        return regole.isEliminato(giocatore, this);
    }

    public List<EventoPartita> prelevaEventi() { return registro.preleva(); }
    public void registraEvento(EventoPartita evento) { registro.registra(evento); }

    // ------------------------------------------------------------------
    // Comandi della partita (delegati allo StatoPartita corrente)
    // ------------------------------------------------------------------

    public boolean giocaCarta(int indiceCarta) { return stato.giocaCarta(this, indiceCarta); }
    public boolean rispondiInput(String risposta) { return stato.rispondiInput(this, risposta); }
    public boolean pescaCarta() { return stato.pescaCarta(this); }
    public boolean passaTurno() { return stato.passaTurno(this); }
    public boolean completaDichiarazioneUno(boolean unoDichiarato) { return stato.completaDichiarazioneUno(this, unoDichiarato); }
    public boolean accettaPenalita() { return stato.accettaPenalita(this); }
    public boolean isAbilitaUsabile() { return stato.isAbilitaUsabile(this); }
    public boolean usaAbilita() { return stato.usaAbilita(this); }

    // ------------------------------------------------------------------
    // Operazioni di dominio (usate da model.stati, model.effetti e model.rules)
    // ------------------------------------------------------------------

    public void applicaPenalitaPesca(int numeroCarte, OriginePesca origine) {
        if (gestorePesca.applicaPenalita(numeroCarte, origine, getProssimoGiocatore())) {
            segnalaSaltoTurno();
        }
    }

    public boolean consumaAccumulo(Giocatore giocatore) { return gestorePesca.consumaAccumulo(giocatore); }
    public Carta pescaSingola(Giocatore giocatore) { return gestorePesca.pescaSingola(giocatore); }
    public List<Carta> pescaCarte(Giocatore giocatore, int numero) { return gestorePesca.pescaCarte(giocatore, numero); }

    public List<Carta> applicaPescaForzata(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
        return gestorePesca.applicaPescaForzata(bersaglio, numeroCarte, origine);
    }

    public List<Carta> pescaFinoA(Giocatore giocatore, Predicate<Carta> condizioneDiArresto) {
        return gestorePesca.pescaFinoA(giocatore, condizioneDiArresto, this);
    }

    public List<Carta> applicaPescaFinoA(Giocatore bersaglio, Predicate<Carta> condizioneDiArresto,
            OriginePesca origine) {
        return gestorePesca.applicaPescaFinoA(bersaglio, condizioneDiArresto, origine, this);
    }

    public void rimettiInFondoAlMazzo(Carta carta) { gestorePesca.rimettiInFondo(carta); }
    public void scartaSottoLaCima(List<Carta> carte) { pilaDegliScarti.inserisciSottoLaCima(carte); }
    public void segnalaSaltoTurno() { ordine.segnalaSalto(); }
    public void cambioGiro() { ordine.invertiSenso(); }
    public void concediTurnoExtra() { ordine.concediTurnoExtra(); }

    public void applicaColoreScelto(Colore coloreScelto) {
        coloreAttuale = coloreScelto;
        registraEvento(EventoPartita.coloreScelto(getGiocatoreAttivo(), coloreScelto));
    }

    /** Una carta nera non cambia il colore da sola: lo imposta il suo effetto. */
    public void impostaColoreDaCarta(Carta carta) {
        if (carta.getColore() != Colore.NERO) {
            coloreAttuale = carta.getColore();
        }
    }

    public void bloccaProssimo() {
        Giocatore bersaglio = getProssimoGiocatore();
        if (bersaglio.isImmuneAlBlocca()) {
            registraEvento(EventoPartita.bloccoEvitato(bersaglio));
            return;
        }
        segnalaSaltoTurno();
    }

    // ------------------------------------------------------------------
    // Transizioni di stato, eliminazioni e chiusura turno
    // ------------------------------------------------------------------

    public void cambiaStato(StatoPartita nuovoStato) {
        this.stato = nuovoStato;
    }

    /** Sospende un'azione in attesa di risposta: unico punto che apre ATTESA_INPUT. */
    public void mettiInAttesa(IEffetto effetto, Consumer<String> completamento) {
        cambiaStato(new StatoAttesaInput(effetto, completamento));
    }

    public void verificaEliminazioni() {
        Giocatore prossimo = getProssimoGiocatore();
        for (Giocatore giocatore : giocatori) {
            if (getFase() == FasePartita.TERMINATA) {
                return;
            }
            if (giocatore.isInGioco() && regole.isEliminato(giocatore, this)) {
                if (giocatore == prossimo) {
                    ordine.annullaSalto();
                }
                eliminaGiocatore(giocatore);
            }
        }
    }

    public void registraTerminato(Giocatore giocatore) {
        int posizione = classifica.registraTerminato(giocatore);
        registraEvento(EventoPartita.giocatoreTerminato(giocatore, posizione));
        verificaFinePartita();
    }

    /**
     * Chiude il turno del giocatore attivo e passa al successivo, scegliendo lo stato
     * iniziale del turno nuovo ({@link StatoRispostaStacking} o {@link StatoInizioTurno}).
     */
    public void chiudiTurno() {
        if (getFase() == FasePartita.TERMINATA) {
            return;
        }
        getGiocatoreAttivo().terminaTurno();
        cambiaStato(gestorePesca.haAccumulo() ? StatoRispostaStacking.INSTANCE : StatoInizioTurno.INSTANCE);
        ordine.avanza();
        getGiocatoreAttivo().iniziaTurno();
    }

    private void eliminaGiocatore(Giocatore giocatore) {
        gestorePesca.reinserisciERimescola(giocatore.svuotaMano());
        classifica.registraEliminato(giocatore);
        registraEvento(EventoPartita.giocatoreEliminato(giocatore));
        verificaFinePartita();
    }

    private void verificaFinePartita() {
        if (regole.isPartitaTerminata(this)) {
            classifica.stila(giocatori);
            gestorePesca.azzeraAccumulo();
            cambiaStato(StatoTerminata.INSTANCE);
        }
    }
}
