package unolegends.model;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import unolegends.model.effetti.EffettoSceltaCartaPescata;
import unolegends.model.effetti.IEffetto;
import unolegends.model.legend.AbilitaAttiva;

public class Partita {
    private final List<Giocatore> giocatori;
    private final Mazzo mazzo;
    private final PilaDegliScarti pilaDegliScarti;
    private final RegoleDiGioco regole;
    private final RegistroEventi registro = new RegistroEventi();
    private final OrdineDiGioco ordine;
    private final Classifica classifica = new Classifica();
    private FaseTurno fase = FaseTurno.NORMALE;
    private AzioneInAttesa azioneInAttesa;
    private Carta cartaAppenaPescata;
    private boolean giocoIniziato;
    /**
     * Accumulo dello stacking in corso, oppure null. Se c'è, il turno nuovo è in
     * RISPOSTA_STACKING.
     */
    private Accumulo accumulo;
    private Colore coloreAttuale;

    /**
     * Prepara lo stato iniziale; l'effetto della carta iniziale lo applica
     * {@link #iniziaGioco()}. La lista dei giocatori è immutabile e condivisa con
     * {@link OrdineDiGioco}: chi esce resta nella lista e cambia solo il suo stato.
     */
    public Partita(List<Giocatore> giocatori, Mazzo mazzo, PilaDegliScarti pilaDegliScarti, RegoleDiGioco regole) {
        this.giocatori = List.copyOf(giocatori);
        this.mazzo = mazzo;
        this.pilaDegliScarti = pilaDegliScarti;
        this.regole = regole;
        this.ordine = new OrdineDiGioco(this.giocatori, registro);
        this.coloreAttuale = pilaDegliScarti.getCartaInCima().getColore();
    }

