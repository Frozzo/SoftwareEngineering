package unolegends.ui.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;

/**
 * Piccola "libreria" di componenti Swing con lo stile del gioco (pulsanti arrotondati,
 * interruttori, campi di testo scuri). Usata dalla schermata di setup; il tavolo invece
 * disegna i suoi pulsanti direttamente su {@code Graphics2D}.
 */
final class Componenti {
    private Componenti() {
    }

    static void attivaAntialiasing(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    static JLabel etichetta(String testo, float dimensione, int stile, Color colore) {
        JLabel etichetta = new JLabel(testo);
        etichetta.setFont(Tema.font(stile, dimensione));
        etichetta.setForeground(colore);
        return etichetta;
    }

    /** Pulsante pieno, arrotondato, con gradiente e stato "hover". */
    static JButton pulsante(String testo, Color colore) {
        JButton pulsante = new JButton(testo) {
            @Override
            protected void paintComponent(Graphics grafica) {
                disegnaPillola((Graphics2D) grafica.create(), this, colore, true);
            }
        };
        prepara(pulsante, 16f);
        return pulsante;
    }

    /** Pulsante a due stati (scelta della modalità, numero di giocatori). */
    static JToggleButton scelta(String testo) {
        JToggleButton pulsante = new JToggleButton(testo) {
            @Override
            protected void paintComponent(Graphics grafica) {
                disegnaPillola((Graphics2D) grafica.create(), this, Tema.ACCENTO, isSelected());
            }
        };
        prepara(pulsante, 15f);
        return pulsante;
    }

    private static void prepara(AbstractButton pulsante, float dimensioneFont) {
        pulsante.setFont(Tema.font(Font.BOLD, dimensioneFont));
        pulsante.setForeground(Color.WHITE);
        pulsante.setContentAreaFilled(false);
        pulsante.setBorderPainted(false);
        pulsante.setFocusPainted(false);
        pulsante.setOpaque(false);
        pulsante.setRolloverEnabled(true);
        pulsante.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        pulsante.setBorder(BorderFactory.createEmptyBorder(10, 22, 10, 22));
    }

    private static void disegnaPillola(Graphics2D g, AbstractButton b, Color colore, boolean pieno) {
        attivaAntialiasing(g);
        int w = b.getWidth();
        int h = b.getHeight();
        boolean sopra = b.getModel().isRollover();
        boolean premuto = b.getModel().isPressed();
        boolean abilitato = b.isEnabled();
        RoundRectangle2D forma = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, h, h);
        if (pieno) {
            Color base = !abilitato ? new Color(0x55, 0x5B, 0x63) : premuto ? Tema.scurisci(colore, 0.15f)
                    : sopra ? Tema.schiarisci(colore, 0.12f) : colore;
            g.setPaint(new GradientPaint(0, 0, Tema.schiarisci(base, 0.15f), 0, h, Tema.scurisci(base, 0.12f)));
            g.fill(forma);
        } else {
            g.setColor(sopra ? new Color(255, 255, 255, 30) : new Color(255, 255, 255, 14));
            g.fill(forma);
            g.setColor(new Color(255, 255, 255, sopra ? 120 : 70));
            g.setStroke(new BasicStroke(1.5f));
            g.draw(forma);
        }
        g.setFont(b.getFont());
        FontMetrics fm = g.getFontMetrics();
        String testo = b.getText();
        g.setColor(abilitato ? Color.WHITE : new Color(0xC0, 0xC0, 0xC0));
        g.drawString(testo, (w - fm.stringWidth(testo)) / 2, (h - fm.getHeight()) / 2 + fm.getAscent());
        g.dispose();
    }

    /** Casella di scelta disegnata come un interruttore (sì/no). */
    static JCheckBox interruttore(String testo) {
        JCheckBox casella = new JCheckBox(testo);
        casella.setOpaque(false);
        casella.setForeground(Tema.TESTO);
        casella.setFont(Tema.font(Font.BOLD, 15f));
        casella.setFocusPainted(false);
        casella.setIconTextGap(12);
        casella.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        casella.setIcon(new IconaInterruttore(false));
        casella.setSelectedIcon(new IconaInterruttore(true));
        casella.setDisabledIcon(new IconaInterruttore(false));
        casella.setDisabledSelectedIcon(new IconaInterruttore(true));
        return casella;
    }

    private record IconaInterruttore(boolean acceso) implements Icon {
        @Override
        public void paintIcon(Component c, Graphics grafica, int x, int y) {
            Graphics2D g = (Graphics2D) grafica.create();
            attivaAntialiasing(g);
            float alfa = c.isEnabled() ? 1f : 0.45f;
            Color sfondo = acceso ? Tema.ACCENTO : new Color(0x4A, 0x52, 0x5C);
            g.setColor(Tema.conAlfa(sfondo, (int) (255 * alfa)));
            g.fill(new RoundRectangle2D.Double(x, y + 2, 44, 22, 22, 22));
            g.setColor(Tema.conAlfa(Color.WHITE, (int) (255 * alfa)));
            g.fill(new Ellipse2D.Double(acceso ? x + 24 : x + 3, y + 5, 16, 16));
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return 44;
        }

        @Override
        public int getIconHeight() {
            return 26;
        }
    }

    static JTextField campoTesto(String testo) {
        JTextField campo = new JTextField(testo);
        campo.setFont(Tema.font(Font.PLAIN, 15f));
        campo.setForeground(Tema.TESTO);
        campo.setCaretColor(Tema.TESTO);
        campo.setBackground(new Color(0x22, 0x2B, 0x37));
        campo.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0x3A, 0x46, 0x55), 1, true),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));
        campo.setPreferredSize(new Dimension(200, 36));
        return campo;
    }
}
