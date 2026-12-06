package unolegends.model;

import java.util.ArrayList;
import java.util.List;

import unolegends.model.effetti.EffettoComposito;
import unolegends.model.effetti.EffettoBloccaTurno;
import unolegends.model.effetti.EffettoCambiaColore;
import unolegends.model.effetti.EffettoCambioGiro;
import unolegends.model.effetti.EffettoPescataCarte;

/**
 * Concrete singleton factory per il mazzo standard.
 */
public class StandardMazzoFactory implements MazzoFactory {
    private static StandardMazzoFactory instance;

    protected StandardMazzoFactory() {
    }

    public static synchronized StandardMazzoFactory getInstance() {
        if (instance == null) {
            instance = new StandardMazzoFactory();
        }
        return instance;
    }

    
    public Mazzo creaMazzo() {
        List<Carta> carte = new ArrayList<>();

        for (Colore colore : List.of(Colore.ROSSO, Colore.GIALLO, Colore.VERDE, Colore.BLU)) {
            for (int numero = 0; numero <= 9; numero++) {
                ValoreCarta numeroEnum = ValoreCarta.fromInt(numero);
                carte.add(new Carta(colore, numeroEnum));
                if (numero != 0) {
                    carte.add(new Carta(colore, numeroEnum));
                }
            }

            for (int copia = 0; copia < 2; copia++) {
                carte.add(new Carta(
                        colore,
                        ValoreCarta.PIU_DUE,
                        new EffettoPescataCarte(2, OriginePesca.PIU_DUE)));
                carte.add(new Carta(
                        colore,
                        ValoreCarta.BLOCCA_TURNO,
                        new EffettoBloccaTurno()));
                carte.add(new Carta(
                        colore,
                        ValoreCarta.CAMBIA_GIRO,
                        new EffettoCambioGiro()));
            }
        }

        for (int i = 0; i < 4; i++) {
            carte.add(new Carta(
                    Colore.NERO,
                    ValoreCarta.CAMBIA_COLORE,
                    new EffettoCambiaColore()));
            carte.add(new Carta(
                    Colore.NERO,
                    ValoreCarta.PIU_QUATTRO,
                    new EffettoComposito(List.of(
                        new EffettoCambiaColore(),
                        new EffettoPescataCarte(4, OriginePesca.PIU_QUATTRO)))));
        }

        Mazzo mazzo = new Mazzo(carte);
        mazzo.mischia();
        return mazzo;
    }
}