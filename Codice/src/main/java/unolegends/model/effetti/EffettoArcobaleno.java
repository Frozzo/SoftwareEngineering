package unolegends.model.effetti;

import unolegends.model.Partita;
import unolegends.model.legend.PassivaColoreLibero;

/**
 * Abilità attiva "Arcobaleno" del Daltonico: per il resto del turno può giocare
 * qualsiasi carta, senza controllare la compatibilità.
 *
 * <p>Sostituisce per il turno la passiva del giocatore con {@link PassivaColoreLibero};
 * a fine turno {@code Partita.chiudiTurno()} rimette quella del Legend. Il Daltonico non
 * perde nulla, perché Colore libero comprende Daltonismo. Così si riusa il meccanismo
 * delle passive e in Partita non c'è un flag in più. Vale solo nella giocata normale:
 * durante lo stacking le abilità non si usano e la compatibilità non conta.</p>
 */
public final class EffettoArcobaleno implements IEffetto {
    @Override
    public void attivaEffetto(Partita partita) {
        partita.getGiocatoreAttivo().sostituisciPassivaPerIlTurno(new PassivaColoreLibero());
    }
}
