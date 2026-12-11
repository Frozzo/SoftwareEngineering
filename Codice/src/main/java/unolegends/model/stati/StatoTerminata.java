package unolegends.model.stati;

import unolegends.model.FasePartita;

/**
 * Stato finale assorbente della partita (Flyweight): rifiuta tutti i comandi
 * ereditando i default {@code false} di {@link StatoPartita}.
 */
public final class StatoTerminata extends StatoPartita {
    public static final StatoTerminata INSTANCE = new StatoTerminata();

    private StatoTerminata() {
        super(FasePartita.TERMINATA);
    }
}
