package unolegends.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * GRASP Coordinator e radice del dominio: riceve i comandi del turno, ne controlla la
 * {@link FaseTurno} e delega agli expert.
 *
 * <ul>
 *   <li>{@link OrdineDiGioco}: di chi è il turno e chi viene dopo (senso, salti, turni
 *       extra, congelati);</li>
 *   <li>{@link Classifica}: chi è uscito e in che ordine;</li>
 *   <li>{@link RegistroEventi}: cosa raccontare alla UI;</li>
 *   <li>{@link RegoleDiGioco}: tutte le domande "si può?" e "quante carte?", combinate con
 *       le passive dei Legend. Partita non sa in che modalità si gioca né quali Legend
 *       ci sono.</li>
 * </ul>
 *
 * <p>Ogni comando pubblico controlla per prima cosa la fase in cui è permesso. Le
 * richieste di input passano tutte da {@link #mettiInAttesa} e
 * {@link #rispondiInput(String)}; la fase del turno nuovo la decide solo
 * {@link #chiudiTurno()}.</p>
 */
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
    /** Accumulo dello stacking in corso, oppure null. Se c'è, il turno nuovo è in RISPOSTA_STACKING. */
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
        Carta cartaInCima = pilaDegliScarti.getCartaInCima();
        this.coloreAttuale = cartaInCima == null ? null : cartaInCima.getColore();
    }

    /**
     * Applica l'effetto della carta iniziale (una volta sola). Se chiede un input
     * risponde il primo giocatore, con lo stesso meccanismo delle carte giocate. Poi il
     * turno si chiude con {@link #chiudiTurno()} come dopo qualunque carta: così una
     * carta iniziale di pesca con lo stacking apre un accumulo senza casi speciali.
     */
    public void iniziaGioco() {
        if (giocoIniziato) {
            return;
        }
        this.giocoIniziato = true;
        Carta cartaInCima = pilaDegliScarti.getCartaInCima();
        if (cartaInCima == null) {
            return;
        }
        Ieffetto effetto = cartaInCima.getEffetto();
        if (effetto.getRichiestaInput(this) != null) {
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
    // Stato letto dal controller, dalle regole e dagli effetti
    // ------------------------------------------------------------------

    Giocatore getGiocatoreAttivo() {
        return ordine.getAttivo();
    }

    public String getNomeGiocatoreAttivo() {
        return getGiocatoreAttivo().getNome();
    }

    public List<Carta> getManoGiocatoreAttivo() {
        return getGiocatoreAttivo().getMano();
    }

    public int getIndiceGiocatoreAttivo() {
        return ordine.getIndiceAttivo();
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

    /** Carta ottenuta con l'ultima pesca volontaria; significativa solo in {@link FaseTurno#POST_PESCA}. */
    public Carta getCartaAppenaPescata() {
        return fase == FaseTurno.POST_PESCA ? cartaAppenaPescata : null;
    }

    /**
     * Richiesta dell'azione in attesa, oppure null. La calcola l'effetto al momento
     * (Information Expert), perché può dipendere dallo stato attuale (es. i bersagli).
     */
    public RichiestaInput getRichiestaInputInAttesa() {
        return fase == FaseTurno.ATTESA_INPUT ? azioneInAttesa.effetto().getRichiestaInput(this) : null;
    }

    public String getNomeVincitore() {
        Giocatore vincitore = classifica.getVincitore();
        return vincitore == null ? null : vincitore.getNome();
    }

    /** Tutti i giocatori, in ordine di turno, qualunque sia il loro stato. */
    public List<Giocatore> getGiocatori() {
        return giocatori;
    }

    /**
     * Avversari che il giocatore di turno può scegliere come bersaglio (carta 7, abilità
     * attive): in gioco, non congelati e non protetti da una passiva (Ghost). È l'unico
     * punto che lo decide; gli effetti automatici (carta 0, +2, roulette) non passano di
     * qui, quindi colpiscono anche Ghost.
     */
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

    /** Classifica finale, vuota finché la partita non è finita (ordine in {@link Classifica#stila}). */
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

    /** Il prossimo che giocherà davvero (salta i congelati), senza far avanzare il turno. */
    public Giocatore getProssimoGiocatore() {
        return ordine.getProssimo();
    }

    /** Partecipanti ai turni a partire da quello di turno, nel senso di gioco (carta 0). */
    List<Giocatore> getGiocatoriPartecipantiNelSensoDiGioco() {
        return ordine.getPartecipantiNelSenso();
    }

    /** true se il giocatore può giocare la carta adesso; serve anche alla pesca No Mercy. */
    public boolean isCartaGiocabile(Giocatore giocatore, Carta carta) {
        return regole.isGiocabile(giocatore, carta, pilaDegliScarti.getCartaInCima(), this);
    }

    /**
     * true se il giocatore ha raggiunto la soglia di eliminazione. Le pesche "a
     * ripetizione" lo usano per fermarsi; l'eliminazione vera avviene solo in
     * {@link #verificaEliminazioni()}.
     */
    public boolean isDaEliminare(Giocatore giocatore) {
        return regole.isEliminato(giocatore, this);
    }

    /** Eventi registrati dall'ultima lettura (il registro si svuota). */
    public List<EventoPartita> prelevaEventi() {
        return registro.preleva();
    }

    void registraEvento(EventoPartita evento) {
        registro.registra(evento);
    }

    // ------------------------------------------------------------------
    // Comandi del turno
    // ------------------------------------------------------------------

    /**
     * Gioca la carta in posizione {@code indiceCarta} del giocatore di turno. Valida
     * tutto prima di modificare lo stato. Se l'effetto chiede un input la carta resta in
     * mano e la giocata si completa in {@link #rispondiInput(String)}.
     *
     * <p>In {@link FaseTurno#RISPOSTA_STACKING} si gioca allo stesso modo: sono le regole
     * ({@code isGiocabile}) ad accettare solo le carte di pesca di valore sufficiente.</p>
     *
     * @return true se la giocata è stata accettata (completata o in attesa di input)
     */
    public boolean giocaCarta(int indiceCarta) {
        if (fase != FaseTurno.NORMALE && fase != FaseTurno.POST_PESCA
                && fase != FaseTurno.RISPOSTA_STACKING) {
            return false;
        }
        Giocatore giocatoreAttivo = getGiocatoreAttivo();
        Carta cartaSelezionata = giocatoreAttivo.getCartaInPosizione(indiceCarta);
        if (cartaSelezionata == null) {
            return false;
        }
        if (!regole.isGiocabile(giocatoreAttivo, cartaSelezionata, pilaDegliScarti.getCartaInCima(), this)) {
            return false;
        }

        Ieffetto effetto = cartaSelezionata.getEffetto();
        if (effetto.getRichiestaInput(this) != null) {
            mettiInAttesa(effetto, risposta -> completaGiocata(cartaSelezionata, risposta));
            return true;
        }
        completaGiocata(cartaSelezionata, null);
        return true;
    }

    /**
     * Unico punto per rispondere a qualunque richiesta di input. La risposta la valida
     * l'effetto in attesa; se è valida la fase torna NORMALE e si esegue il
     * completamento salvato, che decide la fase successiva.
     *
     * @return false se non si è in attesa di input o se la risposta non è valida (la richiesta resta aperta)
     */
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

    /**
     * Pesca volontaria, permessa solo in NORMALE; dopo si è in POST_PESCA. Quante carte
     * pescare lo decidono le regole; con la Doppia pesca si passa da
     * {@link #pescaConScelta}.
     */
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
        verificaEliminazioni();
        // Mercy rule: se la pesca lo ha eliminato, il turno passa al successivo.
        if (!giocatore.isInGioco()) {
            chiudiTurno();
            return true;
        }
        cartaAppenaPescata = cartePescate.isEmpty() ? null : cartePescate.get(cartePescate.size() - 1);
        fase = FaseTurno.POST_PESCA;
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

    /**
     * Chiude la finestra UNO; se UNO non è stato dichiarato le regole applicano la
     * penalità (che passa da {@link #applicaPescaForzata}).
     */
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

    // ------------------------------------------------------------------
    // Stacking (Step 5)
    // ------------------------------------------------------------------

    /**
     * Il giocatore non risponde allo stacking: pesca il totale e perde il turno. È
     * permesso anche se avrebbe una risposta valida.
     *
     * <p>Se una passiva annulla del tutto la penalità (La Roccia su un +2 singolo) la
     * carta non ha effetto su di lui: non perde il turno e lo gioca in NORMALE.</p>
     */
    public boolean accettaPenalita() {
        if (fase != FaseTurno.RISPOSTA_STACKING) {
            return false;
        }
        Giocatore giocatore = getGiocatoreAttivo();
        Accumulo accettato = accumulo;
        accumulo = null;
        registraEvento(EventoPartita.penalitaAccettata(giocatore, accettato.totale()));
        boolean annullata = isPenalitaAnnullata(giocatore, accettato.totale(), accettato.getOriginePenalita());
        applicaPescaForzata(giocatore, accettato.totale(), accettato.getOriginePenalita());
        verificaEliminazioni();
        if (annullata && fase != FaseTurno.TERMINATA && giocatore.isInGioco()) {
            fase = FaseTurno.NORMALE;
            return true;
        }
        chiudiTurno();
        return true;
    }

    /**
     * Unico punto d'ingresso delle penalità delle carte di pesca (+2, +4, +6, +10):
     * l'effetto non sa se lo stacking è attivo, lo chiede Partita alle regole.
     * <ul>
     *   <li>senza stacking il successivo pesca subito e salta il turno (a meno che una
     *       passiva annulli la penalità);</li>
     *   <li>con lo stacking nessuno pesca e nessuno salta: la penalità apre o fa crescere
     *       l'accumulo, e {@link #chiudiTurno()} porta il successivo in RISPOSTA_STACKING.</li>
     * </ul>
     * Per questo il +4 cambio giro con 2 giocatori torna a chi l'ha giocato: il salto lo
     * chiede il cambio giro, non il +4 (decisione presa).
     */
    void applicaPenalitaPesca(int numeroCarte, OriginePesca origine) {
        Objects.requireNonNull(origine, "origine non puo essere null");
        if (!regole.isAccumuloAttivo()) {
            Giocatore vittima = getProssimoGiocatore();
            boolean annullata = isPenalitaAnnullata(vittima, numeroCarte, origine);
            applicaPescaForzata(vittima, numeroCarte, origine);
            if (!annullata) {
                segnalaSaltoTurno();
            }
            return;
        }
        accumulo = accumulo == null ? Accumulo.apri(numeroCarte, origine) : accumulo.aggiungi(numeroCarte);
        registraEvento(EventoPartita.accumuloAumentato(accumulo.totale()));
    }

    /** true se le passive del bersaglio azzerano una penalità di pesca (La Roccia sul +2 singolo). */
    private boolean isPenalitaAnnullata(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
        return numeroCarte > 0
                && regole.calcolaCartePescaForzata(new ContestoPesca(bersaglio, numeroCarte, origine)) == 0;
    }

    // ------------------------------------------------------------------
    // Abilità attive dei Legend (Step 6)
    // ------------------------------------------------------------------

    /**
     * true se il giocatore di turno può usare ora la sua abilità: solo in NORMALE (prima
     * di pescare o giocare, mai durante lo stacking), con l'abilità carica e i suoi
     * prerequisiti soddisfatti ({@link Ieffetto#isAttivabile}).
     */
    public boolean isAbilitaUsabile() {
        if (fase != FaseTurno.NORMALE) {
            return false;
        }
        AbilitaAttiva abilita = getGiocatoreAttivo().getAbilitaAttiva();
        return abilita != null && abilita.isPronta() && abilita.getEffetto().isAttivabile(this);
    }

    /**
     * Usa l'abilità attiva del giocatore di turno, con lo stesso meccanismo di una carta
     * (eventuale bersaglio con {@link #rispondiInput(String)}). Non consuma il turno.
     */
    public boolean usaAbilita() {
        if (!isAbilitaUsabile()) {
            return false;
        }
        Giocatore giocatore = getGiocatoreAttivo();
        AbilitaAttiva abilita = giocatore.getAbilitaAttiva();
        Ieffetto effetto = abilita.getEffetto();
        if (effetto.getRichiestaInput(this) != null) {
            mettiInAttesa(effetto, risposta -> completaAbilita(giocatore, abilita, risposta));
            return true;
        }
        completaAbilita(giocatore, abilita, null);
        return true;
    }

    /**
     * Applica l'abilità e avvia la ricarica, poi controlla la Mercy rule (il bersaglio
     * del Castigatore o chi riceve una mano grande può superare il limite). Se chi l'ha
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

    /**
     * Doppia pesca (passiva dell'Acrobata): pesca {@code numero} carte e il giocatore
     * sceglie quale tenere; le altre tornano in fondo al mazzo. Con meno di 2 carte non
     * c'è scelta. Vale solo nella partita normale, dove nessuno viene eliminato: per
     * questo non serve la Mercy rule.
     */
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
            cartaAppenaPescata = cartePescate.isEmpty() ? null : cartePescate.get(0);
            fase = FaseTurno.POST_PESCA;
            return;
        }
        EffettoSceltaCartaPescata scelta = new EffettoSceltaCartaPescata(cartePescate);
        mettiInAttesa(scelta, risposta -> {
            scelta.attivaEffetto(this, risposta);
            cartaAppenaPescata = scelta.getCartaTenuta();
            fase = FaseTurno.POST_PESCA;
        });
    }

    /**
     * Pesca una carta, rimescolando gli scarti se il mazzo è vuoto. Non registra eventi
     * e non tocca il turno: la riusano pesca volontaria, effetti e penalità.
     *
     * @return la carta pescata, oppure null se mazzo e scarti sono esauriti
     */
    public Carta pescaSingola(Giocatore giocatore) {
        Objects.requireNonNull(giocatore, "giocatore non puo essere null");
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

    /**
     * Unico punto per tutte le pesche forzate (carte di pesca, penalità UNO, stacking,
     * abilità). Le regole decidono quante carte pescare davvero (passive: Salesman, La
     * Roccia); qui si registra l'evento, quindi gli effetti non devono farlo.
     *
     * @return le carte effettivamente pescate
     */
    public List<Carta> applicaPescaForzata(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
        ContestoPesca contesto = new ContestoPesca(bersaglio, numeroCarte, origine);
        int carteDaPescare = regole.calcolaCartePescaForzata(contesto);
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
     * Pesca forzata "a ripetizione" (roulette): una carta alla volta finché una soddisfa
     * la condizione, finché mazzo e scarti finiscono o finché il bersaglio raggiunge la
     * soglia di eliminazione. Il numero di carte non è noto prima, quindi non passa
     * dalle passive: Salesman non ha lo sconto sulla roulette (decisione presa).
     *
     * @return le carte pescate; l'ultima è quella che ha fermato la pesca
     */
    public List<Carta> applicaPescaFinoA(Giocatore bersaglio, Predicate<Carta> condizioneDiArresto,
                                         OriginePesca origine) {
        Objects.requireNonNull(bersaglio, "bersaglio non puo essere null");
        Objects.requireNonNull(condizioneDiArresto, "condizioneDiArresto non puo essere null");
        List<Carta> cartePescate = new ArrayList<>();
        while (true) {
            Carta carta = pescaSingola(bersaglio);
            if (carta == null) {
                break;
            }
            cartePescate.add(carta);
            if (condizioneDiArresto.test(carta) || isDaEliminare(bersaglio)) {
                break;
            }
        }
        registraEvento(EventoPartita.pescaForzata(bersaglio, cartePescate.size(), origine));
        return cartePescate;
    }

    void rimettiInFondoAlMazzo(Carta carta) {
        mazzo.aggiungiInFondo(carta);
    }

    // ------------------------------------------------------------------
    // Operazioni usate dagli effetti
    // ------------------------------------------------------------------

    /** Colore scelto per un jolly; null non è ammesso perché la partita resterebbe senza colore. */
    void applicaColoreScelto(Colore coloreScelto) {
        coloreAttuale = Objects.requireNonNull(coloreScelto, "coloreScelto non puo essere null");
        registraEvento(EventoPartita.coloreScelto(getGiocatoreAttivo(), coloreScelto));
    }

    void segnalaSaltoTurno() {
        ordine.segnalaSalto();
    }

    /**
     * Carta Blocca: il prossimo salta il turno, a meno che una sua passiva lo renda
     * immune (Pelle di ghiaccio). È separato da {@link #segnalaSaltoTurno()} perché quel
     * metodo lo usano anche cambio giro, +2 e roulette: lì il Freezer deve saltare,
     * l'immunità vale solo contro il Blocca (decisione presa).
     */
    void bloccaProssimo() {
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

    void concediTurnoExtra() {
        ordine.concediTurnoExtra();
    }

    /** Mette delle carte negli scarti sotto la cima, senza attivarne gli effetti (Scarta tutto). */
    void scartaSottoLaCima(List<Carta> carte) {
        pilaDegliScarti.inserisciSottoLaCima(carte);
    }

    // ------------------------------------------------------------------
    // Svolgimento del turno
    // ------------------------------------------------------------------

    /** Sospende un'azione in attesa di risposta: unico modo in cui si apre ATTESA_INPUT. */
    private void mettiInAttesa(Ieffetto effetto, Consumer<String> completamento) {
        azioneInAttesa = new AzioneInAttesa(effetto, completamento);
        fase = FaseTurno.ATTESA_INPUT;
    }

    /**
     * Parte finale di una giocata: sposta la carta negli scarti, applica l'effetto e
     * decide come prosegue. L'ordine dei controlli conta: prima la Mercy rule (l'effetto
     * può aver eliminato qualcuno, anche chi ha giocato), poi la vittoria, poi la
     * finestra UNO, altrimenti il turno passa.
     */
    private void completaGiocata(Carta carta, String risposta) {
        Giocatore giocatoreAttivo = getGiocatoreAttivo();
        List<Carta> manoPrima = new ArrayList<>(giocatoreAttivo.getMano());
        giocatoreAttivo.rimuoviCarta(carta);
        pilaDegliScarti.aggiungiCarta(carta);

        // Una carta nera non cambia il colore da sola: lo imposta l'effetto con il colore scelto.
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

    /**
     * Si deve dichiarare UNO se dopo la giocata resta una sola carta che il giocatore
     * <b>aveva già</b> (confronto per identità). Così la finestra UNO si apre dopo una
     * giocata normale o dopo Scarta tutto, ma non dopo uno scambio (7) o una rotazione
     * (0) di mani, perché lì la carta rimasta viene da un altro giocatore.
     */
    private static boolean deveDichiarareUno(Giocatore giocatore, List<Carta> manoPrima) {
        List<Carta> mano = giocatore.getMano();
        if (mano.size() != 1 || manoPrima.size() < 2) {
            return false;
        }
        Carta rimasta = mano.get(0);
        return manoPrima.stream().anyMatch(carta -> carta == rimasta);
    }

    /**
     * Mercy rule: elimina chi ha raggiunto la soglia. Si chiama solo in punti sicuri,
     * cioè dopo che un effetto o una pesca sono stati applicati per intero: altrimenti un
     * +10, che fa pescare e poi chiede il salto, farebbe saltare il turno a un innocente.
     * Se l'eliminato era chi doveva saltare, il salto si annulla; se è il giocatore di
     * turno, il turno lo fa avanzare il chiamante.
     */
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

    /** Le carte dell'eliminato tornano subito nel mazzo, che viene rimescolato (decisione del progetto). */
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
     * Chiude il turno del giocatore di turno e passa al successivo. È l'unico punto che
     * decide la fase del turno nuovo: RISPOSTA_STACKING se c'è un accumulo, altrimenti
     * NORMALE. Così l'accumulo "passa al successivo" qualunque sia il motivo per cui il
     * turno si chiude. Qui finiscono anche le passive temporanee (Arcobaleno) di chi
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
