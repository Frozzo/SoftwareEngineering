package unolegends.model.stati;

import java.util.List;

import unolegends.model.Carta;
import unolegends.model.EventoPartita;
import unolegends.model.FasePartita;
import unolegends.model.Giocatore;
import unolegends.model.Partita;
import unolegends.model.effetti.EffettoSceltaCartaPescata;
import unolegends.model.effetti.IEffetto;
import unolegends.model.legend.AbilitaAttiva;

/**
 * Stato iniziale del turno (Flyweight): il giocatore può giocare una carta, pescare
 * dal mazzo (inclusa la Doppia pesca) oppure usare l'abilità attiva del proprio Legend.
 */
public final class StatoInizioTurno extends StatoPartita {
    public static final StatoInizioTurno INSTANCE = new StatoInizioTurno();

    private StatoInizioTurno() {
        super(FasePartita.INIZIO_TURNO);
    }

    @Override
    public boolean giocaCarta(Partita partita, int indiceCarta) {
        return giocaCartaDallaMano(partita, indiceCarta);
    }

    @Override
    public boolean pescaCarta(Partita partita) {
        Giocatore giocatore = partita.getGiocatoreAttivo();
        int carteTraCuiScegliere = partita.getRegole().getCarteTraCuiScegliereInPesca(giocatore);
        if (carteTraCuiScegliere > 1) {
            pescaConScelta(partita, giocatore, carteTraCuiScegliere);
            return true;
        }
        List<Carta> cartePescate = partita.getRegole().pescaVolontaria(giocatore, partita);
        partita.registraEvento(EventoPartita.pescaVolontaria(giocatore, cartePescate.size()));
        Carta ultimaPescata = cartePescate.isEmpty() ? null : cartePescate.get(cartePescate.size() - 1);
        concludiPescaVolontaria(partita, giocatore, ultimaPescata);
        return true;
    }

    @Override
    public boolean isAbilitaUsabile(Partita partita) {
        AbilitaAttiva abilita = partita.getGiocatoreAttivo().getAbilitaAttiva();
        return abilita != null && abilita.isPronta() && abilita.getEffetto().isAttivabile(partita);
    }

    @Override
    public boolean usaAbilita(Partita partita) {
        if (!isAbilitaUsabile(partita)) {
            return false;
        }
        Giocatore giocatore = partita.getGiocatoreAttivo();
        AbilitaAttiva abilita = giocatore.getAbilitaAttiva();
        IEffetto effetto = abilita.getEffetto();
        if (effetto.richiedeInput(partita)) {
            partita.mettiInAttesa(effetto, risposta -> completaAbilita(partita, giocatore, abilita, risposta));
            return true;
        }
        completaAbilita(partita, giocatore, abilita, null);
        return true;
    }

    private static void pescaConScelta(Partita partita, Giocatore giocatore, int numero) {
        List<Carta> cartePescate = partita.pescaCarte(giocatore, numero);
        partita.registraEvento(EventoPartita.pescaVolontaria(giocatore, cartePescate.size()));
        if (cartePescate.size() < 2) {
            concludiPescaVolontaria(partita, giocatore, cartePescate.isEmpty() ? null : cartePescate.get(0));
            return;
        }
        EffettoSceltaCartaPescata scelta = new EffettoSceltaCartaPescata(cartePescate);
        partita.mettiInAttesa(scelta, risposta -> {
            scelta.attivaEffetto(partita, risposta);
            concludiPescaVolontaria(partita, giocatore, scelta.getCartaTenuta());
        });
    }

    private static void concludiPescaVolontaria(Partita partita, Giocatore giocatore, Carta ultimaPescata) {
        partita.verificaEliminazioni();
        if (partita.getFase() == FasePartita.TERMINATA) {
            return;
        }
        if (!giocatore.isInGioco()) {
            partita.chiudiTurno();
            return;
        }
        partita.cambiaStato(new StatoPostPesca(ultimaPescata));
    }

    private static void completaAbilita(Partita partita, Giocatore giocatore, AbilitaAttiva abilita, String risposta) {
        abilita.avviaRicarica();
        partita.registraEvento(EventoPartita.abilitaUsata(giocatore));
        abilita.getEffetto().attivaEffetto(partita, risposta);
        partita.verificaEliminazioni();
        if (partita.getFase() == FasePartita.TERMINATA) {
            return;
        }
        if (!giocatore.isInGioco()) {
            partita.chiudiTurno();
            return;
        }
        partita.cambiaStato(INSTANCE);
    }
}
