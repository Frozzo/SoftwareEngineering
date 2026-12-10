package unolegends.model;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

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
     * Ordine dei turni della partita: chi è di turno, senso di gioco, salti e turni extra.
     *
     * <p>È package-private di proposito: la usa solo {@link Partita}, che la crea e le delega.
     * Gli effetti (in {@code model.effetti}) non la vedono e devono passare da {@code Partita}.</p>
     */
    OrdineDiGioco(List<Giocatore> giocatori, RegistroEventi registro) {
        this.giocatori = List.copyOf(giocatori);
        this.registro = registro;
        this.indiceAttivo = this.giocatori.size() - 1;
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

    void invertiSenso() {
        sensoOrario = !sensoOrario;
        registro.registra(EventoPartita.sensoInvertito(this.getAttivo()));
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
