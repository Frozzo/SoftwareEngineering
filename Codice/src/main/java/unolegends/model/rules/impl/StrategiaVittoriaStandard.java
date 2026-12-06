package unolegends.model.rules.impl;

import unolegends.model.rules.IStrategiaCondizioneVittoria;
import unolegends.model.Giocatore;
import unolegends.model.Partita;

/**
 * Regola standard: vince chi rimane senza carte in mano.
 */
public final class StrategiaVittoriaStandard implements IStrategiaCondizioneVittoria {
    @Override
    public boolean isVincitore(Giocatore giocatore, Partita partita) {
        return giocatore.getMano().isEmpty();
    }
}
