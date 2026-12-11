package unolegends.model.stati;

import unolegends.model.FasePartita;
import unolegends.model.Giocatore;
import unolegends.model.Partita;

/**
 * Stato di risposta allo stacking (Flyweight): il giocatore può rilanciare con una
 * carta di pesca compatibile oppure accettare l'accumulo corrente.
 */
public final class StatoRispostaStacking extends StatoPartita {
    public static final StatoRispostaStacking INSTANCE = new StatoRispostaStacking();

    private StatoRispostaStacking() {
        super(FasePartita.RISPOSTA_STACKING);
    }

    @Override
    public boolean giocaCarta(Partita partita, int indiceCarta) {
        return giocaCartaDallaMano(partita, indiceCarta);
    }

    @Override
    public boolean accettaPenalita(Partita partita) {
        Giocatore giocatore = partita.getGiocatoreAttivo();
        boolean annullata = partita.consumaAccumulo(giocatore);
        partita.verificaEliminazioni();
        if (annullata && partita.getFase() != FasePartita.TERMINATA && giocatore.isInGioco()) {
            partita.cambiaStato(StatoInizioTurno.INSTANCE);
            return true;
        }
        partita.chiudiTurno();
        return true;
    }
}
