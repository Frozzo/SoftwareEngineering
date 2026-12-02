package unolegends.model;

import java.util.Objects;

import unolegends.model.legend.Legend;

/**
 * Regole opzionali che si possono aggiungere a una modalità di gioco dal menu.
 *
 * <p>È un enum di soli dati: cosa cambia concretamente un'opzione lo decide
 * {@link RegoleDiGioco} quando sceglie le strategie ({@link RegoleDiGioco#standard(java.util.Set)}).
 * Nella {@link ConfigurazionePartita} le opzioni stanno in un {@code Set}, quindi
 * aggiungerne una non aggiunge campi.</p>
 *
 * <p>Nome e descrizione dell'opzione sono dati fissi dell'opzione, come il nome di
 * un {@link Colore}: il costruttore li chiede, quindi un'opzione nuova non compila
 * finché non li ha.</p>
 *
 * <p>Contiene solo le opzioni già implementate, così il menu non offre scelte che
 * non fanno nulla.</p>
 */
public enum OpzionePartita {
    /** Chi finisce le carte esce e si continua finché resta un solo giocatore: alla fine c'è la classifica. */
    ENDLESS("Endless",
            "chi finisce le carte esce e si continua fino all'ultimo, poi si stila la classifica"
                    + " (almeno " + ConfigurazionePartita.MIN_GIOCATORI_ENDLESS + " giocatori)"),
    /**
     * Stacking (Step 5): a una carta di pesca si risponde con una carta di pesca di
     * valore uguale o superiore; le carte si accumulano e chi non risponde le pesca
     * tutte. Configurabile nella partita normale, obbligatoria in No Mercy.
     */
    STACKING("Stacking",
            "a una carta di pesca si puo rispondere con una carta di pesca di valore uguale"
                    + " o superiore (+2 su +2, +4 su +2 o su +4): le carte si accumulano e chi non risponde"
                    + " le pesca tutte e perde il turno"),
    /**
     * Legend (Step 6): ogni giocatore sceglie un {@link Legend} diverso, con
     * un'abilità passiva e una attiva. Configurabile in entrambe le modalità. A
     * differenza delle altre opzioni non cambia le regole di tutti: cambia i
     * giocatori, quindi la legge {@link ConfigurazionePartita} (che chiede un Legend a
     * testa) e non {@link RegoleDiGioco}.
     */
    LEGEND("Legend",
            "ogni giocatore sceglie un Legend diverso, con un'abilita passiva sempre attiva"
                    + " e un'abilita attiva da usare a inizio turno (poi va ricaricata)");

    private final String nome;
    private final String descrizione;

    OpzionePartita(String nome, String descrizione) {
        this.nome = Objects.requireNonNull(nome);
        this.descrizione = Objects.requireNonNull(descrizione);
    }

    /** Nome mostrato nel menu; il menu lo usa anche per riconoscere la scelta. */
    public String getNome() {
        return nome;
    }

    /** Spiegazione da mostrare prima di chiedere se attivare l'opzione. */
    public String getDescrizione() {
        return descrizione;
    }
}
