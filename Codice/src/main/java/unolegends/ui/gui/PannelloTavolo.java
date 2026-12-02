package unolegends.ui.gui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.Timer;

import unolegends.controller.StatoPartitaDto;
import unolegends.controller.UnoLegendsGame;
import unolegends.model.Accumulo;
import unolegends.model.Carta;
import unolegends.model.Giocatore;

/**
 * Il tavolo da gioco: disegna la partita e trasforma i clic in comandi del controller.
 *
 * <p><b>Ruolo MVC.</b> È la View grafica (come {@code UnoLegendsCli} lo è per il
 * terminale): non importa nulla di {@code unolegends.model}, legge lo stato solo da
 * {@link StatoPartitaDto} e agisce solo con i comandi di {@link UnoLegendsGame}
 * ({@code giocaCarta}, {@code pescaCarta}, {@code passaTurno}, {@code accettaPenalita},
 * {@code usaAbilita}, {@code rispondiInput}, {@code completaDichiarazioneUno}). Le regole
 * restano nel model: quali carte sono giocabili lo dice il DTO, e un comando rifiutato
 * torna come {@code false}.</p>
 *
 * <p><b>Ciclo.</b> Dopo ogni comando {@link #aggiorna()} preleva i messaggi e rilegge lo
 * stato, come fa la CLI a ogni giro del suo ciclo. Cosa mostrare dipende da un unico
 * {@code switch} sulla fase (finestra di scelta, finestra UNO, classifica), così la
 * GUI non deduce la fase da altri dati.</p>
 *
 * <p><b>Disegno.</b> Tutto è disegnato con Java2D su questo pannello. Ogni elemento
 * cliccabile, mentre viene disegnato, registra una {@link Zona} (forma + azione): il
 * mouse cerca la zona più in alto sotto il puntatore. Un timer a ~60 fps fa scorrere le
 * animazioni (carte che volano, carte sollevate, messaggi che svaniscono).</p>
 *
 * <p><b>Hotseat.</b> Si gioca in più persone sullo stesso schermo: il giocatore di turno
 * è sempre in basso e vede la sua mano; gli altri sono seduti intorno al tavolo. Con la
 * copertura attiva, al cambio di turno la mano resta nascosta finché il nuovo giocatore
 * non clicca.</p>
 */
final class PannelloTavolo extends JPanel {
    private static final long DURATA_UNO_MS = 5000;
    private static final long DURATA_AVVISO_MS = 3200;
    private static final long RITARDO_COPERTURA_MS = 650;

    private final UnoLegendsGame controller;
    private final boolean coperturaAttiva;
    private final Consumer<String> cronaca;
    private final Runnable tornaAlMenu;

    private StatoPartitaDto stato;
    /** Giocatore che ha già scoperto la mano dopo la copertura; null all'inizio. */
    private String giocatoreSvelato;
    private long coperturaDal;
    private final List<String> notizieDalCambio = new ArrayList<>();

    private final List<Zona> zone = new ArrayList<>();
    private String chiaveSotto;
    private final Map<String, Double> sollevamenti = new HashMap<>();
    private String chiaveScossa;
    private long scossaDal;

    private final List<Volo> voli = new ArrayList<>();
    private final List<CartaScartata> pilaVisiva = new ArrayList<>();
    private final Deque<Avviso> avvisi = new ArrayDeque<>();
    private GiocataPendente giocataPendente;
    private long unoScadenza;
    private final List<Coriandolo> coriandoli = new ArrayList<>();
    private final Random caso = new Random();
    private final long avvio = System.currentTimeMillis();
    private final Timer animazione;

    // Geometria calcolata a ogni disegno.
    private double cw;
    private double ch;
    private double cx;
    private double cy;
    private double rx;
    private double ry;

