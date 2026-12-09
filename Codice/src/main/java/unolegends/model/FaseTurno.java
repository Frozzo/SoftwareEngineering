package unolegends.model;

public enum FaseTurno {
    /** Inizio del turno: si può giocare una carta o pescare. */
    NORMALE,
    /** Dopo una pesca volontaria: si può giocare una carta della mano o passare. */
    POST_PESCA,
    /** Un effetto aspetta una risposta: si accetta solo {@link Partita#rispondiInput(String)}. */
    ATTESA_INPUT,
    /** Il giocatore è rimasto con una carta: si accetta solo la dichiarazione UNO. */
    ATTESA_UNO,
    /** C'è un accumulo di pesca */
    RISPOSTA_STACKING,
    /** La partita è finita: nessun comando è accettato. */
    TERMINATA;
    /** true se in questa fase il giocatore di turno può giocare una carta dalla mano. */

    public boolean consenteGiocata() {
        return this == NORMALE || this == POST_PESCA || this == RISPOSTA_STACKING;
    }
}
