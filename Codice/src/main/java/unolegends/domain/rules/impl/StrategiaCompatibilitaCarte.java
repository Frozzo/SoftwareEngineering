package unolegends.domain.rules.impl;

import unolegends.domain.rules.IStrategiaCompatibilitaCarte;
import unolegends.model.Carta;
import unolegends.model.Colore;

/**
 * Strategia standard per verificare la compatibilità delle carte.
 */
public final class StrategiaCompatibilitaCarte implements IStrategiaCompatibilitaCarte {


    public StrategiaCompatibilitaCarte() {
    }
    @Override
    public boolean puoGiocare(Carta cartaGiocata, Carta cartaInCima, Colore coloreAttivo) {
        if (cartaGiocata.getColore() == Colore.NERO) {
            return true;
        }
        return cartaGiocata.getColore() == coloreAttivo
                || cartaGiocata.getValoreCarta() == cartaInCima.getValoreCarta();
    }
}