    PannelloTavolo(UnoLegendsGame controller, boolean coperturaAttiva, Consumer<String> cronaca,
                   Runnable tornaAlMenu) {
        this.controller = controller;
        this.coperturaAttiva = coperturaAttiva;
        this.cronaca = cronaca;
        this.tornaAlMenu = tornaAlMenu;
        setOpaque(true);
        setBackground(Tema.SFONDO);

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Zona zona = zonaIn(e.getX(), e.getY());
                chiaveSotto = zona == null ? null : zona.chiave();
                setCursor(Cursor.getPredefinedCursor(zona == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1) {
                    return;
                }
                Zona zona = zonaIn(e.getX(), e.getY());
                if (zona != null) {
                    zona.azione().run();
                    mouseMoved(e);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                chiaveSotto = null;
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);

        aggiorna();
        animazione = new Timer(16, e -> {
            ogniFotogramma();
            repaint();
        });
        animazione.start();
    }

    /** Ferma il timer delle animazioni quando si lascia il tavolo. */
    void chiudi() {
        animazione.stop();
    }

    // ------------------------------------------------------------------
    // Ciclo: comandi e aggiornamento dello stato
    // ------------------------------------------------------------------

    /**
     * Preleva i messaggi e rilegge lo stato. Confrontando il nuovo stato con il
     * precedente fa partire le animazioni (carte pescate, carta giocata) e decide se
     * coprire la mano. Non contiene regole: vede solo numeri e testi del DTO.
     */
    private void aggiorna() {
        for (String messaggio : controller.prelevaMessaggi()) {
            String pulito = Tema.senzaAnsi(messaggio);
            cronaca.accept(pulito);
            notizieDalCambio.add(pulito);
            avvisi.addLast(new Avviso(pulito, System.currentTimeMillis()));
            while (avvisi.size() > 3) {
                avvisi.removeFirst();
            }
        }
        StatoPartitaDto vecchio = stato;
        stato = controller.richiediStato();
        calcolaGeometria();

        if (vecchio == null || !vecchio.nomeGiocatoreAttivo().equals(stato.nomeGiocatoreAttivo())) {
            coperturaDal = System.currentTimeMillis();
            if (vecchio != null) {
                cronaca.accept("── Tocca a " + stato.nomeGiocatoreAttivo() + " ──");
            }
        }
        aggiornaPilaVisiva();
        if (vecchio != null) {
            animaGiocata(vecchio);
            animaPesche(vecchio);
        }
        if (stato.fase() == StatoPartitaDto.Fase.ATTESA_UNO
                && (vecchio == null || vecchio.fase() != StatoPartitaDto.Fase.ATTESA_UNO)) {
            unoScadenza = System.currentTimeMillis() + DURATA_UNO_MS;
        }
        if (stato.fase() == StatoPartitaDto.Fase.TERMINATA
                && (vecchio == null || vecchio.fase() != StatoPartitaDto.Fase.TERMINATA)) {
            lanciaCoriandoli();
        }
        sollevamenti.clear();
        repaint();
    }

    private void esegui(boolean accettato, String seRifiutato) {
        if (!accettato && seRifiutato != null) {
            avvisi.addLast(new Avviso(seRifiutato, System.currentTimeMillis()));
        }
        aggiorna();
    }

    private void giocaCarta(int indice, Posa posa) {
        StatoPartitaDto.Carta carta = stato.mano().get(indice);
        boolean accettata = controller.giocaCarta(indice);
        if (!accettata) {
            chiaveScossa = "carta:" + indice;
            scossaDal = System.currentTimeMillis();
            esegui(false, "Questa carta non si può giocare adesso.");
            return;
        }
        giocataPendente = new GiocataPendente(stato.nomeGiocatoreAttivo(), carta, posa, contaCarte(stato,
                stato.nomeGiocatoreAttivo()));
        aggiorna();
    }

    /** Ogni fotogramma: scadenza della finestra UNO e pulizia delle animazioni finite. */
    private void ogniFotogramma() {
        long ora = System.currentTimeMillis();
        if (stato.fase() == StatoPartitaDto.Fase.ATTESA_UNO && !isCoperto() && ora > unoScadenza) {
            esegui(controller.completaDichiarazioneUno(false), null);
        }
        voli.removeIf(v -> ora > v.inizio() + v.durata());
        while (!avvisi.isEmpty() && ora - avvisi.peekFirst().nato() > DURATA_AVVISO_MS) {
            avvisi.removeFirst();
        }
        coriandoli.removeIf(c -> c.y > getHeight() + 40);
        for (Coriandolo c : coriandoli) {
            c.x += c.vx;
            c.y += c.vy;
            c.vy += 0.05;
            c.giro += c.vGiro;
        }
    }

    private boolean isCoperto() {
        return coperturaAttiva && stato.fase() != StatoPartitaDto.Fase.TERMINATA
                && !stato.nomeGiocatoreAttivo().equals(giocatoreSvelato);
    }

    private void scopriMano() {
        giocatoreSvelato = stato.nomeGiocatoreAttivo();
        notizieDalCambio.clear();
        if (stato.fase() == StatoPartitaDto.Fase.ATTESA_UNO) {
            unoScadenza = System.currentTimeMillis() + DURATA_UNO_MS;
        }
    }

    // ------------------------------------------------------------------
    // Animazioni ricavate dal confronto fra due stati
    // ------------------------------------------------------------------

    private static int contaCarte(StatoPartitaDto s, String nome) {
        return s.giocatori().stream().filter(g -> g.nome().equals(nome)).mapToInt(StatoPartitaDto.Giocatore::numeroCarte)
                .findFirst().orElse(0);
    }

    private void aggiornaPilaVisiva() {
        StatoPartitaDto.Carta cima = stato.cartaInCima();
        if (cima == null) {
            return;
        }
        if (pilaVisiva.isEmpty() || !pilaVisiva.get(pilaVisiva.size() - 1).carta().equals(cima)) {
            pilaVisiva.add(new CartaScartata(cima, (caso.nextDouble() - 0.5) * 0.5,
                    (caso.nextDouble() - 0.5) * 14, (caso.nextDouble() - 0.5) * 10));
            while (pilaVisiva.size() > 5) {
                pilaVisiva.remove(0);
            }
        }
    }

    /** La carta cliccata vola sugli scarti quando lascia davvero la mano (dopo un'eventuale scelta). */
    private void animaGiocata(StatoPartitaDto vecchio) {
        if (giocataPendente == null) {
            return;
        }
        GiocataPendente p = giocataPendente;
        boolean lasciataLaMano = contaCarte(stato, p.giocatore()) < p.carteInMano();
        if (lasciataLaMano && !pilaVisiva.isEmpty()) {
            CartaScartata cima = pilaVisiva.get(pilaVisiva.size() - 1);
            Point2D arrivo = centroScarti();
            voli.add(new Volo(p.carta(), p.posa().x(), p.posa().y(), p.posa().rotazione(), cw,
                    arrivo.getX() + cima.dx(), arrivo.getY() + cima.dy(), cima.rotazione(), cw * 1.08,
                    System.currentTimeMillis(), 330, true));
            giocataPendente = null;
        } else if (stato.fase() != StatoPartitaDto.Fase.ATTESA_INPUT) {
            giocataPendente = null;
        }
    }

    /**
     * Carte che volano dal mazzo verso chi ha pescato. Si anima solo se il mazzo è
     * cambiato: uno scambio di mani (7, 0, Gifted card) sposta carte senza toccarlo.
     */
    private void animaPesche(StatoPartitaDto vecchio) {
        if (vecchio.carteNelMazzo() == stato.carteNelMazzo()) {
            return;
        }
        Point2D partenza = centroMazzo();
        long ora = System.currentTimeMillis();
        int ritardo = 0;
        for (StatoPartitaDto.Giocatore g : stato.giocatori()) {
            int pescate = Math.min(12, g.numeroCarte() - contaCarte(vecchio, g.nome()));
            Point2D arrivo = posizioneGiocatore(g.nome());
            for (int i = 0; i < pescate; i++) {
                voli.add(new Volo(null, partenza.getX(), partenza.getY(), 0, cw * 1.08, arrivo.getX(),
                        arrivo.getY(), (caso.nextDouble() - 0.5) * 0.6, cw * 0.55, ora + ritardo, 380, false));
                ritardo += 70;
            }
        }
    }

    // ------------------------------------------------------------------
    // Geometria
    // ------------------------------------------------------------------

    private void calcolaGeometria() {
        double w = Math.max(getWidth(), 900);
        double h = Math.max(getHeight(), 640);
        cw = Math.max(64, Math.min(112, Math.min(w * 0.085, h * 0.125)));
        ch = cw * DisegnoCarte.PROPORZIONE;
        double alto = 16;
        double basso = h - ch - 70;
        cx = w / 2;
        cy = (alto + basso) / 2 + 6;
        ry = (basso - alto) / 2 - 34;
        rx = Math.min(w * 0.4, w / 2 - 110);
    }

    private Point2D centroMazzo() {
        return new Point2D.Double(cx - cw * 0.95, cy);
    }

    private Point2D centroScarti() {
        return new Point2D.Double(cx + cw * 0.75, cy);
    }

    /** Posto a sedere di un giocatore: chi è di turno sta in basso, gli altri in ordine di gioco. */
    private Point2D posizioneGiocatore(String nome) {
        List<StatoPartitaDto.Giocatore> giocatori = stato.giocatori();
        int attivo = indiceAttivo();
        int indice = 0;
        for (int i = 0; i < giocatori.size(); i++) {
            if (giocatori.get(i).nome().equals(nome)) {
                indice = i;
            }
        }
        if (indice == attivo) {
            return new Point2D.Double(cx, getHeight() - ch * 0.6);
        }
        int n = giocatori.size();
        int distanza = Math.floorMod(indice - attivo, n);
        int altri = n - 1;
        double angolo = Math.toRadians(210 - 240.0 * (distanza - 0.5) / altri);
        return new Point2D.Double(cx + rx * Math.cos(angolo), cy - ry * Math.sin(angolo));
    }

    private int indiceAttivo() {
        List<StatoPartitaDto.Giocatore> giocatori = stato.giocatori();
        for (int i = 0; i < giocatori.size(); i++) {
            if (giocatori.get(i).nome().equals(stato.nomeGiocatoreAttivo())) {
                return i;
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------
    // Disegno
    // ------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics grafica) {
        super.paintComponent(grafica);
        calcolaGeometria();
        Graphics2D g = (Graphics2D) grafica.create();
        Componenti.attivaAntialiasing(g);
        zone.clear();

        disegnaTavolo(g);
        disegnaSensoDiGioco(g);
        disegnaMazzoEScarti(g);
        for (StatoPartitaDto.Giocatore giocatore : stato.giocatori()) {
            if (!giocatore.nome().equals(stato.nomeGiocatoreAttivo())) {
                disegnaAvversario(g, giocatore);
            }
        }
        disegnaGiocatoreDiTurno(g);
        disegnaPulsantiAzione(g);
        disegnaMano(g);
        disegnaVoli(g);
        disegnaSuggerimento(g);
        disegnaAvvisi(g);
        pulsante(g, new Rectangle2D.Double(16, 14, 96, 36), "Menu", new Color(0x34, 0x3E, 0x4A), "menu",
                this::chiediUscita);

        if (isCoperto()) {
            disegnaCopertura(g);
        } else {
            switch (stato.fase()) {
                case ATTESA_INPUT -> disegnaRichiesta(g);
                case ATTESA_UNO -> disegnaFinestraUno(g);
                case TERMINATA -> disegnaClassifica(g);
                case NORMALE, POST_PESCA, RISPOSTA_STACKING -> {
                    // si gioca direttamente sul tavolo
                }
            }
        }
        disegnaCoriandoli(g);
        g.dispose();
    }

    private void disegnaTavolo(Graphics2D g) {
        int w = getWidth();
        int h = getHeight();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0), Math.max(w, h) * 0.75f,
                new float[] {0f, 1f}, new Color[] {new Color(0x1A, 0x22, 0x2E), new Color(0x07, 0x0A, 0x0F)}));
        g.fillRect(0, 0, w, h);

        double trx = rx + 40;
        double tryy = ry + 96;
        double tcy = cy + 46;
        // Bordo in legno.
        Ellipse2D bordo = new Ellipse2D.Double(cx - trx - 22, tcy - tryy - 22, 2 * (trx + 22), 2 * (tryy + 22));
        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new Ellipse2D.Double(bordo.getX() + 4, bordo.getY() + 14, bordo.getWidth(), bordo.getHeight()));
        g.setPaint(new GradientPaint(0, (float) bordo.getY(), Tema.LEGNO_CHIARO, 0, (float) bordo.getMaxY(),
                Tema.LEGNO_SCURO));
        g.fill(bordo);
        g.setColor(new Color(255, 220, 170, 60));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(bordo.getX() + 6, bordo.getY() + 6, bordo.getWidth() - 12, bordo.getHeight() - 12));
        // Panno verde.
        Ellipse2D panno = new Ellipse2D.Double(cx - trx, tcy - tryy, 2 * trx, 2 * tryy);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) Math.max(trx, tryy),
                new float[] {0f, 0.7f, 1f}, new Color[] {Tema.FELTRO_CHIARO, new Color(0x15, 0x6B, 0x3A),
                    Tema.FELTRO_SCURO}));
        g.fill(panno);
        g.setColor(new Color(255, 255, 255, 25));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {10f, 8f}, 0f));
        g.draw(new Ellipse2D.Double(cx - trx + 26, tcy - tryy + 26, 2 * trx - 52, 2 * tryy - 52));
        DisegnoCarte.testoContornato(g, "UNO LEGENDS", cx, cy + ry * 0.62, 30, 400, new Color(255, 255, 255, 28), null);
    }

    /** Anello con le frecce che girano nel senso di gioco. */
    private void disegnaSensoDiGioco(Graphics2D g) {
        double r1 = cw * 2.25;
        double r2 = cw * 1.45;
        double tempo = (System.currentTimeMillis() - avvio) / 1000.0;
        double fase = (stato.sensoOrario() ? -1 : 1) * tempo * 25;
        g.setColor(new Color(255, 255, 255, 40));
        g.setStroke(new BasicStroke(3f));
        g.draw(new Ellipse2D.Double(cx - r1, cy - r2, 2 * r1, 2 * r2));
        g.setColor(new Color(255, 255, 255, 120));
        for (int i = 0; i < 4; i++) {
            double gradi = fase + i * 90;
            double a = Math.toRadians(gradi);
            double px = cx + r1 * Math.cos(a);
            double py = cy - r2 * Math.sin(a);
            double verso = stato.sensoOrario() ? -1 : 1;
            double dx = -r1 * Math.sin(a) * verso;
            double dy = -r2 * Math.cos(a) * verso;
            double lung = Math.hypot(dx, dy);
            dx /= lung;
            dy /= lung;
            Path2D punta = new Path2D.Double();
            punta.moveTo(px + dx * 12, py + dy * 12);
            punta.lineTo(px - dx * 6 + dy * 8, py - dy * 6 - dx * 8);
            punta.lineTo(px - dx * 6 - dy * 8, py - dy * 6 + dx * 8);
            punta.closePath();
            g.fill(punta);
        }
        String testo = stato.sensoOrario() ? "senso orario" : "senso antiorario";
        scrivi(g, testo, cx, cy + r2 + 18, Tema.font(Font.BOLD, 12f), new Color(255, 255, 255, 120), 0.5);
    }

    private void disegnaMazzoEScarti(Graphics2D g) {
        Point2D mazzo = centroMazzo();
        double mw = cw * 1.08;
        double mh = mw * DisegnoCarte.PROPORZIONE;
        boolean puoPescare = stato.fase() == StatoPartitaDto.Fase.NORMALE && !isCoperto();
        double alza = puoPescare ? sollevamento("mazzo") * 8 : 0;
        int spessore = Math.max(1, Math.min(6, stato.carteNelMazzo() / 15 + 1));
        for (int i = spessore; i >= 0; i--) {
            double x = mazzo.getX() - mw / 2 - i * 1.6;
            double y = mazzo.getY() - mh / 2 + i * 1.8 - (i == 0 ? alza : 0);
            if (i == spessore) {
                DisegnoCarte.disegnaOmbra(g, x, y, mw, mh, 4);
            }
            if (stato.carteNelMazzo() > 0 || i == 0) {
                DisegnoCarte.disegnaRetro(g, x, y, mw, mh);
            }
        }
        Rectangle2D areaMazzo = new Rectangle2D.Double(mazzo.getX() - mw / 2 - 10, mazzo.getY() - mh / 2 - 10,
                mw + 20, mh + 20);
        if (puoPescare) {
            boolean nessunaGiocabile = stato.mano().stream().noneMatch(StatoPartitaDto.Carta::giocabile);
            if (nessunaGiocabile) {
                disegnaBagliore(g, DisegnoCarte.forma(mazzo.getX() - mw / 2, mazzo.getY() - mh / 2 - alza, mw, mh),
                        Tema.ORO);
            }
            zone.add(new Zona(areaMazzo, "mazzo", () -> esegui(controller.pescaCarta(), "Ora non puoi pescare.")));
        }
        scrivi(g, stato.carteNelMazzo() + " carte", mazzo.getX(), mazzo.getY() + mh / 2 + 20,
                Tema.font(Font.BOLD, 13f), Tema.TESTO_SECONDARIO, 0.5);
        if (puoPescare) {
            scrivi(g, "PESCA", mazzo.getX(), mazzo.getY() - mh / 2 - 14, Tema.font(Font.BOLD, 12f),
                    Tema.conAlfa(Tema.ORO, 200), 0.5);
        }

        // Scarti: le ultime carte, un po' storte come su un tavolo vero.
        Point2D scarti = centroScarti();
        double sw = cw * 1.08;
        double sh = sw * DisegnoCarte.PROPORZIONE;
        boolean cimaInVolo = voli.stream().anyMatch(v -> v.nascondeCima() && System.currentTimeMillis() >= v.inizio());
        int fino = pilaVisiva.size() - (cimaInVolo ? 1 : 0);
        String colore = stato.coloreAttuale();
        if (colore != null && fino > 0) {
            double pulsa = 0.5 + 0.5 * Math.sin((System.currentTimeMillis() - avvio) / 300.0);
            g.setPaint(new RadialGradientPaint(scarti, (float) (sh * 0.95), new float[] {0f, 1f},
                    new Color[] {Tema.conAlfa(Tema.coloreCarta(colore), (int) (110 + 60 * pulsa)),
                        Tema.conAlfa(Tema.coloreCarta(colore), 0)}));
            g.fill(new Ellipse2D.Double(scarti.getX() - sh, scarti.getY() - sh, 2 * sh, 2 * sh));
        }
        for (int i = 0; i < fino; i++) {
            CartaScartata c = pilaVisiva.get(i);
            disegnaCartaRuotata(g, c.carta(), scarti.getX() + c.dx(), scarti.getY() + c.dy(), c.rotazione(), sw,
                    i == fino - 1 ? 5 : 1);
        }
        if (colore != null) {
            double y = scarti.getY() + sh / 2 + 20;
            g.setColor(Tema.coloreCarta(colore));
            g.fill(new Ellipse2D.Double(scarti.getX() - 46, y - 7, 14, 14));
            scrivi(g, colore, scarti.getX() - 26, y, Tema.font(Font.BOLD, 13f), Tema.TESTO, 0);
        }

        StatoPartitaDto.Accumulo accumulo = stato.accumulo();
        if (accumulo != null) {
            double bx = scarti.getX() + sw * 0.62;
            double by = scarti.getY() - sh * 0.5;
            double r = cw * 0.42;
            double pulsa = 1 + 0.06 * Math.sin((System.currentTimeMillis() - avvio) / 120.0);
            g.setColor(new Color(0, 0, 0, 90));
            g.fill(new Ellipse2D.Double(bx - r + 3, by - r + 5, 2 * r, 2 * r));
            g.setPaint(new GradientPaint((float) bx, (float) (by - r), new Color(0xFF, 0x52, 0x52), (float) bx,
                    (float) (by + r), new Color(0xB7, 0x1C, 0x1C)));
            g.fill(new Ellipse2D.Double(bx - r * pulsa, by - r * pulsa, 2 * r * pulsa, 2 * r * pulsa));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(3f));
            g.draw(new Ellipse2D.Double(bx - r * pulsa, by - r * pulsa, 2 * r * pulsa, 2 * r * pulsa));
            DisegnoCarte.testoContornato(g, "+" + accumulo.carteDaPescare(), bx, by, r * 0.85, r * 1.5, Color.WHITE,
                    null);
        }
    }

    private void disegnaCartaRuotata(Graphics2D g, StatoPartitaDto.Carta carta, double centroX, double centroY,
                                     double rotazione, double larghezza, double ombra) {
        double altezza = larghezza * DisegnoCarte.PROPORZIONE;
        AffineTransform prima = g.getTransform();
        g.rotate(rotazione, centroX, centroY);
        double x = centroX - larghezza / 2;
        double y = centroY - altezza / 2;
        DisegnoCarte.disegnaOmbra(g, x, y, larghezza, altezza, ombra);
        if (carta == null) {
            DisegnoCarte.disegnaRetro(g, x, y, larghezza, altezza);
        } else {
            DisegnoCarte.disegnaFronte(g, x, y, larghezza, altezza, carta.valore(), carta.colore());
        }
        g.setTransform(prima);
    }

    // ------------------------------------------------------------------
    // Giocatori
    // ------------------------------------------------------------------

    private void disegnaAvversario(Graphics2D g, StatoPartitaDto.Giocatore giocatore) {
        Point2D posto = posizioneGiocatore(giocatore.nome());
        double px = posto.getX();
        double py = posto.getY();
        boolean fuori = giocatore.stato().equals("eliminato") || giocatore.stato().startsWith("terminato");
        Composite primaComposite = g.getComposite();
        if (fuori) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f));
        }

        // Ventaglio di carte coperte, rivolto verso il centro del tavolo.
        double dx = cx - px;
        double dy = cy - py;
        double distanza = Math.hypot(dx, dy);
        double fx = px + dx / distanza * 118;
        double fy = py + dy / distanza * 64;
        int mostrate = Math.min(giocatore.numeroCarte(), 9);
        double pw = cw * 0.42;
        for (int i = 0; i < mostrate; i++) {
            double t = mostrate == 1 ? 0 : (i - (mostrate - 1) / 2.0);
            disegnaCartaRuotata(g, null, fx + t * pw * 0.32, fy + Math.abs(t) * 1.5, t * 0.09, pw, 1);
        }

        // Targhetta con avatar, nome, carte e Legend.
        double tw = 176;
        double th = giocatore.legend() == null ? 52 : 68;
        double tx = px - tw / 2;
        double ty = py - th / 2;
        RoundRectangle2D targhetta = new RoundRectangle2D.Double(tx, ty, tw, th, 18, 18);
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(tx + 2, ty + 4, tw, th, 18, 18));
        g.setColor(new Color(0x10, 0x16, 0x1E, 225));
        g.fill(targhetta);
        g.setColor(giocatore.stato().equals("congelato") ? Tema.GHIACCIO : new Color(255, 255, 255, 50));
        g.setStroke(new BasicStroke(giocatore.stato().equals("congelato") ? 2.5f : 1.2f));
        g.draw(targhetta);
        disegnaAvatar(g, giocatore.nome(), tx + 28, ty + th / 2, 19, false);
        scrivi(g, giocatore.nome(), tx + 54, ty + 19, Tema.font(Font.BOLD, 14f), Tema.TESTO, 0);
        scrivi(g, descriviCarte(giocatore.numeroCarte()) + statoBreve(giocatore), tx + 54, ty + 37,
                Tema.font(Font.PLAIN, 12f), Tema.TESTO_SECONDARIO, 0);
        if (giocatore.legend() != null) {
            scrivi(g, giocatore.legend() + "  " + descriviRicarica(giocatore), tx + 54, ty + 54,
                    Tema.font(Font.PLAIN, 11.5f), Tema.conAlfa(Tema.ORO, 220), 0);
        }
        g.setComposite(primaComposite);

        if (giocatore.numeroCarte() == 1 && !fuori) {
            disegnaEtichetta(g, "UNO!", tx + tw - 10, ty - 6, new Color(0xE5, 0x39, 0x35));
        }
        if (giocatore.stato().equals("congelato")) {
            disegnaFiocco(g, tx + tw - 16, ty + th - 16, 10);
        }
        if (giocatore.stato().equals("eliminato")) {
            disegnaEtichetta(g, "ELIMINATO", px, ty + th + 4, new Color(0x6D, 0x1B, 0x1B));
        }
        if (giocatore.stato().startsWith("terminato")) {
            String posto2 = giocatore.stato().replaceAll("\\D+", "");
            disegnaEtichetta(g, posto2.isEmpty() ? "FINITO" : posto2 + "° POSTO", px, ty + th + 4, new Color(0x9A, 0x73, 0x10));
        }
    }

    private static String descriviCarte(int n) {
        return n == 1 ? "1 carta" : n + " carte";
    }

    private static String statoBreve(StatoPartitaDto.Giocatore giocatore) {
        return switch (giocatore.stato()) {
            case "in gioco" -> "";
            case "congelato" -> " · congelato";
            default -> "";
        };
    }

    private static String descriviRicarica(StatoPartitaDto.Giocatore giocatore) {
        return giocatore.ricaricaAbilita() == 0 ? "· pronta" : "· ricarica " + giocatore.ricaricaAbilita();
    }

    private void disegnaAvatar(Graphics2D g, String nome, double x, double y, double r, boolean diTurno) {
        Color base = Tema.coloreAvatar(nome);
        if (diTurno) {
            double pulsa = 0.5 + 0.5 * Math.sin((System.currentTimeMillis() - avvio) / 260.0);
            g.setColor(Tema.conAlfa(Tema.ORO, (int) (90 + 100 * pulsa)));
            g.fill(new Ellipse2D.Double(x - r - 6, y - r - 6, 2 * r + 12, 2 * r + 12));
        }
        g.setPaint(new GradientPaint((float) x, (float) (y - r), Tema.schiarisci(base, 0.25f), (float) x,
                (float) (y + r), Tema.scurisci(base, 0.2f)));
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        g.setColor(new Color(255, 255, 255, 200));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
        String iniziale = nome.isEmpty() ? "?" : nome.substring(0, 1).toUpperCase();
        DisegnoCarte.testoContornato(g, iniziale, x, y, r * 0.95, r * 1.4, Color.WHITE, null);
    }

    private void disegnaEtichetta(Graphics2D g, String testo, double centroX, double alto, Color colore) {
        Font font = Tema.font(Font.BOLD, 11.5f);
        FontMetrics fm = g.getFontMetrics(font);
        double w = fm.stringWidth(testo) + 16;
        RoundRectangle2D forma = new RoundRectangle2D.Double(centroX - w / 2, alto, w, 20, 20, 20);
        g.setColor(colore);
        g.fill(forma);
        g.setColor(new Color(255, 255, 255, 160));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(forma);
        scrivi(g, testo, centroX, alto + 10, font, Color.WHITE, 0.5);
    }

    private void disegnaFiocco(Graphics2D g, double x, double y, double r) {
        g.setColor(Tema.GHIACCIO);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++) {
            double a = Math.PI / 3 * i;
            double ax = Math.cos(a) * r;
            double ay = Math.sin(a) * r;
            g.draw(new Line2D.Double(x - ax, y - ay, x + ax, y + ay));
            for (int verso = -1; verso <= 1; verso += 2) {
                double bx = x + ax * 0.6 * verso;
                double by = y + ay * 0.6 * verso;
                g.draw(new Line2D.Double(bx, by, bx + Math.cos(a + 0.8 * verso) * r * 0.35 * verso,
                        by + Math.sin(a + 0.8 * verso) * r * 0.35 * verso));
            }
        }
    }

    /** Targhetta del giocatore di turno, in basso a sinistra. */
    private void disegnaGiocatoreDiTurno(Graphics2D g) {
        StatoPartitaDto.Giocatore io = stato.giocatori().get(indiceAttivo());
        double tw = Math.min(230, getWidth() * 0.2);
        double th = io.legend() == null ? 90 : 112;
        double tx = 18;
        double ty = getHeight() - th - 18;
        RoundRectangle2D targhetta = new RoundRectangle2D.Double(tx, ty, tw, th, 22, 22);
        g.setColor(new Color(0x10, 0x16, 0x1E, 235));
        g.fill(targhetta);
        g.setColor(Tema.conAlfa(Tema.ORO, 150));
        g.setStroke(new BasicStroke(2f));
        g.draw(targhetta);
        boolean inCorso = stato.fase() != StatoPartitaDto.Fase.TERMINATA;
        disegnaAvatar(g, io.nome(), tx + 34, ty + 38, 22, inCorso);
        scrivi(g, io.nome(), tx + 66, ty + 28, Tema.font(Font.BOLD, 16f), Tema.TESTO, 0);
        scrivi(g, inCorso ? "è il tuo turno" : io.stato(), tx + 66, ty + 48, Tema.font(Font.PLAIN, 12.5f),
                Tema.ORO, 0);
        scrivi(g, descriviCarte(io.numeroCarte()) + " in mano", tx + 16, ty + 76, Tema.font(Font.PLAIN, 12.5f),
                Tema.TESTO_SECONDARIO, 0);
        if (io.legend() != null) {
            scrivi(g, io.legend() + "  " + descriviRicarica(io), tx + 16, ty + 96, Tema.font(Font.BOLD, 12.5f),
                    Tema.conAlfa(Tema.ORO, 230), 0);
        }
    }

    private void disegnaPulsantiAzione(Graphics2D g) {
        if (isCoperto()) {
            return;
        }
        List<Object[]> pulsanti = new ArrayList<>();
        switch (stato.fase()) {
            case NORMALE -> {
                if (stato.abilitaDisponibile() != null) {
                    pulsanti.add(new Object[] {"Usa: " + stato.abilitaDisponibile(), new Color(0x7E, 0x57, 0xC2),
                        "abilita", (Runnable) () -> esegui(controller.usaAbilita(), "Abilità non utilizzabile ora.")});
                }
                pulsanti.add(new Object[] {"Pesca una carta", new Color(0x1E, 0x7B, 0xE0), "pesca",
                    (Runnable) () -> esegui(controller.pescaCarta(), "Ora non puoi pescare.")});
            }
            case POST_PESCA -> pulsanti.add(new Object[] {"Passa il turno", new Color(0x45, 0x5A, 0x64), "passa",
                (Runnable) () -> esegui(controller.passaTurno(), "Ora non puoi passare.")});
            case RISPOSTA_STACKING -> pulsanti.add(new Object[] {"Accetta +" + stato.accumulo().carteDaPescare(),
                new Color(0xC6, 0x28, 0x28), "accetta",
                (Runnable) () -> esegui(controller.accettaPenalita(), "Comando non consentito.")});
            case ATTESA_INPUT, ATTESA_UNO, TERMINATA -> {
                // nessun pulsante: c'è una finestra dedicata
            }
        }
        double bw = Math.min(210, getWidth() * 0.19);
        double bh = 46;
        double x = getWidth() - bw - 18;
        double y = getHeight() - 18 - bh;
        for (Object[] p : pulsanti) {
            pulsante(g, new Rectangle2D.Double(x, y, bw, bh), (String) p[0], (Color) p[1], (String) p[2],
                    (Runnable) p[3]);
            y -= bh + 10;
        }
    }

    // ------------------------------------------------------------------
    // Mano del giocatore di turno
    // ------------------------------------------------------------------

    private void disegnaMano(Graphics2D g) {
        List<StatoPartitaDto.Carta> mano = stato.mano();
        if (mano.isEmpty() || stato.fase() == StatoPartitaDto.Fase.TERMINATA) {
            return;
        }
        boolean coperta = isCoperto();
        boolean faseDiGioco = !coperta && (stato.fase() == StatoPartitaDto.Fase.NORMALE
                || stato.fase() == StatoPartitaDto.Fase.POST_PESCA
                || stato.fase() == StatoPartitaDto.Fase.RISPOSTA_STACKING);
        double sinistra = 18 + Math.min(230, getWidth() * 0.2) + 24;
        double destra = getWidth() - Math.min(210, getWidth() * 0.19) - 18 - 24;
        double disponibile = destra - sinistra;
        int n = mano.size();
        double passo = n == 1 ? 0 : Math.min(cw * 0.82, (disponibile - cw) / (n - 1));
        double larghezzaTotale = passo * (n - 1) + cw;
        double inizio = sinistra + (disponibile - larghezzaTotale) / 2 + cw / 2;
        double base = getHeight() - ch / 2 - 30;
        double angoloPasso = Math.min(Math.toRadians(4), Math.toRadians(36) / n);
        int indicePescata = indiceCartaPescata();

        List<Posa> pose = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double t = n == 1 ? 0 : (i - (n - 1) / 2.0) / ((n - 1) / 2.0);
            double x = inizio + i * passo;
            double y = base + t * t * 10;
            double rot = (i - (n - 1) / 2.0) * angoloPasso;
            pose.add(new Posa(x, y, rot));
        }
        for (int i = 0; i < n; i++) {
            StatoPartitaDto.Carta carta = mano.get(i);
            Posa posa = pose.get(i);
            String chiave = "carta:" + i;
            double alza = faseDiGioco ? sollevamento(chiave) * 30 + (carta.giocabile() ? 12 : 0) : 0;
            double scossa = 0;
            if (chiave.equals(chiaveScossa)) {
                double trascorso = (System.currentTimeMillis() - scossaDal) / 1000.0;
                if (trascorso < 0.4) {
                    scossa = Math.sin(trascorso * 50) * 7 * (1 - trascorso / 0.4);
                }
            }
            double x = posa.x() + scossa;
            double y = posa.y() - alza;
            AffineTransform prima = g.getTransform();
            g.rotate(posa.rotazione(), x, y);
            double left = x - cw / 2;
            double top = y - ch / 2;
            DisegnoCarte.disegnaOmbra(g, left, top, cw, ch, alza);
            if (coperta) {
                DisegnoCarte.disegnaRetro(g, left, top, cw, ch);
            } else {
                if (faseDiGioco && carta.giocabile()) {
                    disegnaBagliore(g, DisegnoCarte.forma(left, top, cw, ch), Tema.ORO);
                }
                if (i == indicePescata) {
                    disegnaBagliore(g, DisegnoCarte.forma(left, top, cw, ch), new Color(0x4F, 0xC3, 0xF7));
                }
                DisegnoCarte.disegnaFronte(g, left, top, cw, ch, carta.valore(), carta.colore());
                if (faseDiGioco && !carta.giocabile()) {
                    g.setColor(new Color(0, 0, 0, 105));
                    g.fill(DisegnoCarte.forma(left, top, cw, ch));
                }
                if (i == indicePescata) {
                    disegnaEtichetta(g, "PESCATA", x, top - 22, new Color(0x02, 0x77, 0xBD));
                }
            }
            g.setTransform(prima);

            if (faseDiGioco) {
                Shape alta = AffineTransform.getRotateInstance(posa.rotazione(), x, y)
                        .createTransformedShape(DisegnoCarte.forma(left, top, cw, ch));
                Shape bassa = AffineTransform.getRotateInstance(posa.rotazione(), posa.x(), posa.y())
                        .createTransformedShape(DisegnoCarte.forma(posa.x() - cw / 2, posa.y() - ch / 2, cw, ch));
                Area area = new Area(alta);
                area.add(new Area(bassa));
                int indice = i;
                Posa posaVolo = new Posa(x, y, posa.rotazione());
                zone.add(new Zona(area, chiave, () -> giocaCarta(indice, posaVolo)));
            }
        }
    }

    /** Indice della carta appena pescata (dopo una pesca volontaria è l'ultima uguale a quella pescata). */
    private int indiceCartaPescata() {
        StatoPartitaDto.Carta pescata = stato.cartaAppenaPescata();
        if (pescata == null) {
            return -1;
        }
        List<StatoPartitaDto.Carta> mano = stato.mano();
        for (int i = mano.size() - 1; i >= 0; i--) {
            StatoPartitaDto.Carta c = mano.get(i);
            if (c.valore().equals(pescata.valore()) && c.colore().equals(pescata.colore())) {
                return i;
            }
        }
        return -1;
    }

    private void disegnaBagliore(Graphics2D g, Shape forma, Color colore) {
        double pulsa = 0.55 + 0.45 * Math.sin((System.currentTimeMillis() - avvio) / 220.0);
        for (int i = 3; i >= 1; i--) {
            g.setColor(Tema.conAlfa(colore, (int) (45 * pulsa)));
            g.setStroke(new BasicStroke(i * 4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(forma);
        }
    }

    /** Valore 0–1 che insegue "il mouse è sopra" per sollevare dolcemente carte e mazzo. */
    private double sollevamento(String chiave) {
        double obiettivo = chiave.equals(chiaveSotto) ? 1 : 0;
        double attuale = sollevamenti.getOrDefault(chiave, 0.0);
        attuale += (obiettivo - attuale) * 0.25;
        sollevamenti.put(chiave, attuale);
        return attuale;
    }

    // ------------------------------------------------------------------
    // Animazioni, suggerimenti e avvisi
    // ------------------------------------------------------------------

    private void disegnaVoli(Graphics2D g) {
        long ora = System.currentTimeMillis();
        for (Volo v : voli) {
            if (ora < v.inizio()) {
                continue;
            }
            double t = Math.min(1, (ora - v.inizio()) / (double) v.durata());
            double e = 1 - Math.pow(1 - t, 3);
            double x = v.x0() + (v.x1() - v.x0()) * e;
            double y = v.y0() + (v.y1() - v.y0()) * e - Math.sin(Math.PI * t) * 40;
            double rot = v.r0() + (v.r1() - v.r0()) * e;
            double w = v.w0() + (v.w1() - v.w0()) * e;
            disegnaCartaRuotata(g, v.carta(), x, y, rot, w, 8 * Math.sin(Math.PI * t) + 2);
        }
    }

    private void disegnaSuggerimento(Graphics2D g) {
        if (isCoperto()) {
            return;
        }
        String testo = switch (stato.fase()) {
            case NORMALE -> stato.mano().stream().anyMatch(StatoPartitaDto.Carta::giocabile)
                    ? "Clicca una carta illuminata per giocarla, oppure pesca dal mazzo"
                    : "Nessuna carta giocabile: pesca dal mazzo";
            case POST_PESCA -> "Gioca una carta illuminata oppure passa il turno";
            case RISPOSTA_STACKING -> "Stacking! Rispondi con un +" + stato.accumulo().valoreMinimoRisposta()
                    + " o superiore, oppure accetta " + descriviCarte(stato.accumulo().carteDaPescare());
            case ATTESA_INPUT, ATTESA_UNO, TERMINATA -> null;
        };
        if (testo == null) {
            return;
        }
        Font font = Tema.font(Font.BOLD, 13.5f);
        FontMetrics fm = g.getFontMetrics(font);
        double w = fm.stringWidth(testo) + 36;
        double y = getHeight() - ch - 90;
        RoundRectangle2D pillola = new RoundRectangle2D.Double(cx - w / 2, y, w, 30, 30, 30);
        g.setColor(stato.fase() == StatoPartitaDto.Fase.RISPOSTA_STACKING ? new Color(0x8E, 0x1B, 0x1B, 220)
                : new Color(0x0B, 0x10, 0x16, 200));
        g.fill(pillola);
        scrivi(g, testo, cx, y + 15, font, Tema.TESTO, 0.5);
    }

    private void disegnaAvvisi(Graphics2D g) {
        long ora = System.currentTimeMillis();
        double y = getHeight() - ch - 90 - 40 - (avvisi.size() - 1) * 38.0;
        Font font = Tema.font(Font.BOLD, 14f);
        FontMetrics fm = g.getFontMetrics(font);
        for (Avviso a : avvisi) {
            double eta = ora - a.nato();
            float alfa = (float) Math.min(1, Math.min(eta / 180.0, (DURATA_AVVISO_MS - eta) / 400.0));
            if (alfa <= 0) {
                continue;
            }
            String testo = a.testo();
            double w = Math.min(getWidth() - 260, fm.stringWidth(testo) + 40);
            Composite prima = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0, alfa)));
            RoundRectangle2D pillola = new RoundRectangle2D.Double(cx - w / 2, y, w, 32, 32, 32);
            g.setColor(new Color(0x0B, 0x10, 0x16, 230));
            g.fill(pillola);
            g.setColor(Tema.conAlfa(Tema.ORO, 140));
            g.setStroke(new BasicStroke(1.3f));
            g.draw(pillola);
            Shape clip = g.getClip();
            g.clip(pillola);
            scrivi(g, testo, cx, y + 16, font, Tema.TESTO, 0.5);
            g.setClip(clip);
            g.setComposite(prima);
            y += 38;
        }
    }

    // ------------------------------------------------------------------
    // Finestre sopra il tavolo
    // ------------------------------------------------------------------

    /** Velo scuro che blocca il tavolo: da qui in poi valgono solo le zone della finestra. */
    private void velo(Graphics2D g, int alfa) {
        zone.clear();
        g.setColor(new Color(4, 8, 12, alfa));
        g.fillRect(0, 0, getWidth(), getHeight());
    }

    private RoundRectangle2D riquadro(Graphics2D g, double w, double h) {
        RoundRectangle2D forma = new RoundRectangle2D.Double(cx - w / 2, getHeight() / 2.0 - h / 2, w, h, 30, 30);
        g.setColor(new Color(0, 0, 0, 120));
        g.fill(new RoundRectangle2D.Double(forma.getX() + 4, forma.getY() + 10, w, h, 30, 30));
        g.setColor(new Color(0x12, 0x19, 0x22, 245));
        g.fill(forma);
        g.setColor(Tema.conAlfa(Tema.ORO, 120));
        g.setStroke(new BasicStroke(2f));
        g.draw(forma);
        return forma;
    }

    private void disegnaCopertura(Graphics2D g) {
        float alfa = (float) Math.min(1, Math.max(0, (System.currentTimeMillis() - coperturaDal - RITARDO_COPERTURA_MS)
                / 300.0));
        if (alfa <= 0) {
            zone.clear();
            return;
        }
        Composite prima = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alfa));
        zone.clear();
        int w = getWidth();
        int h = getHeight();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h / 2.0), Math.max(w, h) * 0.7f,
                new float[] {0f, 1f}, new Color[] {new Color(0x1B, 0x24, 0x33, 250), new Color(0x05, 0x08, 0x0C, 252)}));
        g.fillRect(0, 0, w, h);
        String nome = stato.nomeGiocatoreAttivo();
        double centroY = h * 0.36;
        disegnaAvatar(g, nome, cx, centroY, 52, true);
        DisegnoCarte.testoContornato(g, "Tocca a " + nome, cx, centroY + 100, 40, w * 0.8, Tema.TESTO, null);
        scrivi(g, "Passa il dispositivo a " + nome + ": gli altri non sbircino!", cx, centroY + 145,
                Tema.font(Font.PLAIN, 16f), Tema.TESTO_SECONDARIO, 0.5);
        int da = Math.max(0, notizieDalCambio.size() - 6);
        double y = centroY + 190;
        if (da < notizieDalCambio.size()) {
            scrivi(g, "Nel frattempo:", cx, y, Tema.font(Font.BOLD, 13f), Tema.ORO, 0.5);
            y += 24;
        }
        for (int i = da; i < notizieDalCambio.size(); i++) {
            scrivi(g, notizieDalCambio.get(i), cx, y, Tema.font(Font.PLAIN, 13.5f), Tema.TESTO, 0.5);
            y += 22;
        }
        double pulsa = 0.6 + 0.4 * Math.sin((System.currentTimeMillis() - avvio) / 350.0);
        pulsante(g, new Rectangle2D.Double(cx - 150, Math.max(y + 16, h * 0.78), 300, 54), "Mostra le mie carte",
                Tema.conAlfa(Tema.ACCENTO, (int) (200 + 55 * pulsa)), "scopri", this::scopriMano);
        g.setComposite(prima);
        zone.add(new Zona(new Rectangle2D.Double(0, 0, w, h), "copertura", this::scopriMano));
    }

    /**
     * Risposta a una richiesta di input: colori (cerchi colorati), carte (Doppia pesca)
     * oppure giocatori (bersagli). La forma la sceglie la GUI guardando le opzioni; il
     * valore restituito è sempre l'opzione così come l'ha mandata il controller.
     */
    private void disegnaRichiesta(Graphics2D g) {
        StatoPartitaDto.Richiesta richiesta = stato.richiestaInput();
        if (richiesta == null) {
            return;
        }
        velo(g, 150);
        List<String> opzioni = richiesta.opzioni();
        boolean colori = !opzioni.isEmpty() && opzioni.stream().allMatch(o -> Tema.isColoreDiGioco(Tema.senzaAnsi(o)));
        List<StatoPartitaDto.Carta> carte = comeCarte(opzioni);
        double w = Math.max(520, Math.min(getWidth() - 80, opzioni.size() * (carte != null ? cw * 1.6 : 150) + 120));
        double h = carte != null ? ch * 1.3 + 150 : 280;
        RoundRectangle2D box = riquadro(g, w, h);
        scrivi(g, stato.nomeGiocatoreAttivo(), cx, box.getY() + 32, Tema.font(Font.BOLD, 13f), Tema.ORO, 0.5);
        scrivi(g, Tema.senzaAnsi(richiesta.messaggio()), cx, box.getY() + 60, Tema.font(Font.BOLD, 19f), Tema.TESTO,
                0.5);
        double centroY = box.getY() + (h + 60) / 2;
        int n = opzioni.size();
        if (n == 0) {
            scrivi(g, "Nessuna opzione disponibile", cx, centroY, Tema.font(Font.PLAIN, 15f), Tema.TESTO_SECONDARIO,
                    0.5);
            return;
        }
        if (colori) {
            double r = 46;
            double passo = 118;
            double x0 = cx - passo * (n - 1) / 2;
            for (int i = 0; i < n; i++) {
                String opzione = opzioni.get(i);
                String nome = Tema.senzaAnsi(opzione);
                String chiave = "colore:" + i;
                double s = 1 + sollevamento(chiave) * 0.15;
                double x = x0 + i * passo;
                Ellipse2D cerchio = new Ellipse2D.Double(x - r * s, centroY - 14 - r * s, 2 * r * s, 2 * r * s);
                g.setColor(new Color(0, 0, 0, 100));
                g.fill(new Ellipse2D.Double(cerchio.getX() + 2, cerchio.getY() + 6, cerchio.getWidth(),
                        cerchio.getHeight()));
                Color c = Tema.coloreCarta(nome);
                g.setPaint(new GradientPaint((float) x, (float) cerchio.getY(), Tema.schiarisci(c, 0.2f), (float) x,
                        (float) cerchio.getMaxY(), Tema.scurisci(c, 0.15f)));
                g.fill(cerchio);
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(3f));
                g.draw(cerchio);
                scrivi(g, nome, x, centroY + r + 18, Tema.font(Font.BOLD, 14f), Tema.TESTO, 0.5);
                zone.add(new Zona(cerchio, chiave, () -> rispondi(opzione)));
            }
        } else if (carte != null) {
            double passo = cw * 1.6;
            double x0 = cx - passo * (n - 1) / 2;
            for (int i = 0; i < n; i++) {
                String opzione = opzioni.get(i);
                String chiave = "scelta:" + i;
                double alza = sollevamento(chiave) * 14;
                double x = x0 + i * passo;
                double w2 = cw * 1.2;
                double h2 = w2 * DisegnoCarte.PROPORZIONE;
                double left = x - w2 / 2;
                double top = centroY - h2 / 2 - alza + 6;
                DisegnoCarte.disegnaOmbra(g, left, top, w2, h2, alza);
                disegnaBagliore(g, DisegnoCarte.forma(left, top, w2, h2), Tema.ORO);
                DisegnoCarte.disegnaFronte(g, left, top, w2, h2, carte.get(i).valore(), carte.get(i).colore());
                zone.add(new Zona(new Rectangle2D.Double(left, top, w2, h2 + alza), chiave, () -> rispondi(opzione)));
            }
        } else {
            double bw = 150;
            double passo = bw + 16;
            double x0 = cx - passo * (n - 1) / 2;
            for (int i = 0; i < n; i++) {
                String opzione = opzioni.get(i);
                String nome = Tema.senzaAnsi(opzione);
                String chiave = "bersaglio:" + i;
                double x = x0 + i * passo;
                RoundRectangle2D scheda = new RoundRectangle2D.Double(x - bw / 2, centroY - 62, bw, 124, 20, 20);
                boolean sopra = chiave.equals(chiaveSotto);
                g.setColor(sopra ? new Color(0x2A, 0x36, 0x46) : new Color(0x1C, 0x25, 0x31));
                g.fill(scheda);
                g.setColor(sopra ? Tema.ORO : new Color(255, 255, 255, 60));
                g.setStroke(new BasicStroke(2f));
                g.draw(scheda);
                disegnaAvatar(g, nome, x, centroY - 22, 24, false);
                scrivi(g, nome, x, centroY + 18, Tema.font(Font.BOLD, 14f), Tema.TESTO, 0.5);
                int carteBersaglio = contaCarte(stato, nome);
                if (stato.giocatori().stream().anyMatch(gg -> gg.nome().equals(nome))) {
                    scrivi(g, descriviCarte(carteBersaglio), x, centroY + 38, Tema.font(Font.PLAIN, 12.5f),
                            Tema.TESTO_SECONDARIO, 0.5);
                }
                zone.add(new Zona(scheda, chiave, () -> rispondi(opzione)));
            }
        }
    }

    private void rispondi(String opzione) {
        esegui(controller.rispondiInput(opzione), "Risposta non valida, riprova.");
    }

    /**
     * Se tutte le opzioni hanno la forma "valore colore" (le carte pescate della Doppia
     * pesca) e non sono nomi di giocatori, le restituisce come carte da disegnare.
     */
    private List<StatoPartitaDto.Carta> comeCarte(List<String> opzioni) {
        List<StatoPartitaDto.Carta> carte = new ArrayList<>();
        for (String opzione : opzioni) {
            String pulito = Tema.senzaAnsi(opzione).trim();
            int spazio = pulito.lastIndexOf(' ');
            boolean nomeGiocatore = stato.giocatori().stream().anyMatch(g -> g.nome().equals(pulito));
            if (spazio < 0 || nomeGiocatore || Tema.coloreCarta(pulito.substring(spazio + 1)).equals(Color.GRAY)) {
                return null;
            }
            String colore = pulito.substring(spazio + 1);
            carte.add(new StatoPartitaDto.Carta(pulito.substring(0, spazio),
                    Character.toUpperCase(colore.charAt(0)) + colore.substring(1), opzione, false));
        }
        return carte.isEmpty() ? null : carte;
    }

    private void disegnaFinestraUno(Graphics2D g) {
        velo(g, 120);
        long resta = Math.max(0, unoScadenza - System.currentTimeMillis());
        double frazione = resta / (double) DURATA_UNO_MS;
        double centroY = getHeight() / 2.0 - 30;
        double r = 92 * (1 + 0.04 * Math.sin((System.currentTimeMillis() - avvio) / 90.0));
        scrivi(g, "Ti resta una carta!", cx, centroY - 150, Tema.font(Font.BOLD, 24f), Tema.TESTO, 0.5);
        // Anello del tempo che resta.
        g.setColor(new Color(255, 255, 255, 40));
        g.setStroke(new BasicStroke(10f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(cx - 118, centroY - 118, 236, 236));
        g.setColor(frazione > 0.35 ? Tema.ORO : new Color(0xFF, 0x52, 0x52));
        g.draw(new Arc2D.Double(cx - 118, centroY - 118, 236, 236, 90, 360 * frazione, Arc2D.OPEN));
        Ellipse2D bottone = new Ellipse2D.Double(cx - r, centroY - r, 2 * r, 2 * r);
        boolean sopra = "uno".equals(chiaveSotto);
        g.setPaint(new GradientPaint((float) cx, (float) (centroY - r), sopra ? new Color(0xFF, 0x6E, 0x6E)
                : new Color(0xFF, 0x4D, 0x4D), (float) cx, (float) (centroY + r), new Color(0xB0, 0x10, 0x10)));
        g.fill(bottone);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(5f));
        g.draw(bottone);
        DisegnoCarte.testoContornato(g, "UNO!", cx, centroY, 58, 150, Tema.GIALLO, new Color(0x5A, 0x08, 0x08));
        zone.add(new Zona(bottone, "uno", () -> esegui(controller.completaDichiarazioneUno(true), null)));
        scrivi(g, "Clicca entro " + (resta / 1000 + 1) + " secondi, o pescherai 2 carte di penalità", cx,
                centroY + 150, Tema.font(Font.PLAIN, 15f), Tema.TESTO_SECONDARIO, 0.5);
    }

    private void disegnaClassifica(Graphics2D g) {
        velo(g, 160);
        List<String> classifica = stato.classifica();
        double h = 190 + classifica.size() * 44;
        RoundRectangle2D box = riquadro(g, 460, h);
        String vincitore = stato.nomeVincitore();
        DisegnoCarte.testoContornato(g, vincitore == null ? "Partita terminata" : "Vince " + vincitore + "!", cx,
                box.getY() + 52, 34, 400, Tema.ORO, new Color(0x3A, 0x22, 0x05));
        double y = box.getY() + 100;
        Color[] medaglie = {Tema.ORO, new Color(0xC9, 0xD1, 0xD9), new Color(0xCD, 0x7F, 0x32)};
        for (int i = 0; i < classifica.size(); i++) {
            double xr = cx - 170;
            Color medaglia = i < 3 ? medaglie[i] : new Color(0x4A, 0x55, 0x62);
            g.setColor(medaglia);
            g.fill(new Ellipse2D.Double(xr, y + 4, 28, 28));
            DisegnoCarte.testoContornato(g, String.valueOf(i + 1), xr + 14, y + 18, 15, 30, new Color(0x1A, 0x1A, 0x1A),
                    null);
            disegnaAvatar(g, classifica.get(i), xr + 56, y + 18, 15, false);
            scrivi(g, classifica.get(i), xr + 82, y + 18, Tema.font(Font.BOLD, 16f), Tema.TESTO, 0);
            y += 44;
        }
        double by = box.getMaxY() - 70;
        pulsante(g, new Rectangle2D.Double(cx - 200, by, 190, 48), "Nuova partita", Tema.ACCENTO, "nuova", tornaAlMenu);
        pulsante(g, new Rectangle2D.Double(cx + 10, by, 190, 48), "Esci", new Color(0x45, 0x5A, 0x64), "esci",
                () -> System.exit(0));
    }

    private void lanciaCoriandoli() {
        Color[] colori = {Tema.ROSSO, Tema.GIALLO, Tema.VERDE, Tema.BLU, Tema.ORO};
        for (int i = 0; i < 160; i++) {
            Coriandolo c = new Coriandolo();
            c.x = caso.nextDouble() * Math.max(900, getWidth());
            c.y = -caso.nextDouble() * 400;
            c.vx = (caso.nextDouble() - 0.5) * 2;
            c.vy = 1.5 + caso.nextDouble() * 3;
            c.giro = caso.nextDouble() * Math.PI;
            c.vGiro = (caso.nextDouble() - 0.5) * 0.3;
            c.colore = colori[i % colori.length];
            coriandoli.add(c);
        }
    }

    private void disegnaCoriandoli(Graphics2D g) {
        for (Coriandolo c : coriandoli) {
            AffineTransform prima = g.getTransform();
            g.rotate(c.giro, c.x, c.y);
            g.setColor(c.colore);
            g.fill(new Rectangle2D.Double(c.x - 4, c.y - 2.5, 8, 5));
            g.setTransform(prima);
        }
    }

    private void chiediUscita() {
        int scelta = JOptionPane.showConfirmDialog(this, "Vuoi abbandonare la partita e tornare al menu?",
                "UnoLegends", JOptionPane.YES_NO_OPTION);
        if (scelta == JOptionPane.YES_OPTION) {
            tornaAlMenu.run();
        }
    }

    // ------------------------------------------------------------------
    // Aiuti di disegno
    // ------------------------------------------------------------------

    /** Pulsante disegnato sul tavolo; registra la sua zona cliccabile. */
    private void pulsante(Graphics2D g, Rectangle2D r, String testo, Color colore, String chiave, Runnable azione) {
        boolean sopra = chiave.equals(chiaveSotto);
        RoundRectangle2D forma = new RoundRectangle2D.Double(r.getX(), r.getY(), r.getWidth(), r.getHeight(),
                r.getHeight(), r.getHeight());
        g.setColor(new Color(0, 0, 0, 100));
        g.fill(new RoundRectangle2D.Double(r.getX() + 1, r.getY() + 4, r.getWidth(), r.getHeight(), r.getHeight(),
                r.getHeight()));
        Color base = sopra ? Tema.schiarisci(colore, 0.15f) : colore;
        g.setPaint(new GradientPaint(0, (float) r.getY(), Tema.schiarisci(base, 0.15f), 0, (float) r.getMaxY(),
                Tema.scurisci(base, 0.15f)));
        g.fill(forma);
        g.setColor(new Color(255, 255, 255, sopra ? 150 : 70));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(forma);
        Shape clip = g.getClip();
        g.clip(forma);
        scrivi(g, testo, r.getCenterX(), r.getCenterY(), Tema.font(Font.BOLD, 15f), Color.WHITE, 0.5);
        g.setClip(clip);
        zone.add(new Zona(forma, chiave, azione));
    }

    /**
     * Scrive un testo centrato verticalmente su {@code y}.
     *
     * @param allineamento 0 = a sinistra di x, 0.5 = centrato su x, 1 = a destra
     */
    private static void scrivi(Graphics2D g, String testo, double x, double y, Font font, Color colore,
                               double allineamento) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        float px = (float) (x - fm.stringWidth(testo) * allineamento);
        float py = (float) (y - fm.getHeight() / 2.0 + fm.getAscent());
        g.setColor(new Color(0, 0, 0, Math.min(140, colore.getAlpha())));
        g.drawString(testo, px + 1, py + 1);
        g.setColor(colore);
        g.drawString(testo, px, py);
    }

    private Zona zonaIn(int x, int y) {
        for (int i = zone.size() - 1; i >= 0; i--) {
            if (zone.get(i).area().contains(x, y)) {
                return zone.get(i);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    // Tipi di appoggio
    // ------------------------------------------------------------------

    /** Area cliccabile registrata durante il disegno. */
    private record Zona(Shape area, String chiave, Runnable azione) {
    }

    /** Centro e rotazione di una carta sul tavolo. */
    private record Posa(double x, double y, double rotazione) {
    }

    private record CartaScartata(StatoPartitaDto.Carta carta, double rotazione, double dx, double dy) {
    }

    /** Carta che vola da un punto all'altro; {@code carta == null} = carta coperta. */
    private record Volo(StatoPartitaDto.Carta carta, double x0, double y0, double r0, double w0, double x1, double y1,
                        double r1, double w1, long inizio, long durata, boolean nascondeCima) {
    }

    /** Carta cliccata che vola sugli scarti appena lascia la mano. */
    private record GiocataPendente(String giocatore, StatoPartitaDto.Carta carta, Posa posa, int carteInMano) {
    }

    private record Avviso(String testo, long nato) {
    }

    private static final class Coriandolo {
        double x;
        double y;
        double vx;
        double vy;
        double giro;
        double vGiro;
        Color colore;
    }
}
