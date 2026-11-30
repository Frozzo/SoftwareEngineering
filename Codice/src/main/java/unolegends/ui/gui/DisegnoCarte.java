package unolegends.ui.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.Locale;

/**
 * Disegna le carte (fronte e retro) con Java2D, senza immagini esterne.
 *
 * <p>Riceve solo ciò che il controller mette nel DTO: il <b>valore</b> come testo
 * ("7", "+2", "blocca turno", "cambia colore"...) e il <b>nome del colore</b>. Da qui
 * sceglie il simbolo da disegnare: è conoscenza di presentazione, non di regole (la GUI
 * non sa cosa fa una carta, sa solo come si disegna). Un valore che non conosce viene
 * scritto per esteso, quindi una carta nuova del model si vede comunque.</p>
 *
 * <p>Pure Fabrication (GRASP): raccoglie il codice di disegno, che non appartiene né
 * al pannello del tavolo né al DTO, e lo rende riusabile (mano, scarti, scelta della
 * carta pescata).</p>
 */
final class DisegnoCarte {
    /** Rapporto altezza/larghezza delle carte. */
    static final double PROPORZIONE = 1.5;

    private static final Color[] RUOTA = {Tema.ROSSO, Tema.GIALLO, Tema.VERDE, Tema.BLU};

    private DisegnoCarte() {
    }

    static RoundRectangle2D forma(double x, double y, double w, double h) {
        return new RoundRectangle2D.Double(x, y, w, h, w * 0.26, w * 0.26);
    }

    /** Ombra morbida sotto la carta: qualche rettangolo trasparente spostato in basso. */
    static void disegnaOmbra(Graphics2D g, double x, double y, double w, double h, double sollevamento) {
        double spostamento = 3 + sollevamento * 0.35;
        for (int i = 4; i >= 1; i--) {
            double e = i * 1.6;
            g.setColor(new Color(0, 0, 0, 22));
            g.fill(forma(x - e + 1, y - e + spostamento, w + 2 * e, h + 2 * e));
        }
    }

    // ------------------------------------------------------------------
    // Fronte
    // ------------------------------------------------------------------

    static void disegnaFronte(Graphics2D g, double x, double y, double w, double h, String valore, String colore) {
        Color base = Tema.coloreCarta(colore);
        boolean jolly = !Tema.isColoreDiGioco(colore);

        // Bordo bianco e area colorata con un leggero gradiente.
        g.setColor(new Color(0xFA, 0xFA, 0xF7));
        g.fill(forma(x, y, w, h));
        double m = w * 0.055;
        RoundRectangle2D interno = forma(x + m, y + m, w - 2 * m, h - 2 * m);
        g.setPaint(new GradientPaint((float) x, (float) y, Tema.schiarisci(base, 0.18f),
                (float) (x + w), (float) (y + h), Tema.scurisci(base, 0.22f)));
        g.fill(interno);

        // Motivo decorativo: due sottili fasce diagonali.
        Shape clipPrima = g.getClip();
        g.clip(interno);
        g.setColor(new Color(255, 255, 255, 22));
        Path2D fascia = new Path2D.Double();
        fascia.moveTo(x, y + h * 0.62);
        fascia.lineTo(x + w, y + h * 0.30);
        fascia.lineTo(x + w, y + h * 0.42);
        fascia.lineTo(x, y + h * 0.74);
        fascia.closePath();
        g.fill(fascia);
        g.setColor(new Color(255, 255, 255, 30));
        g.fill(new Ellipse2D.Double(x - w * 0.3, y - h * 0.35, w * 1.2, h * 0.6));
        g.setClip(clipPrima);

        // Medaglione centrale: bianco per le carte colorate, ruota dei colori per i jolly.
        double cx = x + w / 2;
        double cy = y + h / 2;
        double r = w * 0.36;
        if (jolly) {
            disegnaRuota(g, cx, cy, r, true);
            g.setColor(new Color(255, 255, 255, 230));
            g.setStroke(new BasicStroke((float) (w * 0.03)));
            g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        } else {
            g.setColor(new Color(255, 255, 255, 240));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
            g.setColor(Tema.conAlfa(base, 140));
            g.setStroke(new BasicStroke((float) (w * 0.02)));
            double ri = r * 0.86;
            g.draw(new Ellipse2D.Double(cx - ri, cy - ri, 2 * ri, 2 * ri));
        }

        Color inchiostro = jolly ? Color.WHITE : Tema.scurisci(base, 0.08f);
        Color contorno = jolly ? new Color(20, 20, 26) : Color.WHITE;
        disegnaSimbolo(g, valore, cx, cy, r * 1.25, inchiostro, contorno, !jolly);

        // Indici negli angoli (quello in basso capovolto, come una carta vera).
        double dimAngolo = w * 0.2;
        disegnaSimbolo(g, valore, x + w * 0.2, y + h * 0.14, dimAngolo, Color.WHITE, new Color(0, 0, 0, 120), false);
        AffineTransform prima = g.getTransform();
        g.rotate(Math.PI, x + w * 0.8, y + h * 0.86);
        disegnaSimbolo(g, valore, x + w * 0.8, y + h * 0.86, dimAngolo, Color.WHITE, new Color(0, 0, 0, 120), false);
        g.setTransform(prima);
    }

