package unolegends.ui.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import unolegends.controller.ImpostazioniPartita;
import unolegends.controller.UnoLegendsGame;

/**
 * Schermata di setup della GUI: modalità, opzioni, giocatori e Legend.
 *
 * <p>Come il menu della CLI non conosce le regole: modalità, opzioni e Legend li elenca
 * {@link ImpostazioniPartita}, e la validità delle scelte la verifica il model tramite
 * {@link ImpostazioniPartita#verificaImpostazioni(String, Set, List, List)}. La verifica è
 * fatta a ogni modifica, così l'errore compare subito e il pulsante di avvio si
 * abilita solo quando le scelte sono valide.</p>
 */
final class PannelloSetup extends JPanel {
    private static final int LARGHEZZA_CONTENUTO = 760;

    private final BiConsumer<UnoLegendsGame, Boolean> avvio;
    private final ButtonGroup gruppoModalita = new ButtonGroup();
    private final Map<String, JToggleButton> pulsantiModalita = new LinkedHashMap<>();
    private final Map<String, JCheckBox> caselleOpzioni = new LinkedHashMap<>();
    private final List<JTextField> campiNome = new ArrayList<>();
    private final List<JComboBox<String>> tendineLegend = new ArrayList<>();
    private final List<JLabel> descrizioniLegend = new ArrayList<>();
    private final JPanel pannelloOpzioni = trasparente(new JPanel());
    private final JPanel pannelloGiocatori = trasparente(new JPanel());
    private final JCheckBox copertura = Componenti.interruttore("Copri la mano al cambio di turno (hotseat)");
    private final JLabel errore = Componenti.etichetta(" ", 14f, Font.BOLD, new Color(0xFF, 0x8A, 0x80));
    private final JButton inizia = Componenti.pulsante("Inizia la partita", Tema.ACCENTO);
    private int numeroGiocatori = 4;

    PannelloSetup(BiConsumer<UnoLegendsGame, Boolean> avvio) {
        this.avvio = avvio;
        setLayout(new BorderLayout());

        JPanel contenuto = trasparente(new JPanel());
        contenuto.setLayout(new BoxLayout(contenuto, BoxLayout.Y_AXIS));
        contenuto.setBorder(BorderFactory.createEmptyBorder(10, 30, 30, 30));

        contenuto.add(centrato(new Logo()));
        contenuto.add(Box.createVerticalStrut(6));

        Riquadro riquadro = new Riquadro();
        riquadro.setLayout(new BoxLayout(riquadro, BoxLayout.Y_AXIS));
        riquadro.setBorder(BorderFactory.createEmptyBorder(24, 34, 28, 34));

        riquadro.add(titoloSezione("Modalità"));
        JPanel rigaModalita = riga();
        for (String modalita : ImpostazioniPartita.getModalitaDisponibili()) {
            JToggleButton pulsante = Componenti.scelta(modalita);
            gruppoModalita.add(pulsante);
            pulsantiModalita.put(modalita, pulsante);
            pulsante.addActionListener(e -> aggiornaOpzioni());
            rigaModalita.add(pulsante);
        }
        pulsantiModalita.values().iterator().next().setSelected(true);
        riquadro.add(rigaModalita);

        riquadro.add(Box.createVerticalStrut(16));
        riquadro.add(titoloSezione("Opzioni"));
        pannelloOpzioni.setLayout(new BoxLayout(pannelloOpzioni, BoxLayout.Y_AXIS));
        pannelloOpzioni.setAlignmentX(Component.LEFT_ALIGNMENT);
        riquadro.add(pannelloOpzioni);

        riquadro.add(Box.createVerticalStrut(16));
        riquadro.add(titoloSezione("Giocatori"));
        JPanel rigaNumero = riga();
        ButtonGroup gruppoNumero = new ButtonGroup();
        for (int n = ImpostazioniPartita.getMinimoGiocatori(); n <= ImpostazioniPartita.getMassimoGiocatori(); n++) {
            int scelto = n;
            JToggleButton pulsante = Componenti.scelta(String.valueOf(n));
            pulsante.setPreferredSize(new Dimension(58, 42));
            pulsante.setSelected(n == numeroGiocatori);
            pulsante.addActionListener(e -> {
                numeroGiocatori = scelto;
                aggiornaGiocatori();
            });
            gruppoNumero.add(pulsante);
            rigaNumero.add(pulsante);
        }
        riquadro.add(rigaNumero);
        riquadro.add(Box.createVerticalStrut(8));

        List<String> legend = ImpostazioniPartita.getLegendDisponibili();
        for (int i = 0; i < ImpostazioniPartita.getMassimoGiocatori(); i++) {
            JTextField campo = Componenti.campoTesto("Giocatore" + (i + 1));
            campo.getDocument().addDocumentListener(new AlCambio(this::verifica));
            campiNome.add(campo);
            JComboBox<String> tendina = new JComboBox<>(legend.toArray(new String[0]));
            tendina.setFont(Tema.font(Font.PLAIN, 14f));
            tendina.setPreferredSize(new Dimension(190, 36));
            tendina.setSelectedIndex(i % legend.size());
            JLabel descrizione = Componenti.etichetta("", 12.5f, Font.PLAIN, Tema.TESTO_SECONDARIO);
            tendina.addActionListener(e -> {
                aggiornaDescrizione(tendina, descrizione);
                verifica();
            });
            aggiornaDescrizione(tendina, descrizione);
            tendineLegend.add(tendina);
            descrizioniLegend.add(descrizione);
        }
        pannelloGiocatori.setLayout(new GridBagLayout());
        pannelloGiocatori.setAlignmentX(Component.LEFT_ALIGNMENT);
        riquadro.add(pannelloGiocatori);

        riquadro.add(Box.createVerticalStrut(16));
        copertura.setSelected(true);
        copertura.setAlignmentX(Component.LEFT_ALIGNMENT);
        riquadro.add(copertura);
        riquadro.add(descrizione("Prima di ogni turno compare una schermata \"Tocca a ...\": chi deve giocare "
                + "prende il dispositivo e solo allora vede le sue carte."));

        riquadro.add(Box.createVerticalStrut(18));
        errore.setAlignmentX(Component.LEFT_ALIGNMENT);
        riquadro.add(errore);
        riquadro.add(Box.createVerticalStrut(8));
        JPanel rigaAvvio = riga();
        inizia.setPreferredSize(new Dimension(260, 52));
        inizia.setFont(Tema.font(Font.BOLD, 19f));
        inizia.addActionListener(e -> avvia());
        rigaAvvio.add(inizia);
        riquadro.add(rigaAvvio);

        contenuto.add(centrato(riquadro));

        JScrollPane scorrimento = new JScrollPane(contenuto);
        scorrimento.setOpaque(false);
        scorrimento.getViewport().setOpaque(false);
        scorrimento.setBorder(null);
        scorrimento.getVerticalScrollBar().setUnitIncrement(18);
        add(scorrimento, BorderLayout.CENTER);

        aggiornaOpzioni();
    }

