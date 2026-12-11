package unolegends.model;

/**
 * Fase corrente della {@link Partita}, esposta al controller per la traduzione nel DTO.
 */
public enum FasePartita {
    /** Scelta della mossa principale del turno: si può giocare, pescare o usare l'abilità. */
    INIZIO_TURNO,
    /** Dopo una pesca volontaria: si può giocare una carta della mano o passare. */
    POST_PESCA,
    /** Un effetto o un'abilità attende una risposta: si accetta solo {@link Partita#rispondiInput(String)}. */
    ATTESA_INPUT,
    /** Il giocatore è rimasto con una carta: si accetta solo la dichiarazione UNO. */
    ATTESA_UNO,
    /** C'è un accumulo di pesca attivo: si può rilanciare o accettare la penalità. */
    RISPOSTA_STACKING,
    /** La partita è conclusa: nessun comando è accettato. */
    TERMINATA;

    /** true se in questa fase il giocatore di turno può giocare una carta dalla mano. */
    public boolean consenteGiocata() {
        return this == INIZIO_TURNO || this == POST_PESCA || this == RISPOSTA_STACKING;
    }
}
