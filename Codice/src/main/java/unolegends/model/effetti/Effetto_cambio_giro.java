package unolegends.model.effetti;

import unolegends.model.Partita;

public class Effetto_cambio_giro implements Ieffetto {

    public void attivaEffetto(Partita partita) {
        partita.cambioGiro();
    }
    
}
