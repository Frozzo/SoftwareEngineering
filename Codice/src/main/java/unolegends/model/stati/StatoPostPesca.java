package unolegends.model.stati;

import unolegends.model.Carta;
import unolegends.model.FasePartita;
import unolegends.model.Partita;

/**
 * Stato successivo a una pesca volontaria: il giocatore può giocare una carta dalla
 * mano oppure passare il turno. Detiene {@code cartaAppenaPescata}.
 */
public final class StatoPostPesca extends StatoPartita {
    private final Carta cartaAppenaPescata;

    public StatoPostPesca(Carta cartaAppenaPescata) {
        super(FasePartita.POST_PESCA);
        this.cartaAppenaPescata = cartaAppenaPescata;
    }

    @Override
    public Carta getCartaAppenaPescata() {
        return cartaAppenaPescata;
    }

    @Override
    public boolean giocaCarta(Partita partita, int indiceCarta) {
        return giocaCartaDallaMano(partita, indiceCarta);
    }

    @Override
    public boolean passaTurno(Partita partita) {
        partita.chiudiTurno();
        return true;
    }
}