    /**
     * Applica l'effetto della carta iniziale (una volta sola). Se chiede un input
     * risponde il primo giocatore, con lo stesso meccanismo delle carte giocate.
     * Poi il
     * turno si chiude con {@link #chiudiTurno()} come dopo qualunque carta: così
     * una
     * carta iniziale di pesca con lo stacking apre un accumulo senza casi speciali.
     */
    public void iniziaGioco() {
        if (giocoIniziato) {
            return;
        }
        this.giocoIniziato = true;
        Carta cartaInCima = pilaDegliScarti.getCartaInCima();
        IEffetto effetto = cartaInCima.getEffetto();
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

    public Giocatore getGiocatoreAttivo() {
        return ordine.getAttivo();
    }

    public String getNomeGiocatoreAttivo() {
        return getGiocatoreAttivo().getNome();
    }

    public List<Carta> getManoGiocatoreAttivo() {
        return getGiocatoreAttivo().getMano();
    }

    public int getNumeroCarteNelMazzo() {
        return mazzo.getNumeroCarte();
    }

    public Accumulo getAccumulo() {
        return accumulo;
    }

    public FaseTurno getFase() {
        return fase;
    }

    public Carta getCartaAppenaPescata() {
        return fase == FaseTurno.POST_PESCA ? cartaAppenaPescata : null;
    }

    public RichiestaInput getRichiestaInputInAttesa() {
        return fase == FaseTurno.ATTESA_INPUT ? azioneInAttesa.effetto().getRichiestaInput(this) : null;
    }

    public String getNomeVincitore() {
        Giocatore vincitore = classifica.getVincitore();
        return vincitore == null ? null : vincitore.getNome();
    }

    public List<Giocatore> getGiocatori() {
        return giocatori;
    }

    public List<Giocatore> getBersagliSelezionabili() {
        Giocatore attivo = getGiocatoreAttivo();
        return giocatori.stream().filter(g -> g != attivo && g.isInGioco() && g.isBersagliabile()).toList();
    }

    public int getNumeroGiocatoriInGioco() {
        return (int) giocatori.stream().filter(Giocatore::isInGioco).count();
    }

    public int getNumeroGiocatoriTerminati() {
        return classifica.getNumeroTerminati();
    }

    public List<Giocatore> getGiocatoriTerminati() {
        return classifica.getTerminati();
    }

    public List<Giocatore> getClassifica() {
        return classifica.getFinale();
    }

    public boolean isSensoOrario() {
        return ordine.isSensoOrario();
    }

    public PilaDegliScarti getPilaDegliScarti() {
        return pilaDegliScarti;
    }

    public Colore getColoreAttuale() {
        return coloreAttuale;
    }

    public Giocatore getProssimoGiocatore() {
        return ordine.getProssimo();
    }

    /**
     * Partecipanti ai turni a partire da quello di turno, nel senso di gioco (carta
     * 0).
     */
    public List<Giocatore> getGiocatoriPartecipantiNelSensoDiGioco() {
        return ordine.getPartecipantiNelSenso();
    }

    /**
     * true se il giocatore può giocare la carta adesso; serve anche alla pesca No
     * Mercy.
     */
    public boolean isCartaGiocabile(Giocatore giocatore, Carta carta) {
        return regole.isGiocabile(giocatore, carta, pilaDegliScarti.getCartaInCima(), this);
    }

    public boolean isDaEliminare(Giocatore giocatore) {
        return regole.isEliminato(giocatore, this);
    }

    /** Eventi registrati dall'ultima lettura (il registro si svuota). */
    public List<EventoPartita> prelevaEventi() {
        return registro.preleva();
    }

    public void registraEvento(EventoPartita evento) {
        registro.registra(evento);
    }

    // ------------------------------------------------------------------
    // Comandi del turno
    // ------------------------------------------------------------------

    public boolean giocaCarta(int indiceCarta) {
        if (!fase.consenteGiocata()) {
            return false;
        }
        Giocatore giocatoreAttivo = getGiocatoreAttivo();
        Carta cartaSelezionata = giocatoreAttivo.getCartaInPosizione(indiceCarta);
        if (cartaSelezionata == null) {
            return false;
        }
        if (!isCartaGiocabile(giocatoreAttivo, cartaSelezionata)) {
            return false;
        }

        IEffetto effetto = cartaSelezionata.getEffetto();
        if (effetto.richiedeInput(this)) {
            mettiInAttesa(effetto, risposta -> completaGiocata(cartaSelezionata, risposta));
            return true;
        }
        completaGiocata(cartaSelezionata, null);
        return true;
    }

    public boolean rispondiInput(String risposta) {
        if (fase != FaseTurno.ATTESA_INPUT) {
            return false;
        }
        AzioneInAttesa azione = azioneInAttesa;
        if (!azione.effetto().validaRispostaInput(risposta, this)) {
            return false;
        }
        azioneInAttesa = null;
        fase = FaseTurno.NORMALE;
        azione.completamento().accept(risposta);
        return true;
    }

    // logica di pesca volontaria, da qui parte proprio il flusso
    public boolean pescaCarta() {
        if (fase != FaseTurno.NORMALE) {
            return false;
        }
        Giocatore giocatore = getGiocatoreAttivo();
        int carteTraCuiScegliere = regole.getCarteTraCuiScegliereInPesca(giocatore);
        if (carteTraCuiScegliere > 1) {
            pescaConScelta(giocatore, carteTraCuiScegliere);
            return true;
        }
        List<Carta> cartePescate = regole.pescaVolontaria(giocatore, this);
        registraEvento(EventoPartita.pescaVolontaria(giocatore, cartePescate.size()));
        Carta ultimaPescata = cartePescate.isEmpty() ? null : cartePescate.get(cartePescate.size() - 1);
        concludiPescaVolontaria(giocatore, ultimaPescata);
        return true;
    }

    /** Passare è permesso solo dopo una pesca volontaria. */
    public boolean passaTurno() {
        if (fase != FaseTurno.POST_PESCA) {
            return false;
        }
        chiudiTurno();
        return true;
    }

    public boolean completaDichiarazioneUno(boolean unoDichiarato) {
        if (fase != FaseTurno.ATTESA_UNO) {
            return false;
        }
        Giocatore giocatore = getGiocatoreAttivo();
        if (unoDichiarato) {
            registraEvento(EventoPartita.unoDichiarato(giocatore));
        }
        regole.mancatoUno(giocatore, unoDichiarato, this);
        verificaEliminazioni();
        chiudiTurno();
        return true;
    }

    public boolean accettaPenalita() {
        if (fase != FaseTurno.RISPOSTA_STACKING) {
            return false;
        }
        Giocatore giocatore = getGiocatoreAttivo();
        Accumulo accettato = accumulo;
        accumulo = null;
        registraEvento(EventoPartita.penalitaAccettata(giocatore, accettato.totale()));
        boolean annullata = eseguiPenalitaSingola(giocatore, accettato.totale(), accettato.getOriginePenalita());
        verificaEliminazioni();
        if (annullata && fase != FaseTurno.TERMINATA && giocatore.isInGioco()) {
            fase = FaseTurno.NORMALE;
            return true;
        }
        chiudiTurno();
        return true;
    }

    public void applicaPenalitaPesca(int numeroCarte, OriginePesca origine) {
        if (!regole.isAccumuloAttivo()) {
            Giocatore vittima = getProssimoGiocatore();
            boolean annullata = eseguiPenalitaSingola(vittima, numeroCarte, origine);
            if (!annullata) {
                segnalaSaltoTurno();
            }
            return;
        }
        accumulo = accumulo == null ? Accumulo.apri(numeroCarte, origine) : accumulo.aggiungi(numeroCarte);
        registraEvento(EventoPartita.accumuloAumentato(accumulo.totale()));
    }

    private boolean eseguiPenalitaSingola(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
        ContestoPesca contesto = new ContestoPesca(bersaglio, numeroCarte, origine);
        boolean annullata = regole.isPenalitaAnnullata(contesto);
        applicaPescaForzataInterna(contesto, annullata);
        return annullata;
    }

    public boolean isAbilitaUsabile() {
        if (fase != FaseTurno.NORMALE) {
            return false;
        }
        AbilitaAttiva abilita = getGiocatoreAttivo().getAbilitaAttiva();
        return abilita != null && abilita.isPronta() && abilita.getEffetto().isAttivabile(this);
    }

    public boolean usaAbilita() {
        if (!isAbilitaUsabile()) {
            return false;
        }
        Giocatore giocatore = getGiocatoreAttivo();
        AbilitaAttiva abilita = giocatore.getAbilitaAttiva();
        IEffetto effetto = abilita.getEffetto();
        if (effetto.richiedeInput(this)) {
            mettiInAttesa(effetto, risposta -> completaAbilita(giocatore, abilita, risposta));
            return true;
        }
        completaAbilita(giocatore, abilita, null);
        return true;
    }

    /**
     * Applica l'abilità e avvia la ricarica, poi controlla la Mercy rule (il
     * bersaglio
     * del Castigatore o chi riceve una mano grande può superare il limite). Se chi
     * l'ha
     * usata è ancora in gioco torna in NORMALE e continua il suo turno.
     */
    private void completaAbilita(Giocatore giocatore, AbilitaAttiva abilita, String risposta) {
        abilita.avviaRicarica();
        registraEvento(EventoPartita.abilitaUsata(giocatore));
        abilita.getEffetto().attivaEffetto(this, risposta);
        verificaEliminazioni();
        if (fase == FaseTurno.TERMINATA) {
            return;
        }
        if (!giocatore.isInGioco()) {
            chiudiTurno();
            return;
        }
        fase = FaseTurno.NORMALE;
    }

    // ------------------------------------------------------------------
    // Pesca
    // ------------------------------------------------------------------

    private void pescaConScelta(Giocatore giocatore, int numero) {
        List<Carta> cartePescate = new ArrayList<>();
        for (int i = 0; i < numero; i++) {
            Carta carta = pescaSingola(giocatore);
            if (carta == null) {
                break;
            }
            cartePescate.add(carta);
        }
        registraEvento(EventoPartita.pescaVolontaria(giocatore, cartePescate.size()));
        if (cartePescate.size() < 2) {
            concludiPescaVolontaria(giocatore, cartePescate.isEmpty() ? null : cartePescate.get(0));
            return;
        }
        EffettoSceltaCartaPescata scelta = new EffettoSceltaCartaPescata(cartePescate);
        mettiInAttesa(scelta, risposta -> {
            scelta.attivaEffetto(this, risposta);
            concludiPescaVolontaria(giocatore, scelta.getCartaTenuta());
        });
    }

    private void concludiPescaVolontaria(Giocatore giocatore, Carta ultimaPescata) {
        verificaEliminazioni();
        if (fase == FaseTurno.TERMINATA) {
            return;
        }
        if (!giocatore.isInGioco()) {
            chiudiTurno();
            return;
        }
        cartaAppenaPescata = ultimaPescata;
        fase = FaseTurno.POST_PESCA;
    }

    public Carta pescaSingola(Giocatore giocatore) {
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

    public List<Carta> applicaPescaForzata(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
        ContestoPesca contesto = new ContestoPesca(bersaglio, numeroCarte, origine);
        return applicaPescaForzataInterna(contesto, regole.isPenalitaAnnullata(contesto));
    }

    private List<Carta> applicaPescaForzataInterna(ContestoPesca contesto, boolean annullata) {
        Giocatore bersaglio = contesto.bersaglio();
        int numeroCarte = contesto.numeroCarte();
        OriginePesca origine = contesto.origine();
        int carteDaPescare = annullata ? 0 : regole.calcolaCartePescaForzata(contesto);
        if (carteDaPescare < numeroCarte) {
            registraEvento(EventoPartita.pescaRidotta(bersaglio, numeroCarte - carteDaPescare));
        }
        List<Carta> cartePescate = new ArrayList<>();
        for (int i = 0; i < carteDaPescare; i++) {
            Carta carta = pescaSingola(bersaglio);
            if (carta == null) {
                break;
            }
            cartePescate.add(carta);
        }
        registraEvento(EventoPartita.pescaForzata(bersaglio, cartePescate.size(), origine));
        return cartePescate;
    }

    /**
     * Pesca carte una alla volta finché la condizione di arresto diventa vera,
     * il giocatore raggiunge la soglia di eliminazione o le carte finiscono.
     * Non registra eventi: il chiamante registra l'evento appropriato (volontaria o forzata).
     */
    public List<Carta> pescaFinoA(Giocatore giocatore, Predicate<Carta> condizioneDiArresto) {
        List<Carta> cartePescate = new ArrayList<>();
        while (true) {
            Carta carta = pescaSingola(giocatore);
            if (carta == null) {
                break;
            }
            cartePescate.add(carta);
            if (condizioneDiArresto.test(carta) || isDaEliminare(giocatore)) {
                break;
            }
        }
        return cartePescate;
    }

    public List<Carta> applicaPescaFinoA(Giocatore bersaglio, Predicate<Carta> condizioneDiArresto,
            OriginePesca origine) {
        List<Carta> cartePescate = pescaFinoA(bersaglio, condizioneDiArresto);
        registraEvento(EventoPartita.pescaForzata(bersaglio, cartePescate.size(), origine));
        return cartePescate;
    }

    public void rimettiInFondoAlMazzo(Carta carta) {
        mazzo.aggiungiInFondo(carta);
    }

    // ------------------------------------------------------------------
    // Operazioni usate dagli effetti
    // ------------------------------------------------------------------

    public void applicaColoreScelto(Colore coloreScelto) {
        coloreAttuale = coloreScelto;
        registraEvento(EventoPartita.coloreScelto(getGiocatoreAttivo(), coloreScelto));
    }

    public void segnalaSaltoTurno() {
        ordine.segnalaSalto();
    }

    public void bloccaProssimo() {
        Giocatore bersaglio = getProssimoGiocatore();
        if (bersaglio.isImmuneAlBlocca()) {
            registraEvento(EventoPartita.bloccoEvitato(bersaglio));
            return;
        }
        segnalaSaltoTurno();
    }

    public void cambioGiro() {
        ordine.invertiSenso();
    }

    public void concediTurnoExtra() {
        ordine.concediTurnoExtra();
    }

    /**
     * Mette delle carte negli scarti sotto la cima, senza attivarne gli effetti
     * (Scarta tutto).
     */
    public void scartaSottoLaCima(List<Carta> carte) {
        pilaDegliScarti.inserisciSottoLaCima(carte);
    }

    // ------------------------------------------------------------------
    // Svolgimento del turno
    // ------------------------------------------------------------------

    /**
     * Sospende un'azione in attesa di risposta: unico modo in cui si apre
     * ATTESA_INPUT.
     */
    private void mettiInAttesa(IEffetto effetto, Consumer<String> completamento) {
        azioneInAttesa = new AzioneInAttesa(effetto, completamento);
        fase = FaseTurno.ATTESA_INPUT;
    }

    /**
     * Parte finale di una giocata: sposta la carta negli scarti, applica l'effetto
     * e
     * decide come prosegue. L'ordine dei controlli conta: prima la Mercy rule
     * (l'effetto
     * può aver eliminato qualcuno, anche chi ha giocato), poi la vittoria, poi la
     * finestra UNO, altrimenti il turno passa.
     */
    private void completaGiocata(Carta carta, String risposta) {
        Giocatore giocatoreAttivo = getGiocatoreAttivo();
        List<Carta> manoPrima = new ArrayList<>(giocatoreAttivo.getMano());
        giocatoreAttivo.rimuoviCarta(carta);
        pilaDegliScarti.aggiungiCarta(carta);

        // Una carta nera non cambia il colore da sola: lo imposta l'effetto con il
        // colore scelto.
        if (carta.getColore() != Colore.NERO) {
            coloreAttuale = carta.getColore();
        }
        cartaAppenaPescata = null;
        carta.getEffetto().attivaEffetto(this, risposta);

        verificaEliminazioni();
        if (fase == FaseTurno.TERMINATA) {
            return;
        }
        if (!giocatoreAttivo.isInGioco()) {
            chiudiTurno();
            return;
        }
        if (regole.isVincitore(giocatoreAttivo, this)) {
            registraTerminato(giocatoreAttivo);
            // In Endless la partita può continuare: il turno passa al prossimo in gioco.
            if (fase != FaseTurno.TERMINATA) {
                chiudiTurno();
            }
            return;
        }
        if (deveDichiarareUno(giocatoreAttivo, manoPrima)) {
            fase = FaseTurno.ATTESA_UNO;
            return;
        }
        chiudiTurno();
    }

    private static boolean deveDichiarareUno(Giocatore giocatore, List<Carta> manoPrima) {
        List<Carta> mano = giocatore.getMano();
        if (mano.size() != 1 || manoPrima.size() < 2) {
            return false;
        }
        Carta rimasta = mano.get(0);
        return manoPrima.stream().anyMatch(carta -> carta == rimasta);
    }

    private void verificaEliminazioni() {
        Giocatore prossimo = getProssimoGiocatore();
        for (Giocatore giocatore : giocatori) {
            if (fase == FaseTurno.TERMINATA) {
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

    /**
     * Le carte dell'eliminato tornano subito nel mazzo, che viene rimescolato
     * (decisione del progetto).
     */
    private void eliminaGiocatore(Giocatore giocatore) {
        mazzo.aggiungiCarteERimescola(giocatore.svuotaMano());
        classifica.registraEliminato(giocatore);
        registraEvento(EventoPartita.giocatoreEliminato(giocatore));
        verificaFinePartita();
    }

    private void registraTerminato(Giocatore giocatore) {
        int posizione = classifica.registraTerminato(giocatore);
        registraEvento(EventoPartita.giocatoreTerminato(giocatore, posizione));
        verificaFinePartita();
    }

    /** Quando finisce la partita lo decidono le regole (Standard o Endless). */
    private void verificaFinePartita() {
        if (regole.isPartitaTerminata(this)) {
            classifica.stila(giocatori);
            azioneInAttesa = null;
            accumulo = null;
            cartaAppenaPescata = null;
            fase = FaseTurno.TERMINATA;
        }
    }

    /**
     * Chiude il turno del giocatore di turno e passa al successivo. È l'unico punto
     * che
     * decide la fase del turno nuovo: RISPOSTA_STACKING se c'è un accumulo,
     * altrimenti
     * NORMALE. Così l'accumulo "passa al successivo" qualunque sia il motivo per
     * cui il
     * turno si chiude. Qui finiscono anche le passive temporanee (Arcobaleno) di
     * chi
     * chiude e scende la ricarica dell'abilità di chi comincia.
     */
    private void chiudiTurno() {
        if (fase == FaseTurno.TERMINATA) {
            return;
        }
        getGiocatoreAttivo().terminaTurno();
        cartaAppenaPescata = null;
        fase = accumulo != null ? FaseTurno.RISPOSTA_STACKING : FaseTurno.NORMALE;
        ordine.avanza();
        getGiocatoreAttivo().iniziaTurno();
    }
}
