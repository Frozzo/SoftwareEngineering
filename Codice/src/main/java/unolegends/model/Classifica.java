package unolegends.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Chi è uscito dalla partita e in che ordine, e la classifica finale.
 *
 * <p>GRASP <b>Information Expert</b> sull'ordine d'arrivo: tiene i terminati e gli
 * eliminati nell'ordine in cui escono e stila la classifica. Non registra eventi e non
 * tocca il mazzo: lo fa {@link Partita}, che la crea e la possiede (Creator) e che sa
 * cosa raccontare quando un giocatore esce.</p>
 */
final class Classifica {
    private final List<Giocatore> terminati = new ArrayList<>();
    private final List<Giocatore> eliminati = new ArrayList<>();
    private List<Giocatore> finale = List.of();

    /** Il giocatore ha finito le carte: esce dai turni. @return la sua posizione (1 = primo) */
    int registraTerminato(Giocatore giocatore) {
        giocatore.segnaComeTerminato();
        terminati.add(giocatore);
        return terminati.size();
    }

    void registraEliminato(Giocatore giocatore) {
        giocatore.segnaComeEliminato();
        eliminati.add(giocatore);
    }

    /**
     * Stila la classifica finale: prima chi ha finito le carte (nell'ordine in cui ha
     * finito), poi chi era ancora in gioco (meno carte = posizione migliore), poi gli
     * eliminati (l'ultimo eliminato davanti al primo).
     */
    void stila(List<Giocatore> giocatori) {
        List<Giocatore> risultato = new ArrayList<>(terminati);
        giocatori.stream()
                .filter(Giocatore::isInGioco)
                .sorted(Comparator.comparingInt(g -> g.getMano().size()))
                .forEach(risultato::add);
        List<Giocatore> eliminatiDalPiuRecente = new ArrayList<>(eliminati);
        Collections.reverse(eliminatiDalPiuRecente);
        risultato.addAll(eliminatiDalPiuRecente);
        finale = List.copyOf(risultato);
    }

    /** Giocatori che hanno finito le carte, nell'ordine d'arrivo (posizione = indice + 1). */
    List<Giocatore> getTerminati() {
        return Collections.unmodifiableList(terminati);
    }

    int getNumeroTerminati() {
        return terminati.size();
    }

    /** Classifica finale, vuota finché la partita non è finita. */
    List<Giocatore> getFinale() {
        return finale;
    }

    /** Primo della classifica finale, oppure null se la partita non è finita. */
    Giocatore getVincitore() {
        return finale.isEmpty() ? null : finale.get(0);
    }
}
