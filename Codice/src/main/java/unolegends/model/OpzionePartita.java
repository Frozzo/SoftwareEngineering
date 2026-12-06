package unolegends.model;

import unolegends.model.legend.Legend;

/**
 * Regole opzionali che si possono aggiungere a una modalità di gioco dal menu.
 *
 * <p>
 * È un enum di soli dati: cosa cambia concretamente un'opzione lo decide
 * {@link RegoleDiGioco} quando sceglie le strategie
 * ({@link RegoleDiGioco#standard(java.util.Set)}).
 * Nella {@link ConfigurazionePartita} le opzioni stanno in un {@code Set},
 * quindi
 * aggiungerne una non aggiunge campi.
 * </p>
 *
 * <p>
 * Nome e descrizione dell'opzione sono dati fissi dell'opzione, come il nome di
 * un {@link Colore}: il costruttore li chiede, quindi un'opzione nuova non
 * compila
 * finché non li ha.
 * </p>
 *
 * <p>
 * Contiene solo le opzioni già implementate, così il menu non offre scelte che
 * non fanno nulla.
 * </p>
 */
public enum OpzionePartita {
    /**
     * Chi finisce le carte esce e si continua finché resta un solo giocatore: alla
     * fine c'è la classifica.
     */
    ENDLESS("Endless",
            "chi finisce le carte esce e si continua fino all'ultimo, poi si stila la classifica"
                    + " (almeno " + ConfigurazionePartita.MIN_GIOCATORI_ENDLESS + " giocatori)"),

    STACKING("Stacking",
            "a una carta di pesca si puo rispondere con una carta di pesca di valore uguale"
                    + " o superiore (+2 su +2, +4 su +2 o su +4): le carte si accumulano e chi non risponde"
                    + " le pesca tutte e perde il turno"),

    LEGEND("Legend",
            "ogni giocatore sceglie un Legend diverso, con un'abilita passiva sempre attiva"
                    + " e un'abilita attiva da usare a inizio turno (poi va ricaricata)"),

    /** Eliminazione immediata per chi raggiunge 25 o più carte in mano (Mercy rule). */
    MERCY_RULE("Mercy Rule",
            "chi raggiunge " + RegoleFactory.SOGLIA_ELIMINAZIONE_NO_MERCY
                    + " o piu carte in mano viene eliminato (tipica di No Mercy, attivabile anche in Standard)");

    private final String nome;
    private final String descrizione;

    OpzionePartita(String nome, String descrizione) {
        this.nome = nome;
        this.descrizione = descrizione;
    }

    public String getNome() {
        return nome;
    }

    public String getDescrizione() {
        return descrizione;
    }
}
