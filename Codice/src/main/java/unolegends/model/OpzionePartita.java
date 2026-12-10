package unolegends.model;

public enum OpzionePartita {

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