    /**
     * Simbolo di un valore centrato in (cx, cy), alto circa {@code dim}.
     *
     * @param suMedaglione true se il simbolo sta sul medaglione bianco (nessuna ruota da ridisegnare)
     */
    private static void disegnaSimbolo(Graphics2D g, String valore, double cx, double cy, double dim,
                                       Color inchiostro, Color contorno, boolean suMedaglione) {
        String v = valore == null ? "?" : valore.toLowerCase(Locale.ROOT).trim();
        switch (v) {
            case "blocca turno" -> disegnaDivieto(g, cx, cy, dim * 0.42, inchiostro, contorno);
            case "salta tutti" -> {
                disegnaDivieto(g, cx - dim * 0.16, cy, dim * 0.3, inchiostro, contorno);
                disegnaDivieto(g, cx + dim * 0.16, cy, dim * 0.3, inchiostro, contorno);
            }
            case "cambia giro" -> disegnaFrecceGiro(g, cx, cy, dim * 0.42, inchiostro, contorno);
            case "cambia colore" -> {
                if (!suMedaglione && dim < 40) {
                    disegnaRuota(g, cx, cy, dim * 0.36, false);
                }
            }
            case "roulette colore" -> disegnaRoulette(g, cx, cy, dim, inchiostro, contorno);
            case "scarta tutto" -> disegnaVentaglio(g, cx, cy, dim * 0.5, inchiostro, contorno);
            case "+4 cambio giro" -> {
                testoContornato(g, "+4", cx, cy - dim * 0.14, dim * 0.62, inchiostro, contorno);
                disegnaFrecceGiro(g, cx, cy + dim * 0.3, dim * 0.17, inchiostro, contorno);
            }
            default -> {
                String testo = v.length() <= 3 ? valore : abbrevia(valore);
                testoContornato(g, testo, cx, cy, dim * (testo.length() >= 3 ? 0.62 : 0.82), inchiostro, contorno);
            }
        }
    }

    private static String abbrevia(String valore) {
        String pulito = valore.trim().toUpperCase(Locale.ROOT);
        return pulito.length() <= 3 ? pulito : pulito.substring(0, 3);
    }

    /** Testo centrato, riempito e contornato, largo al massimo 1,25 volte l'altezza (simboli delle carte). */
    static void testoContornato(Graphics2D g, String testo, double cx, double cy, double altezza,
                                Color riempimento, Color contorno) {
        testoContornato(g, testo, cx, cy, altezza, altezza * 1.25, riempimento, contorno);
    }

