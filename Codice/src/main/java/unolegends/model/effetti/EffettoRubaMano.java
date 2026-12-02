package unolegends.model.effetti;

import unolegends.model.EventoPartita;
import unolegends.model.Giocatore;
import unolegends.model.Partita;

public final class EffettoRubaMano extends EffettoConBersaglio {

    @Override
    protected boolean ammetteBersaglio(Giocatore bersaglio) {
        return bersaglio.getMano().size() > 1;
    }

    @Override
    protected void applicaAlBersaglio(Partita partita, Giocatore giocatore, Giocatore bersaglio) {
        giocatore.scambiaManoCon(bersaglio);
        partita.registraEvento(EventoPartita.maniScambiate(giocatore, bersaglio));
    }
}
