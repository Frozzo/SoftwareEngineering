package unolegends.model.effetti;

import unolegends.model.EventoPartita;
import unolegends.model.Giocatore;
import unolegends.model.Partita;
import unolegends.model.RichiestaInput;


public final class EffettoScambiaMano extends EffettoConBersaglio {

    /** Non chiede nulla se la 7 è l'ultima carta in mano o se nessuno è bersagliabile. */
    @Override
    public RichiestaInput getRichiestaInput(Partita partita) {
        if (partita.getGiocatoreAttivo().getMano().size() <= 1 || getBersagli(partita).isEmpty()) {
            return null;
        }
        return super.getRichiestaInput(partita);
    }

    @Override
    protected void applicaAlBersaglio(Partita partita, Giocatore giocatore, Giocatore bersaglio) {
        if (giocatore.getMano().isEmpty()) {
            return; // ultima carta: ha vinto, niente scambio
        }
        giocatore.scambiaManoCon(bersaglio);
        partita.registraEvento(EventoPartita.maniScambiate(giocatore, bersaglio));
    }

    @Override
    public boolean isAmmessoComeCartaIniziale() {
        return false;
    }
}
