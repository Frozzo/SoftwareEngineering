package unolegends.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Ordine dei turni: di chi è il turno, in che senso si gira e chi viene dopo.
 *
 * <p>GRASP <b>Information Expert</b>: ha tutti i dati dell'ordine (giocatori, indice
 * del giocatore di turno, senso, salto e turni extra in sospeso), quindi è l'unico a
 * calcolarlo. In particolare "chi viene dopo" lo calcola solo
 * {@link #trovaProssimoIndice}: nessun altro scrive {@code (i ± 1) % n}. Lo crea e lo
 * possiede {@link Partita} (Creator), che decide <i>quando</i> il turno passa; questa
 * classe decide <i>a chi</i>.</p>
 *
 * <p>Il giocatore congelato è "come se non ci fosse": non è il prossimo, non conta
 * fra i partecipanti e il suo turno viene consumato in {@link #avanzaDiUno()}.</p>
 */
final class OrdineDiGioco {
    private final List<Giocatore> giocatori;
    private final RegistroEventi registro;
    private int indiceAttivo;
    private boolean sensoOrario = true;
    /** Il prossimo avanzamento deve saltare un giocatore (Blocca, +2 senza stacking, cambio giro a 2). */
    private boolean saltaProssimo;
    /** Turni in più del giocatore di turno (Salta tutti, Double card); contatore perché si sommano. */
    private int turniExtra;

    /**
     * L'indice parte dall'ultimo giocatore, così il primo avanzamento (alla chiusura del
     * turno della carta iniziale) porta il turno al primo.
     */
    OrdineDiGioco(List<Giocatore> giocatori, RegistroEventi registro) {
        this.giocatori = List.copyOf(giocatori);
        this.registro = Objects.requireNonNull(registro, "registro non puo essere null");
        this.indiceAttivo = this.giocatori.size() - 1;
    }

    List<Giocatore> getGiocatori() {
        return giocatori;
    }

    Giocatore getAttivo() {
        return giocatori.get(indiceAttivo);
    }

    int getIndiceAttivo() {
        return indiceAttivo;
    }

    boolean isSensoOrario() {
        return sensoOrario;
    }

    /** La carta iniziale chiede un input: risponde il primo giocatore, che è anche di turno. */
    void iniziaDalPrimo() {
        indiceAttivo = 0;
    }

    /**
     * Chi giocherà davvero dopo il giocatore di turno, senza avanzare: lo usano gli
     * effetti sul "successivo" (+2, Blocca). Salta i congelati, quindi con 2 giocatori e
     * l'avversario congelato il prossimo è chi gioca.
     */
    Giocatore getProssimo() {
        return giocatori.get(trovaProssimoIndice(indiceAttivo, Giocatore::partecipaAiTurni));
    }

    /** Giocatori che partecipano ai turni, a partire da quello di turno e nel senso di gioco (carta 0). */
    List<Giocatore> getPartecipantiNelSenso() {
        List<Giocatore> ordine = new ArrayList<>();
        int indice = indiceAttivo;
        for (int i = 0; i < getNumeroPartecipanti(); i++) {
            ordine.add(giocatori.get(indice));
            indice = trovaProssimoIndice(indice, Giocatore::partecipaAiTurni);
        }
        return ordine;
    }

    /** Giocatori in gioco e non congelati. */
    int getNumeroPartecipanti() {
        return (int) giocatori.stream().filter(Giocatore::partecipaAiTurni).count();
    }

    /**
     * Inverte il senso di gioco. Con due soli partecipanti invertire il senso equivale a
     * far saltare il turno all'altro (regola ufficiale, vale in tutte le modalità).
     */
    void invertiSenso() {
        sensoOrario = !sensoOrario;
        registro.registra(EventoPartita.sensoInvertito());
        if (getNumeroPartecipanti() == 2) {
            segnalaSalto();
        }
    }

    void segnalaSalto() {
        saltaProssimo = true;
    }

    /** Annulla il salto in sospeso: serve quando chi doveva saltare viene eliminato (Mercy rule). */
    void annullaSalto() {
        saltaProssimo = false;
    }

    void concediTurnoExtra() {
        turniExtra++;
    }

    /**
     * Passa il turno. Nell'ordine: se il giocatore di turno ha un turno extra (ed è
     * ancora in gioco) rigioca lui; altrimenti si avanza al successivo e, se c'era un
     * salto in sospeso, si avanza una seconda volta. Ogni caso registra il suo evento.
     */
    void avanza() {
        if (turniExtra > 0) {
            if (getAttivo().isInGioco()) {
                turniExtra--;
                registro.registra(EventoPartita.turnoExtra(getAttivo()));
                return;
            }
            // Chi aveva il turno extra è uscito (ha finito le carte o è stato eliminato).
            turniExtra = 0;
        }
        avanzaDiUno();
        if (saltaProssimo) {
            saltaProssimo = false;
            registro.registra(EventoPartita.turnoSaltato(getAttivo()));
            avanzaDiUno();
        }
    }

    /**
     * Passa al prossimo giocatore in gioco. Se tocca a un congelato, il suo turno passa:
     * è l'unico punto in cui il congelamento si consuma, perché è l'unico in cui un turno
     * passa davvero.
     */
    private void avanzaDiUno() {
        indiceAttivo = trovaProssimoIndice(indiceAttivo, Giocatore::isInGioco);
        while (getAttivo().isCongelato()) {
            Giocatore congelato = getAttivo();
            congelato.consumaTurnoCongelato();
            registro.registra(EventoPartita.turnoCongelato(congelato));
            indiceAttivo = trovaProssimoIndice(indiceAttivo, Giocatore::isInGioco);
        }
    }

    /**
     * Unico punto che calcola "chi viene dopo": da {@code daIndice} avanza nel senso di
     * gioco fino al primo giocatore che soddisfa il criterio. Il criterio è
     * {@link Giocatore#isInGioco()} per l'avanzamento vero (che poi consuma i turni dei
     * congelati) e {@link Giocatore#partecipaAiTurni()} per sapere chi giocherà davvero.
     *
     * <p>Il giro arriva fino a {@code daIndice} compreso: se nessun altro soddisfa il
     * criterio il prossimo è lui stesso; se nessuno lo soddisfa restituisce
     * {@code daIndice} (succede solo a partita finita).</p>
     */
    private int trovaProssimoIndice(int daIndice, Predicate<Giocatore> criterio) {
        int numeroGiocatori = giocatori.size();
        int passo = sensoOrario ? 1 : -1;
        int indice = daIndice;
        for (int tentativi = 0; tentativi < numeroGiocatori; tentativi++) {
            indice = Math.floorMod(indice + passo, numeroGiocatori);
            if (criterio.test(giocatori.get(indice))) {
                return indice;
            }
        }
        return daIndice;
    }
}
