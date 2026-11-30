package unolegends.ui.gui;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.Locale;

/**
 * Palette e caratteri dell'interfaccia grafica, raccolti in un unico punto.
 *
 * <p>Le classi della GUI non scrivono colori "a mano": li chiedono qui, così lo stile
 * si cambia in un solo posto. Il colore di una carta arriva dal controller come nome
 * ("Rosso", "Verde"...) e viene tradotto in un {@link Color} da {@link #coloreCarta(String)}:
 * la GUI non conosce l'enum {@code Colore} del model.</p>
 */
final class Tema {
    static final Color ROSSO = new Color(0xE5, 0x39, 0x35);
    static final Color VERDE = new Color(0x2E, 0x9E, 0x4F);
    static final Color BLU = new Color(0x1E, 0x7B, 0xE0);
    static final Color GIALLO = new Color(0xF6, 0xC2, 0x1C);
    static final Color NERO = new Color(0x23, 0x23, 0x2B);

    static final Color FELTRO_CHIARO = new Color(0x1F, 0x8A, 0x4C);
    static final Color FELTRO_SCURO = new Color(0x0B, 0x3D, 0x22);
    static final Color SFONDO = new Color(0x0E, 0x14, 0x1C);
    static final Color LEGNO_CHIARO = new Color(0x8B, 0x5A, 0x2B);
    static final Color LEGNO_SCURO = new Color(0x4A, 0x2C, 0x12);
    static final Color ORO = new Color(0xF2, 0xC9, 0x4C);
    static final Color TESTO = new Color(0xF4, 0xF6, 0xF8);
    static final Color TESTO_SECONDARIO = new Color(0xB8, 0xC4, 0xCE);
    static final Color PANNELLO = new Color(0x15, 0x1C, 0x26);
    static final Color ACCENTO = new Color(0xFF, 0x7A, 0x2F);
    static final Color GHIACCIO = new Color(0x8F, 0xD8, 0xFF);

    private static final String FAMIGLIA = scegliFamiglia();

    private Tema() {
    }

    /** "Segoe UI" su Windows, altrimenti il sans-serif di sistema. */
    private static String scegliFamiglia() {
        String[] disponibili = GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames();
        for (String preferita : new String[] {"Segoe UI", "Helvetica Neue", "Arial"}) {
            if (Arrays.asList(disponibili).contains(preferita)) {
                return preferita;
            }
        }
        return Font.SANS_SERIF;
    }

    static Font font(int stile, float dimensione) {
        return new Font(FAMIGLIA, stile, 12).deriveFont(dimensione);
    }

    /** Colore di una carta a partire dal nome inviato dal controller; grigio se sconosciuto. */
    static Color coloreCarta(String nome) {
        if (nome == null) {
            return Color.GRAY;
        }
        return switch (nome.toLowerCase(Locale.ROOT)) {
            case "rosso" -> ROSSO;
            case "verde" -> VERDE;
            case "blu" -> BLU;
            case "giallo" -> GIALLO;
            case "nero" -> NERO;
            default -> Color.GRAY;
        };
    }

    /** true se il nome è uno dei quattro colori giocabili (non il nero dei jolly). */
    static boolean isColoreDiGioco(String nome) {
        if (nome == null) {
            return false;
        }
        String n = nome.toLowerCase(Locale.ROOT);
        return n.equals("rosso") || n.equals("verde") || n.equals("blu") || n.equals("giallo");
    }

    /** Colore stabile per l'avatar di un giocatore, ricavato dal nome. */
    static Color coloreAvatar(String nome) {
        Color[] tavolozza = {
            new Color(0x7E, 0x57, 0xC2), new Color(0x26, 0xA6, 0x9A), new Color(0xEF, 0x6C, 0x00),
            new Color(0xD8, 0x1B, 0x60), new Color(0x3F, 0x51, 0xB5), new Color(0x6D, 0x8B, 0x2F)
        };
        return tavolozza[Math.floorMod(nome.hashCode(), tavolozza.length)];
    }

    static Color conAlfa(Color colore, int alfa) {
        return new Color(colore.getRed(), colore.getGreen(), colore.getBlue(), Math.max(0, Math.min(255, alfa)));
    }

    static Color schiarisci(Color colore, float quanto) {
        int r = (int) (colore.getRed() + (255 - colore.getRed()) * quanto);
        int g = (int) (colore.getGreen() + (255 - colore.getGreen()) * quanto);
        int b = (int) (colore.getBlue() + (255 - colore.getBlue()) * quanto);
        return new Color(r, g, b, colore.getAlpha());
    }

    static Color scurisci(Color colore, float quanto) {
        return new Color((int) (colore.getRed() * (1 - quanto)), (int) (colore.getGreen() * (1 - quanto)),
                (int) (colore.getBlue() * (1 - quanto)), colore.getAlpha());
    }

    /** Toglie i codici ANSI che il controller usa per la CLI (messaggi e opzioni). */
    static String senzaAnsi(String testo) {
        return testo == null ? null : testo.replaceAll("\u001B\\[[0-9;]*m", "");
    }
}
