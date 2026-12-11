package unolegends.model.stati;

import java.util.ArrayList;
import java.util.List;

import unolegends.model.Carta;
import unolegends.model.FasePartita;
import unolegends.model.Giocatore;
import unolegends.model.Partita;
import unolegends.model.RichiestaInput;
import unolegends.model.effetti.IEffetto;

/**
 * Classe base del pattern GoF <b>State</b> per il ciclo di vita di {@link Partita}
 * ({@code Context}).
 *
 * <p>Gerarchia piatta a un solo livello: i 6 stati concreti corrispondono 1-a-1 ai
 * valori di {@link FasePartita}. Ogni sottoclasse incapsula il comportamento reale
 * della propria fase; i comandi non leciti ereditano il default {@code false}/{@code null}.
 * Gli stati senza attributi propri sono condivisi come <b>Flyweight</b>.</p>
 */
public abstract class StatoPartita {
    private final FasePartita fase;

    protected StatoPartita(FasePartita fase) {
        this.fase = fase;
    }

    public final FasePartita getFase() {
        return fase;
    }

    public Carta getCartaAppenaPescata() {
        return null;
    }

    public RichiestaInput getRichiestaInput(Partita partita) {
        return null;
    }

    public boolean giocaCarta(Partita partita, int indiceCarta) {
        return false;
    }

    public boolean rispondiInput(Partita partita, String risposta) {
        return false;
    }

    public boolean pescaCarta(Partita partita) {
        return false;
    }

    public boolean passaTurno(Partita partita) {
        return false;
    }

    public boolean completaDichiarazioneUno(Partita partita, boolean unoDichiarato) {
        return false;
    }

    public boolean accettaPenalita(Partita partita) {
        return false;
    }

    public boolean isAbilitaUsabile(Partita partita) {
        return false;
    }

    public boolean usaAbilita(Partita partita) {
        return false;
    }

    /**
     * Logica condivisa di giocata di una carta dalla mano, richiamata dagli stati che
     * la consentono ({@link StatoInizioTurno}, {@link StatoPostPesca},
     * {@link StatoRispostaStacking}).
     */
    protected final boolean giocaCartaDallaMano(Partita partita, int indiceCarta) {
        Giocatore giocatoreAttivo = partita.getGiocatoreAttivo();
        Carta cartaSelezionata = giocatoreAttivo.getCartaInPosizione(indiceCarta);
        if (cartaSelezionata == null || !partita.isCartaGiocabile(giocatoreAttivo, cartaSelezionata)) {
            return false;
        }
        IEffetto effetto = cartaSelezionata.getEffetto();
        if (effetto.richiedeInput(partita)) {
            partita.mettiInAttesa(effetto, risposta -> completaGiocata(partita, cartaSelezionata, risposta));
            return true;
        }
        completaGiocata(partita, cartaSelezionata, null);
        return true;
    }

    private static void completaGiocata(Partita partita, Carta carta, String risposta) {
        Giocatore giocatoreAttivo = partita.getGiocatoreAttivo();
        List<Carta> manoPrima = new ArrayList<>(giocatoreAttivo.getMano());
        giocatoreAttivo.rimuoviCarta(carta);
        partita.getPilaDegliScarti().aggiungiCarta(carta);
        partita.impostaColoreDaCarta(carta);

        carta.getEffetto().attivaEffetto(partita, risposta);

        partita.verificaEliminazioni();
        if (partita.getFase() == FasePartita.TERMINATA) {
            return;
        }
        if (!giocatoreAttivo.isInGioco()) {
            partita.chiudiTurno();
            return;
        }
        if (partita.getRegole().isVincitore(giocatoreAttivo, partita)) {
            partita.registraTerminato(giocatoreAttivo);
            if (partita.getFase() != FasePartita.TERMINATA) {
                partita.chiudiTurno();
            }
            return;
        }
        if (deveDichiarareUno(giocatoreAttivo, manoPrima)) {
            partita.cambiaStato(StatoAttesaUno.INSTANCE);
            return;
        }
        partita.chiudiTurno();
    }

    private static boolean deveDichiarareUno(Giocatore giocatore, List<Carta> manoPrima) {
        List<Carta> mano = giocatore.getMano();
        if (mano.size() != 1 || manoPrima.size() < 2) {
            return false;
        }
        Carta rimasta = mano.get(0);
        return manoPrima.stream().anyMatch(carta -> carta == rimasta);
    }
}
