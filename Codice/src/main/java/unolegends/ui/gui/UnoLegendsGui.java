package unolegends.ui.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import unolegends.controller.UnoLegendsGame;

/**
 * Punto di avvio dell'interfaccia grafica (Swing, inclusa nel JDK: nessuna libreria
 * esterna). È un'alternativa a {@code UnoLegendsCli}: stessa partita, stesso controller.
 *
 * <p>La finestra alterna due schermate: il setup ({@link PannelloSetup}) e il tavolo
 * ({@link PannelloTavolo}) con accanto la cronaca degli eventi. Come la CLI, la GUI
 * comunica solo con {@link UnoLegendsGame} e legge solo
 * {@link unolegends.controller.StatoPartitaDto}: non importa il model.</p>
 *
 * <p>Avvio, dalla cartella {@code Codice}:</p>
 * <pre>
 * javac -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
 * java -cp out unolegends.ui.gui.UnoLegendsGui
 * </pre>
 */
public final class UnoLegendsGui {
    private final JFrame finestra = new JFrame("UnoLegends");
    private PannelloTavolo tavolo;

    private UnoLegendsGui() {
        finestra.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        finestra.setMinimumSize(new Dimension(1100, 720));
        finestra.setSize(new Dimension(1360, 860));
        finestra.setLocationRelativeTo(null);
        finestra.getContentPane().setBackground(Tema.SFONDO);
        mostraSetup();
        finestra.setVisible(true);
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("sun.java2d.uiScale.enabled", "true");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
            // Resta il look and feel predefinito di Swing: la GUI funziona lo stesso.
        }
        SwingUtilities.invokeLater(UnoLegendsGui::new);
    }

    private void mostraSetup() {
        if (tavolo != null) {
            tavolo.chiudi();
            tavolo = null;
        }
        finestra.setContentPane(new PannelloSetup(this::mostraTavolo));
        finestra.revalidate();
        finestra.repaint();
    }

    private void mostraTavolo(UnoLegendsGame controller, boolean copertura) {
        JTextArea testo = new JTextArea();
        testo.setEditable(false);
        testo.setLineWrap(true);
        testo.setWrapStyleWord(true);
        testo.setFont(Tema.font(Font.PLAIN, 13f));
        testo.setForeground(Tema.TESTO);
        testo.setBackground(Tema.PANNELLO);
        testo.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 10));
        JScrollPane scorrimento = new JScrollPane(testo);
        scorrimento.setBorder(null);
        scorrimento.getViewport().setBackground(Tema.PANNELLO);

        JLabel titolo = new JLabel("CRONACA");
        titolo.setFont(Tema.font(Font.BOLD, 13f));
        titolo.setForeground(Tema.ORO);
        titolo.setBorder(BorderFactory.createEmptyBorder(16, 14, 8, 10));

        JPanel cronaca = new JPanel(new BorderLayout());
        cronaca.setBackground(Tema.PANNELLO);
        cronaca.setPreferredSize(new Dimension(290, 100));
        cronaca.setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, new Color(0x2A, 0x34, 0x40)));
        cronaca.add(titolo, BorderLayout.NORTH);
        cronaca.add(scorrimento, BorderLayout.CENTER);

        tavolo = new PannelloTavolo(controller, copertura, messaggio -> {
            testo.append((testo.getDocument().getLength() == 0 ? "" : "\n") + messaggio);
            testo.setCaretPosition(testo.getDocument().getLength());
        }, () -> SwingUtilities.invokeLater(this::mostraSetup));

        JPanel contenuto = new JPanel(new BorderLayout());
        contenuto.add(tavolo, BorderLayout.CENTER);
        contenuto.add(cronaca, BorderLayout.EAST);
        finestra.setContentPane(contenuto);
        finestra.revalidate();
        finestra.repaint();
    }
}
