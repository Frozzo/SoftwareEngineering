package unolegends.controller;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import unolegends.model.EventoPartita;
import unolegends.model.Partita;

/**
 * GRASP Controller (Facade) del caso d'uso <b>Gioca turno</b>: il punto di ingresso
 * della UI durante una partita.
 *
 * <p>La partita si crea dal setup, {@link ImpostazioniPartita#avviaPartita}: un
 * controller per caso d'uso. Questa classe riceve i comandi della UI e li inoltra a
 * {@link Partita}, che li valida; ogni comando restituisce se è stato accettato.</p>
 *
 * <p>Verso la UI restituisce solo dati di presentazione, preparati da due classi di
 * supporto del package (Pure Fabrication):</p>
 * <ul>
 *   <li>{@link ConvertitoreStato} costruisce lo {@link StatoPartitaDto} ({@link #richiediStato()});</li>
 *   <li>{@link DescrittoreEventi} racconta gli {@link EventoPartita} con una frase
 *       ({@link #prelevaMessaggi()}).</li>
 * </ul>
 * <p>Il model non compone frasi (ha solo i nomi e le descrizioni fisse delle sue
 * entità, come il nome di un Legend) e la UI non importa il model.</p>
 */
public class UnoLegendsGame {
    private final Partita partita;
    private final ConvertitoreStato convertitore;

    /** Lo crea {@link ImpostazioniPartita#avviaPartita}, a partita già iniziata. */
    UnoLegendsGame(Partita partita) {
        this.partita = Objects.requireNonNull(partita, "partita non puo essere null");
        this.convertitore = new ConvertitoreStato(partita);
    }

    /**
     * Restituisce alla UI uno snapshot già convertito in dati di presentazione.
     */
    public StatoPartitaDto richiediStato() {
        return convertitore.converti();
    }

    /**
     * Preleva gli eventi accaduti dall'ultima chiamata e li traduce in messaggi
     * da stampare. La UI la chiama a ogni giro del suo ciclo.
     */
    public List<String> prelevaMessaggi() {
        return partita.prelevaEventi().stream()
                .map(DescrittoreEventi::descrivi)
                .collect(Collectors.toList());
    }

    // ------------------------------------------------------------------
    // Comandi: li valida la partita, qui si inoltrano soltanto
    // ------------------------------------------------------------------

    /**
     * Inoltra al dominio il tentativo di giocata. Se la carta richiede un input,
     * la partita passa in fase di attesa: la UI lo scopre rileggendo lo stato e
     * risponde con {@link #rispondiInput(String)}.
     *
     * @return true se la giocata è stata accettata
     */
    public boolean giocaCarta(int indiceCarta) {
        return partita.giocaCarta(indiceCarta);
    }

    /**
     * Inoltra la risposta a qualunque richiesta di input in attesa (colore di un
     * jolly o della carta iniziale, bersaglio di una carta o di un'abilità, carta da
     * tenere con la Doppia pesca).
     *
     * @return true se la risposta è stata accettata
     */
    public boolean rispondiInput(String risposta) {
        return partita.rispondiInput(risposta);
    }

    /**
     * Inoltra l'esito della finestra UNO. L'eventuale penalità viene comunicata
     * dagli eventi ({@link #prelevaMessaggi()}).
     *
     * @return true se il comando è stato accettato
     */
    public boolean completaDichiarazioneUno(boolean unoDichiarato) {
        return partita.completaDichiarazioneUno(unoDichiarato);
    }

    /**
     * Inoltra il comando di pesca alla partita e restituisce se è stato accettato
     * secondo lo stato corrente (per esempio, non si può pescare due volte di seguito).
     */
    public boolean pescaCarta() {
        return partita.pescaCarta();
    }

    /**
     * Inoltra la richiesta di passaggio turno; Partita controlla se il passaggio
     * è consentito e aggiorna lo stato del turno.
     */
    public boolean passaTurno() {
        return partita.passaTurno();
    }

    /**
     * Inoltra la scelta di non rispondere allo stacking: il giocatore pesca tutte
     * le carte accumulate e perde il turno. La pesca viene comunicata dagli eventi.
     *
     * @return true se il comando è stato accettato (c'era un accumulo a cui rispondere)
     */
    public boolean accettaPenalita() {
        return partita.accettaPenalita();
    }

    /**
     * Inoltra l'uso dell'abilità attiva del giocatore di turno (Step 6). Se l'abilità
     * chiede un bersaglio, la partita passa in fase di attesa e la UI risponde con
     * {@link #rispondiInput(String)}, come per una carta.
     *
     * @return true se il comando è stato accettato
     */
    public boolean usaAbilita() {
        return partita.usaAbilita();
    }
}
