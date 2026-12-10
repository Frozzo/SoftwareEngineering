package unolegends.model;

import java.util.ArrayList;
import java.util.List;

import unolegends.model.effetti.EffettoComposito;
import unolegends.model.effetti.EffettoPassaMani;
import unolegends.model.effetti.EffettoRoulette;
import unolegends.model.effetti.EffettoScambiaMano;
import unolegends.model.effetti.EffettoScartaColore;
import unolegends.model.effetti.EffettoTurnoExtra;
import unolegends.model.effetti.EffettoBloccaTurno;
import unolegends.model.effetti.EffettoCambiaColore;
import unolegends.model.effetti.EffettoCambioGiro;
import unolegends.model.effetti.EffettoPescataCarte;


public class NoMercyMazzoFactory implements MazzoFactory {

    private static final int COPIE_PER_NUMERO = 2;
    private static final int BLOCCA_TURNO_PER_COLORE = 3;
    private static final int CAMBIA_GIRO_PER_COLORE = 3;
    private static final int PIU_DUE_PER_COLORE = 3;
    private static final int PIU_QUATTRO_PER_COLORE = 2;
    private static final int SCARTA_TUTTO_PER_COLORE = 3;
    private static final int SALTA_TUTTI_PER_COLORE = 2;

    private static final int JOLLY_CAMBIO_GIRO_PIU_QUATTRO = 8;
    private static final int JOLLY_ROULETTE = 8;
    private static final int JOLLY_PIU_SEI = 4;
    private static final int JOLLY_PIU_DIECI = 4;

    @Override
    public Mazzo creaMazzo() {
        List<Carta> carte = new ArrayList<>();

        for (Colore colore : List.of(Colore.ROSSO, Colore.GIALLO, Colore.VERDE, Colore.BLU)) {
            for (int numero = 0; numero <= 9; numero++) {
                for (int i = 0; i < COPIE_PER_NUMERO; i++) {
                    carte.add(creaCartaNumero(colore, ValoreCarta.fromInt(numero)));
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
            for (int i = 0; i < PIU_QUATTRO_PER_COLORE; i++) {
                carte.add(new Carta(colore, ValoreCarta.PIU_QUATTRO, new EffettoPescataCarte(4, OriginePesca.PIU_QUATTRO)));
            }
            for (int i = 0; i < SCARTA_TUTTO_PER_COLORE; i++) {
                carte.add(new Carta(colore, ValoreCarta.SCARTA_TUTTO, new EffettoScartaColore()));
            }
            for (int i = 0; i < SALTA_TUTTI_PER_COLORE; i++) {
                carte.add(new Carta(colore, ValoreCarta.SALTA_TUTTI, new EffettoTurnoExtra()));
            }
        }

        // +4 cambio giro: prima il colore, poi il cambio di senso, poi pesca il
        // successivo nel NUOVO senso. Con 2 giocatori il cambio giro vale come
        // blocco, quindi il turno torna a chi ha giocato.
        for (int i = 0; i < JOLLY_CAMBIO_GIRO_PIU_QUATTRO; i++) {
            carte.add(new Carta(Colore.NERO, ValoreCarta.CAMBIO_GIRO_PIU_QUATTRO, new EffettoComposito(List.of(
                    new EffettoCambiaColore(),
                    new EffettoCambioGiro(),
                    new EffettoPescataCarte(4, OriginePesca.PIU_QUATTRO)))));
        }
        for (int i = 0; i < JOLLY_ROULETTE; i++) {
            carte.add(new Carta(Colore.NERO, ValoreCarta.ROULETTE, new EffettoRoulette()));
        }
        for (int i = 0; i < JOLLY_PIU_SEI; i++) {
            carte.add(new Carta(Colore.NERO, ValoreCarta.PIU_SEI, new EffettoComposito(List.of(
                    new EffettoCambiaColore(),
                    new EffettoPescataCarte(6, OriginePesca.PIU_SEI)))));
        }
        for (int i = 0; i < JOLLY_PIU_DIECI; i++) {
            carte.add(new Carta(Colore.NERO, ValoreCarta.PIU_DIECI, new EffettoComposito(List.of(
                    new EffettoCambiaColore(),
                    new EffettoPescataCarte(10, OriginePesca.PIU_DIECI)))));
        }

        Mazzo mazzo = new Mazzo(carte);
        mazzo.mischia();
        return mazzo;
    }

    /** Lo 0 e il 7 hanno un effetto in No Mercy; gli altri numeri no (Null Object). */
    private static Carta creaCartaNumero(Colore colore, ValoreCarta valore) {
        return switch (valore) {
            case ZERO -> new Carta(colore, valore, new EffettoPassaMani());
            case SETTE -> new Carta(colore, valore, new EffettoScambiaMano());
            default -> new Carta(colore, valore);
        };
    }
}
