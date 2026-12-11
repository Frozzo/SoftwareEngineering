package unolegends.model.stati;

import unolegends.model.EventoPartita;
import unolegends.model.FasePartita;
import unolegends.model.Giocatore;
import unolegends.model.Partita;

/**
 * Finestra di dichiarazione UNO (Flyweight): accetta solo
 * {@link #completaDichiarazioneUno(Partita, boolean)}, applica l'eventuale penalità
 * e chiude il turno.
 */
public final class StatoAttesaUno extends StatoPartita {
    public static final StatoAttesaUno INSTANCE = new StatoAttesaUno();

    private StatoAttesaUno() {
        super(FasePartita.ATTESA_UNO);
    }

    @Override
    public boolean completaDichiarazioneUno(Partita partita, boolean unoDichiarato) {
        Giocatore giocatore = partita.getGiocatoreAttivo();
        if (unoDichiarato) {
            partita.registraEvento(EventoPartita.unoDichiarato(giocatore));
        }
        partita.getRegole().mancatoUno(giocatore, unoDichiarato, partita);
        partita.verificaEliminazioni();
        partita.chiudiTurno();
        return true;
    }
}
