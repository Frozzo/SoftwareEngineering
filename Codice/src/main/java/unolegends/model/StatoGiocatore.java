package unolegends.model;

public enum StatoGiocatore {
    /** Partecipa ancora ai turni. */
    IN_GIOCO,
    /** Ha finito le carte e ha preso posto in classifica (in Endless la partita continua senza di lui). */
    TERMINATO,
    /** È stato eliminato (Mercy rule, Step 4): finisce in fondo alla classifica. */
    ELIMINATO
}