    // ------------------------------------------------------------------
    // Aggiornamento del modulo
    // ------------------------------------------------------------------

    private String modalitaScelta() {
        return pulsantiModalita.entrySet().stream()
                .filter(e -> e.getValue().isSelected())
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
    }

    private Set<String> opzioniScelte() {
        Set<String> scelte = new HashSet<>();
        caselleOpzioni.forEach((nome, casella) -> {
            if (casella.isSelected()) {
                scelte.add(nome);
            }
        });
        return scelte;
    }

    /** Le opzioni dipendono dalla modalità (in No Mercy lo stacking è obbligatorio e non compare). */
    private void aggiornaOpzioni() {
        Set<String> primaAttive = opzioniScelte();
        caselleOpzioni.clear();
        pannelloOpzioni.removeAll();
        for (String opzione : ImpostazioniPartita.getOpzioniConfigurabili(modalitaScelta())) {
            JCheckBox casella = Componenti.interruttore(opzione);
            casella.setSelected(primaAttive.contains(opzione));
            casella.setAlignmentX(Component.LEFT_ALIGNMENT);
            casella.addActionListener(e -> aggiornaGiocatori());
            caselleOpzioni.put(opzione, casella);
            pannelloOpzioni.add(casella);
            pannelloOpzioni.add(descrizione(maiuscola(ImpostazioniPartita.descriviOpzione(opzione)) + "."));
            pannelloOpzioni.add(Box.createVerticalStrut(6));
        }
        aggiornaGiocatori();
    }

