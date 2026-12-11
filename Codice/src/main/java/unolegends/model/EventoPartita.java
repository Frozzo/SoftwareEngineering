package unolegends.model;

import unolegends.model.legend.Legend;

/**
 * Fatto avvenuto durante la partita, registrato da {@link Partita} e letto dalla UI
 * tramite il controller (registro eventi "pull").
 *
 * <p>Gerarchia chiusa ({@code sealed interface}): ciascun tipo di evento è un record
 * dedicato che contiene <b>soltanto</b> i dati pertinenti, garantendo alta coesione
 * dei dati, assenza di campi {@code null} e verifica statica di esaustività nello
 * {@code switch} di {@code DescrittoreEventi}.</p>
 */
public sealed interface EventoPartita {

    record PescaVolontaria(String nomeGiocatore, int cartePescate) implements EventoPartita {}
    record PescaForzata(String nomeGiocatore, int cartePescate, OriginePesca origine) implements EventoPartita {}
    record TurnoSaltato(String nomeGiocatore) implements EventoPartita {}
    record SensoInvertito(String nomeGiocatore) implements EventoPartita {}
    record ColoreScelto(String nomeGiocatore, Colore colore) implements EventoPartita {}
    record UnoDichiarato(String nomeGiocatore) implements EventoPartita {}
    record GiocatoreTerminato(String nomeGiocatore, int posizione) implements EventoPartita {}
    record GiocatoreEliminato(String nomeGiocatore) implements EventoPartita {}
    record ManiScambiate(String nomeGiocatore, String altroGiocatore) implements EventoPartita {}
    record ManiPassate(String nomeGiocatore) implements EventoPartita {}
    record CarteScartate(String nomeGiocatore, int carteScartate, Colore colore) implements EventoPartita {}
    record TurnoExtra(String nomeGiocatore) implements EventoPartita {}
    record AccumuloAumentato(int totaleCarte) implements EventoPartita {}
    record PenalitaAccettata(String nomeGiocatore) implements EventoPartita {}
    record AbilitaUsata(String nomeGiocatore, Legend legend) implements EventoPartita {}
    record PescaRidotta(String nomeGiocatore, Legend legend, int carteEvitate) implements EventoPartita {}
    record BloccoEvitato(String nomeGiocatore, Legend legend) implements EventoPartita {}
    record GiocatoreCongelato(String nomeGiocatore, String bersaglioCongelato) implements EventoPartita {}
    record TurnoCongelato(String nomeGiocatore) implements EventoPartita {}
    record CarteRegalate(String nomeGiocatore, String destinatario, int carteRegalate) implements EventoPartita {}
    record CartaScelta(String nomeGiocatore, int carteRimesseNelMazzo) implements EventoPartita {}

    public static EventoPartita pescaVolontaria(Giocatore giocatore, int quantita) {
        return new PescaVolontaria(giocatore.getNome(), quantita);
    }

    static EventoPartita pescaForzata(Giocatore giocatore, int quantita, OriginePesca origine) {
        return new PescaForzata(giocatore.getNome(), quantita, origine);
    }

    static EventoPartita turnoSaltato(Giocatore giocatore) {
        return new TurnoSaltato(giocatore.getNome());
    }

    static EventoPartita sensoInvertito(Giocatore giocatore) {
        return new SensoInvertito(giocatore.getNome());
    }

    static EventoPartita coloreScelto(Giocatore giocatore, Colore colore) {
        return new ColoreScelto(giocatore.getNome(), colore);
    }

    public static EventoPartita unoDichiarato(Giocatore giocatore) {
        return new UnoDichiarato(giocatore.getNome());
    }

    static EventoPartita giocatoreTerminato(Giocatore giocatore, int posizione) {
        return new GiocatoreTerminato(giocatore.getNome(), posizione);
    }

    static EventoPartita giocatoreEliminato(Giocatore giocatore) {
        return new GiocatoreEliminato(giocatore.getNome());
    }

    public static EventoPartita maniScambiate(Giocatore giocatore, Giocatore altro) {
        return new ManiScambiate(giocatore.getNome(), altro.getNome());
    }

    public static EventoPartita maniPassate(Giocatore giocatore) {
        return new ManiPassate(giocatore.getNome());
    }

    public static EventoPartita carteScartate(Giocatore giocatore, int quantita, Colore colore) {
        return new CarteScartate(giocatore.getNome(), quantita, colore);
    }

    static EventoPartita turnoExtra(Giocatore giocatore) {
        return new TurnoExtra(giocatore.getNome());
    }

    /**
     * L'accumulo dello stacking è cresciuto fino a {@code totale} carte. Non indica
     * un giocatore: chi ha giocato la carta lo racconta già "Carta giocata", e per
     * la carta iniziale non c'è nessuno che l'abbia giocata.
     */
    static EventoPartita accumuloAumentato(int totale) {
        return new AccumuloAumentato(totale);
    }

    static EventoPartita penalitaAccettata(Giocatore giocatore) {
        return new PenalitaAccettata(giocatore.getNome());
    }

    // ------------------------------------------------------------------
    // Legend (Step 6)
    // ------------------------------------------------------------------

    public static EventoPartita abilitaUsata(Giocatore giocatore) {
        return new AbilitaUsata(giocatore.getNome(), giocatore.getLegend());
    }

    /** La passiva del giocatore gli ha evitato {@code carteEvitate} carte di una pesca forzata. */
    static EventoPartita pescaRidotta(Giocatore giocatore, int carteEvitate) {
        return new PescaRidotta(giocatore.getNome(), giocatore.getLegend(), carteEvitate);
    }

    static EventoPartita bloccoEvitato(Giocatore giocatore) {
        return new BloccoEvitato(giocatore.getNome(), giocatore.getLegend());
    }

    public static EventoPartita giocatoreCongelato(Giocatore giocatore, Giocatore congelato) {
        return new GiocatoreCongelato(giocatore.getNome(), congelato.getNome());
    }

    static EventoPartita turnoCongelato(Giocatore giocatore) {
        return new TurnoCongelato(giocatore.getNome());
    }

    public static EventoPartita carteRegalate(Giocatore giocatore, Giocatore destinatario, int quantita) {
        return new CarteRegalate(giocatore.getNome(), destinatario.getNome(), quantita);
    }

    /** Il giocatore ha tenuto una carta pescata e ne ha rimesse {@code rimesse} in fondo al mazzo. */
    public static EventoPartita cartaScelta(Giocatore giocatore, int rimesse) {
        return new CartaScelta(giocatore.getNome(), rimesse);
    }
}
