package unolegends.controller;

import java.util.List;

/**
 * Unico DTO che la UI riceve dal controller: uno snapshot della partita già
 * tradotto in dati di presentazione (stringhe, numeri, enum della UI).
 *
 * <p>Dallo Step 6 contiene anche i dati dei Legend: per ogni giocatore il nome del
 * Legend e la ricarica dell'abilità ({@link Giocatore}), e per il giocatore di turno
 * il nome dell'abilità che può usare adesso ({@code abilitaDisponibile}), così la CLI
 * mostra la voce di menu solo quando il comando sarebbe accettato.</p>
 *
 * <p>Con l'interfaccia grafica le carte non sono più semplici stringhe ma il tipo
 * interno {@link Carta} (valore, colore, testo per la CLI e "si può giocare adesso"):
 * la GUI disegna la carta a partire da valore e colore, la CLI continua a stampare il
 * testo. Per lo stesso motivo lo stato riporta il colore attivo e le carte nel mazzo.</p>
 *
 * @param abilitaDisponibile nome dell'abilità attiva che il giocatore di turno può usare ora,
 *                           oppure {@code null} se non può usarne nessuna
 * @param coloreAttuale      nome del colore da seguire (per un jolly è quello scelto),
 *                           oppure {@code null} se non è ancora stato scelto
 * @param carteNelMazzo      carte rimaste nel mazzo di pesca
 */
public record StatoPartitaDto(Fase fase, String nomeGiocatoreAttivo, List<Carta> mano,
                              Carta cartaInCima, Carta cartaAppenaPescata,
                              Richiesta richiestaInput, List<Giocatore> giocatori,
                              boolean sensoOrario, List<String> classifica, Accumulo accumulo,
                              String abilitaDisponibile, String coloreAttuale, int carteNelMazzo) {

    public StatoPartitaDto {
        mano = List.copyOf(mano);
        giocatori = List.copyOf(giocatori);
        classifica = List.copyOf(classifica);
    }

    /** Primo della classifica, oppure null se la partita non è finita. */
    public String nomeVincitore() {
        return classifica.isEmpty() ? null : classifica.get(0);
    }

    public enum Fase {
        NORMALE,
        POST_PESCA,
        ATTESA_INPUT,
        ATTESA_UNO,
        RISPOSTA_STACKING,
        TERMINATA
    }

    /**
     * Una carta come la vede la UI.
     *
     * @param valore    valore della carta ("7", "+2", "blocca turno", "cambia colore"...)
     * @param colore    nome del colore stampato sulla carta ("Rosso"... "Nero" per i jolly)
     * @param testo     descrizione già formattata per la CLI (con i colori ANSI)
     * @param giocabile true se il giocatore di turno può giocarla adesso; ha senso solo per
     *                  le carte della mano, per le altre è sempre false
     */
    public record Carta(String valore, String colore, String testo, boolean giocabile) {
    }

    /**
     * Accumulo dello stacking in corso, {@code null} se non ce n'è uno (Step 5).
     *
     * @param carteDaPescare        quante carte pesca chi accetta
     * @param valoreMinimoRisposta  valore di pesca minimo di una risposta (2 vuol dire "+2 o superiore")
     */
    public record Accumulo(int carteDaPescare, int valoreMinimoRisposta) {
    }

    /**
     * Richiesta di input da mostrare: la frase la scrive il controller, le opzioni
     * vengono dal model.
     */
    public record Richiesta(String messaggio, List<String> opzioni) {
        public Richiesta {
            opzioni = List.copyOf(opzioni);
        }
    }

    /**
     * Un giocatore come lo vede la UI.
     *
     * @param legend          nome del Legend, oppure {@code null} se la partita è senza Legend
     * @param ricaricaAbilita turni che mancano prima di poter riusare l'abilità (0 = pronta)
     */
    public record Giocatore(String nome, int numeroCarte, String stato, boolean diTurno,
                            String legend, int ricaricaAbilita) {
    }
}