    /** Testo centrato, riempito e contornato, ridotto se supera {@code massimaLarghezza}. */
    static void testoContornato(Graphics2D g, String testo, double cx, double cy, double altezza,
                                double massimaLarghezza, Color riempimento, Color contorno) {
        Font font = Tema.font(Font.BOLD, (float) Math.max(6, altezza));
        FontRenderContext frc = g.getFontRenderContext();
        GlyphVector glifi = font.createGlyphVector(frc, testo);
        Rectangle2D limiti = glifi.getVisualBounds();
        double scala = limiti.getWidth() > massimaLarghezza ? massimaLarghezza / limiti.getWidth() : 1.0;
        Shape sagoma = glifi.getOutline();
        AffineTransform t = new AffineTransform();
        t.translate(cx, cy);
        t.scale(scala, scala);
        t.translate(-limiti.getCenterX(), -limiti.getCenterY());
        sagoma = t.createTransformedShape(sagoma);
        if (contorno != null) {
            g.setColor(contorno);
            g.setStroke(new BasicStroke((float) Math.max(1.2, altezza * 0.09), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g.draw(sagoma);
        }
        g.setColor(riempimento);
        g.fill(sagoma);
    }

    private static void disegnaDivieto(Graphics2D g, double cx, double cy, double r, Color inchiostro, Color contorno) {
        Ellipse2D cerchio = new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r);
        Line2D barra = new Line2D.Double(cx - r * 0.7, cy + r * 0.7, cx + r * 0.7, cy - r * 0.7);
        float spessore = (float) (r * 0.3);
        g.setColor(contorno);
        g.setStroke(new BasicStroke(spessore + Math.max(1.5f, spessore * 0.35f), BasicStroke.CAP_ROUND,
                BasicStroke.JOIN_ROUND));
        g.draw(cerchio);
        g.draw(barra);
        g.setColor(inchiostro);
        g.setStroke(new BasicStroke(spessore, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(cerchio);
        g.draw(barra);
    }

    /** Due frecce curve che si inseguono: il simbolo del cambio di giro. */
    private static void disegnaFrecceGiro(Graphics2D g, double cx, double cy, double r, Color inchiostro,
                                          Color contorno) {
        for (int passata = 0; passata < 2; passata++) {
            float spessore = (float) (r * 0.26);
            g.setColor(passata == 0 ? contorno : inchiostro);
            g.setStroke(new BasicStroke(passata == 0 ? spessore + Math.max(1.5f, spessore * 0.4f) : spessore,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 2; i++) {
                double inizio = i * 180 + 20;
                g.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, inizio, 130, Arc2D.OPEN));
                double fine = Math.toRadians(inizio + 130);
                double px = cx + r * Math.cos(fine);
                double py = cy - r * Math.sin(fine);
                double tangente = fine + Math.PI / 2;
                double lunghezza = r * 0.45;
                Path2D punta = new Path2D.Double();
                punta.moveTo(px + lunghezza * Math.cos(tangente - 0.5), py - lunghezza * Math.sin(tangente - 0.5));
                punta.lineTo(px, py);
                punta.lineTo(px + lunghezza * Math.cos(tangente + 2.1), py - lunghezza * Math.sin(tangente + 2.1));
                g.draw(punta);
            }
        }
    }

    /** Tre carte a ventaglio: Scarta tutto. */
    private static void disegnaVentaglio(Graphics2D g, double cx, double cy, double r, Color inchiostro,
                                         Color contorno) {
        AffineTransform prima = g.getTransform();
        double w = r * 0.9;
        double h = w * 1.4;
        for (int i = -1; i <= 1; i++) {
            g.setTransform(prima);
            g.rotate(i * 0.38, cx, cy + h * 0.45);
            RoundRectangle2D carta = new RoundRectangle2D.Double(cx - w / 2, cy - h / 2, w, h, w * 0.3, w * 0.3);
            g.setColor(inchiostro);
            g.fill(carta);
            g.setColor(contorno);
            g.setStroke(new BasicStroke((float) Math.max(1.2, r * 0.1)));
            g.draw(carta);
        }
        g.setTransform(prima);
    }

    /** Ruota dei quattro colori; con {@code piena} riempie l'intero cerchio. */
    static void disegnaRuota(Graphics2D g, double cx, double cy, double r, boolean piena) {
        for (int i = 0; i < 4; i++) {
            g.setColor(RUOTA[i]);
            g.fill(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, 90 * i + 45, 90, Arc2D.PIE));
        }
        if (piena) {
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.3, cy - r * 0.3), (float) (r * 1.3),
                    new float[] {0f, 1f}, new Color[] {new Color(255, 255, 255, 70), new Color(0, 0, 0, 60)}));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        } else {
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke((float) Math.max(1, r * 0.15)));
            g.draw(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        }
    }

    /** Ruota con lancetta: la roulette dei colori. */
    private static void disegnaRoulette(Graphics2D g, double cx, double cy, double dim, Color inchiostro,
                                        Color contorno) {
        double r = dim * 0.36;
        if (dim < 40) {
            disegnaRuota(g, cx, cy, r, false);
        }
        g.setStroke(new BasicStroke((float) Math.max(1, r * 0.08)));
        g.setColor(new Color(255, 255, 255, 170));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            g.draw(new Line2D.Double(cx, cy, cx + r * 0.95 * Math.cos(a), cy + r * 0.95 * Math.sin(a)));
        }
        Path2D lancetta = new Path2D.Double();
        lancetta.moveTo(cx, cy - r * 1.05);
        lancetta.lineTo(cx - r * 0.22, cy);
        lancetta.lineTo(cx + r * 0.22, cy);
        lancetta.closePath();
        g.setColor(contorno);
        g.setStroke(new BasicStroke((float) Math.max(1.5, r * 0.12), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(lancetta);
        g.setColor(inchiostro);
        g.fill(lancetta);
        double mozzo = r * 0.2;
        g.fill(new Ellipse2D.Double(cx - mozzo, cy - mozzo, 2 * mozzo, 2 * mozzo));
    }

    // ------------------------------------------------------------------
    // Retro
    // ------------------------------------------------------------------

    static void disegnaRetro(Graphics2D g, double x, double y, double w, double h) {
        g.setColor(new Color(0xFA, 0xFA, 0xF7));
        g.fill(forma(x, y, w, h));
        double m = w * 0.055;
        RoundRectangle2D interno = forma(x + m, y + m, w - 2 * m, h - 2 * m);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x + w / 2, y + h / 2), (float) (h * 0.7),
                new float[] {0f, 1f}, new Color[] {new Color(0x3A, 0x1F, 0x6E), new Color(0x12, 0x0A, 0x26)}));
        g.fill(interno);

        // Cornice dorata interna.
        double c = w * 0.12;
        g.setColor(Tema.conAlfa(Tema.ORO, 170));
        g.setStroke(new BasicStroke((float) Math.max(1, w * 0.018)));
        g.draw(forma(x + c, y + c, w - 2 * c, h - 2 * c));

        // Anello dei quattro colori e scritta.
        double cx = x + w / 2;
        double cy = y + h / 2;
        double r = w * 0.32;
        g.setStroke(new BasicStroke((float) (w * 0.06), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 4; i++) {
            g.setColor(RUOTA[i]);
            g.draw(new Arc2D.Double(cx - r, cy - r, 2 * r, 2 * r, 90 * i + 50, 80, Arc2D.OPEN));
        }
        testoContornato(g, "UNO", cx, cy - h * 0.015, w * 0.24, w * 0.5, Color.WHITE, new Color(0x12, 0x0A, 0x26));
        if (w >= 40) {
            testoContornato(g, "LEGENDS", cx, cy + w * 0.2, w * 0.085, w * 0.5, Tema.ORO, null);
        }
    }
}
