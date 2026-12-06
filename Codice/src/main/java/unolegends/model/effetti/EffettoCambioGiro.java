package unolegends.model.effetti;

import unolegends.model.Partita;

public class EffettoCambioGiro implements IEffetto {

    public void attivaEffetto(Partita partita) {
        partita.cambioGiro();
    }
    
}
