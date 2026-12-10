package unolegends.model;

import java.util.ArrayList;
import java.util.List;

import unolegends.model.effetti.EffettoComposito;
import unolegends.model.effetti.EffettoBloccaTurno;
import unolegends.model.effetti.EffettoCambiaColore;
import unolegends.model.effetti.EffettoCambioGiro;
import unolegends.model.effetti.EffettoPescataCarte;

/**
 * Concrete Factory del mazzo standard: 108 carte.
 */
public class StandardMazzoFactory implements MazzoFactory {

    private static final int COPIE_DELLO_ZERO = 1;
    private static final int COPIE_PER_NUMERO = 2;
    private static final int BLOCCA_TURNO_PER_COLORE = 2;
    private static final int CAMBIA_GIRO_PER_COLORE = 2;
    private static final int PIU_DUE_PER_COLORE = 2;

    private static final int JOLLY_CAMBIA_COLORE = 4;
    private static final int JOLLY_PIU_QUATTRO = 4;

    @Override
    public Mazzo creaMazzo() {
        List<Carta> carte = new ArrayList<>();

        for (Colore colore : List.of(Colore.ROSSO, Colore.GIALLO, Colore.VERDE, Colore.BLU)) {
            for (int numero = 0; numero <= 9; numero++) {
                int copie = (numero == 0) ? COPIE_DELLO_ZERO : COPIE_PER_NUMERO;
                for (int i = 0; i < copie; i++) {
                    carte.add(new Carta(colore, ValoreCarta.fromInt(numero)));
                }
            }
            for (int i = 0; i < BLOCCA_TURNO_PER_COLORE; i++) {
                carte.add(new Carta(colore, ValoreCarta.BLOCCA_TURNO, new EffettoBloccaTurno()));
            }
            for (int i = 0; i < CAMBIA_GIRO_PER_COLORE; i++) {
                carte.add(new Carta(colore, ValoreCarta.CAMBIA_GIRO, new EffettoCambioGiro()));
            }
            for (int i = 0; i < PIU_DUE_PER_COLORE; i++) {
                carte.add(new Carta(colore, ValoreCarta.PIU_DUE, new EffettoPescataCarte(2, OriginePesca.PIU_DUE)));
            }
        }

        for (int i = 0; i < JOLLY_CAMBIA_COLORE; i++) {
            carte.add(new Carta(Colore.NERO, ValoreCarta.CAMBIA_COLORE, new EffettoCambiaColore()));
        }
        for (int i = 0; i < JOLLY_PIU_QUATTRO; i++) {
            carte.add(new Carta(Colore.NERO, ValoreCarta.PIU_QUATTRO, new EffettoComposito(List.of(
                    new EffettoCambiaColore(),
                    new EffettoPescataCarte(4, OriginePesca.PIU_QUATTRO)))));
        }

        Mazzo mazzo = new Mazzo(carte);
        mazzo.mischia();
        return mazzo;
    }
}