    /** Una riga per giocatore: numero, nome e, se si gioca con i Legend, il Legend scelto. */
    private void aggiornaGiocatori() {
        boolean conLegend = ImpostazioniPartita.richiedeLegend(opzioniScelte());
        pannelloGiocatori.removeAll();
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 0, 4, 12);
        c.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < numeroGiocatori; i++) {
            c.gridy = i * 2;
            c.gridx = 0;
            c.gridheight = 1;
            pannelloGiocatori.add(new Gettone(i + 1), c);
            c.gridx = 1;
            pannelloGiocatori.add(campiNome.get(i), c);
            if (conLegend) {
                c.gridx = 2;
                pannelloGiocatori.add(tendineLegend.get(i), c);
                c.gridy = i * 2 + 1;
                c.gridx = 1;
                c.gridwidth = 2;
                c.insets = new Insets(0, 4, 8, 12);
                JLabel descrizione = descrizioniLegend.get(i);
                pannelloGiocatori.add(descrizione, c);
                c.gridwidth = 1;
                c.insets = new Insets(4, 0, 4, 12);
            }
        }
        // Colonna vuota che prende lo spazio in più: le righe restano allineate a sinistra.
        GridBagConstraints riempitivo = new GridBagConstraints();
        riempitivo.gridx = 3;
        riempitivo.gridy = 0;
        riempitivo.weightx = 1;
        pannelloGiocatori.add(Box.createHorizontalGlue(), riempitivo);
        pannelloGiocatori.revalidate();
        pannelloGiocatori.repaint();
        pannelloOpzioni.revalidate();
        pannelloOpzioni.repaint();
        verifica();
    }

    private static void aggiornaDescrizione(JComboBox<String> tendina, JLabel etichetta) {
        String legend = (String) tendina.getSelectedItem();
        etichetta.setText(html(maiuscola(ImpostazioniPartita.descriviLegend(legend)) + ".", 470));
    }

    private List<String> nomi() {
        List<String> nomi = new ArrayList<>();
        for (int i = 0; i < numeroGiocatori; i++) {
            String nome = campiNome.get(i).getText().trim();
            nomi.add(nome.isEmpty() ? "Giocatore" + (i + 1) : nome);
        }
        return nomi;
    }

    private List<String> legendScelti() {
        if (!ImpostazioniPartita.richiedeLegend(opzioniScelte())) {
            return List.of();
        }
        List<String> scelti = new ArrayList<>();
        for (int i = 0; i < numeroGiocatori; i++) {
            scelti.add((String) tendineLegend.get(i).getSelectedItem());
        }
        return scelti;
    }

    /** Chiede al controller se le scelte sono valide e mostra la sua frase d'errore. */
    private void verifica() {
        String messaggio = ImpostazioniPartita.verificaImpostazioni(modalitaScelta(), opzioniScelte(), nomi(),
                legendScelti());
        errore.setText(messaggio == null ? " " : messaggio);
        inizia.setEnabled(messaggio == null);
    }

    private void avvia() {
        verifica();
        if (!inizia.isEnabled()) {
            return;
        }
        UnoLegendsGame controller = ImpostazioniPartita.avviaPartita(modalitaScelta(), opzioniScelte(), nomi(),
                legendScelti());
        avvio.accept(controller, copertura.isSelected());
    }

    // ------------------------------------------------------------------
    // Piccoli aiuti di impaginazione
    // ------------------------------------------------------------------

    private static <T extends JComponent> T trasparente(T componente) {
        componente.setOpaque(false);
        return componente;
    }

    private static JPanel riga() {
        JPanel riga = trasparente(new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4)));
        riga.setAlignmentX(Component.LEFT_ALIGNMENT);
        return riga;
    }

    private static JPanel centrato(JComponent componente) {
        JPanel contenitore = trasparente(new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0)));
        contenitore.add(componente);
        return contenitore;
    }

    private static JLabel titoloSezione(String testo) {
        JLabel etichetta = Componenti.etichetta(testo.toUpperCase(), 13f, Font.BOLD, Tema.ORO);
        etichetta.setBorder(BorderFactory.createEmptyBorder(0, 2, 6, 0));
        etichetta.setAlignmentX(Component.LEFT_ALIGNMENT);
        return etichetta;
    }

    private static JLabel descrizione(String testo) {
        JLabel etichetta = Componenti.etichetta(html(testo, 450), 13f, Font.PLAIN, Tema.TESTO_SECONDARIO);
        etichetta.setBorder(BorderFactory.createEmptyBorder(2, 58, 2, 0));
        etichetta.setAlignmentX(Component.LEFT_ALIGNMENT);
        return etichetta;
    }

    private static String html(String testo, int larghezza) {
        String sicuro = testo.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<html><body style='width:" + larghezza + "px'>" + sicuro + "</body></html>";
    }

    private static String maiuscola(String testo) {
        return testo.isEmpty() ? testo : Character.toUpperCase(testo.charAt(0)) + testo.substring(1);
    }

    // ------------------------------------------------------------------
    // Sfondo e decorazioni
    // ------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics grafica) {
        Graphics2D g = (Graphics2D) grafica.create();
        Componenti.attivaAntialiasing(g);
        int w = getWidth();
        int h = getHeight();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h * 0.35), Math.max(w, h) * 0.8f,
                new float[] {0f, 0.55f, 1f},
                new Color[] {new Color(0x1B, 0x6B, 0x3E), new Color(0x0D, 0x33, 0x22), Tema.SFONDO}));
        g.fillRect(0, 0, w, h);
        // Carte sparse sullo sfondo, sempre nella stessa posizione.
        Random caso = new Random(7);
        String[] valori = {"7", "+2", "blocca turno", "cambia giro", "+4", "3", "cambia colore", "9", "+10", "5"};
        String[] colori = {"Rosso", "Blu", "Giallo", "Verde", "Nero", "Rosso", "Nero", "Blu", "Nero", "Verde"};
        for (int i = 0; i < valori.length; i++) {
            double cw = 90 + caso.nextInt(40);
            double x = (i % 2 == 0 ? caso.nextDouble() * 0.18 : 0.8 + caso.nextDouble() * 0.15) * w;
            double y = caso.nextDouble() * h;
            AffineTransform prima = g.getTransform();
            g.rotate(caso.nextDouble() * 1.4 - 0.7, x + cw / 2, y + cw * 0.75);
            g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.22f));
            DisegnoCarte.disegnaFronte(g, x, y, cw, cw * DisegnoCarte.PROPORZIONE, valori[i], colori[i]);
            g.setTransform(prima);
        }
        g.dispose();
    }

    /** Riquadro centrale semitrasparente con i bordi arrotondati. */
    private static final class Riquadro extends JPanel {
        Riquadro() {
            setOpaque(false);
        }

        @Override
        public Dimension getMaximumSize() {
            return new Dimension(LARGHEZZA_CONTENUTO, super.getMaximumSize().height);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(LARGHEZZA_CONTENUTO, super.getPreferredSize().height);
        }

        @Override
        protected void paintComponent(Graphics grafica) {
            Graphics2D g = (Graphics2D) grafica.create();
            Componenti.attivaAntialiasing(g);
            RoundRectangle2D forma = new RoundRectangle2D.Double(0, 0, getWidth() - 1, getHeight() - 1, 28, 28);
            g.setColor(new Color(0x0E, 0x14, 0x1C, 215));
            g.fill(forma);
            g.setColor(new Color(255, 255, 255, 40));
            g.draw(forma);
            g.dispose();
        }
    }

    /** Numero del giocatore in un cerchio colorato. */
    private static final class Gettone extends JComponent {
        private final int numero;

        Gettone(int numero) {
            this.numero = numero;
            setPreferredSize(new Dimension(36, 36));
        }

        @Override
        protected void paintComponent(Graphics grafica) {
            Graphics2D g = (Graphics2D) grafica.create();
            Componenti.attivaAntialiasing(g);
            g.setColor(Tema.coloreAvatar("Giocatore" + numero));
            g.fillOval(2, 2, 32, 32);
            DisegnoCarte.testoContornato(g, String.valueOf(numero), 18, 18, 15, Color.WHITE, null);
            g.dispose();
        }
    }

    /** Titolo del gioco con un ventaglio di carte. */
    private static final class Logo extends JComponent {
        Logo() {
            setPreferredSize(new Dimension(LARGHEZZA_CONTENUTO, 210));
        }

        @Override
        protected void paintComponent(Graphics grafica) {
            Graphics2D g = (Graphics2D) grafica.create();
            Componenti.attivaAntialiasing(g);
            double cx = getWidth() / 2.0;
            String[] valori = {"+4", "7", "cambia giro", "blocca turno", "+2"};
            String[] colori = {"Nero", "Rosso", "Giallo", "Verde", "Blu"};
            double cw = 70;
            for (int i = 0; i < valori.length; i++) {
                AffineTransform prima = g.getTransform();
                g.rotate((i - 2) * 0.22, cx, 190);
                DisegnoCarte.disegnaOmbra(g, cx - cw / 2, 20, cw, cw * DisegnoCarte.PROPORZIONE, 4);
                DisegnoCarte.disegnaFronte(g, cx - cw / 2, 20, cw, cw * DisegnoCarte.PROPORZIONE, valori[i], colori[i]);
                g.setTransform(prima);
            }
            DisegnoCarte.testoContornato(g, "UNO LEGENDS", cx, 150, 58, 600, Tema.ORO, new Color(0x2A, 0x10, 0x05));
            DisegnoCarte.testoContornato(g, "il tavolo da gioco", cx, 196, 16, 400, Tema.TESTO_SECONDARIO, null);
            g.dispose();
        }
    }

    /** DocumentListener che esegue la stessa azione per ogni modifica del testo. */
    private record AlCambio(Runnable azione) implements DocumentListener {
        @Override
        public void insertUpdate(DocumentEvent e) {
            azione.run();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            azione.run();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            azione.run();
        }
    }
}
