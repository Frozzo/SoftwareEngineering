package unolegends.model.legend;

import java.util.Objects;

import unolegends.model.Colore;
import unolegends.model.ModalitaDiGioco;
import unolegends.model.OriginePesca;
import unolegends.model.ValoreCarta;
import unolegends.model.effetti.EffettoArcobaleno;
import unolegends.model.effetti.EffettoCongela;
import unolegends.model.effetti.EffettoPescaBersaglio;
import unolegends.model.effetti.EffettoRegalaCarte;
import unolegends.model.effetti.EffettoScambiaMano;
import unolegends.model.effetti.EffettoTurnoExtra;
import unolegends.model.effetti.Ieffetto;

/**
 * Catalogo dei Legend (Step 6): ogni valore è una <b>coppia fissa</b> passiva +
 * attiva, con il cooldown dell'attiva.
 *
 * <p>È un enum di soli dati, come {@link ModalitaDiGioco}: una "tabella" con una riga
 * per Legend. Il comportamento sta nelle classi che la tabella collega
 * ({@link IPassiva} e {@link Ieffetto}). I Legend sono un elenco deciso a tavolino (6,
 * quanti i giocatori massimi), quindi un enum basta e il menu li elenca da solo; una
 * factory o un registro di classi darebbe più struttura per un elenco piccolo e chiuso.</p>
 *
 * <p><b>Nomi e descrizioni.</b> Il nome di un Legend, della sua passiva e della sua
 * abilità sono dati del Legend, che non cambiano: stanno qui come campi, come il nome
 * di un {@link Colore} o l'etichetta di un {@link ValoreCarta}. Il costruttore li
 * chiede tutti, quindi aggiungendo un Legend il compilatore obbliga a scriverli
 * (la stessa garanzia che davano gli {@code switch} esaustivi del controller). Le
 * <b>frasi</b> composte (messaggi degli eventi, testo del menu) restano al controller.</p>
 *
 * <p>Passive ed effetti non hanno stato, quindi ogni valore ne tiene un'istanza
 * condivisa. Lo stato di un giocatore (la ricarica dell'abilità) sta in
 * {@link AbilitaAttiva}, creata per ogni giocatore da {@link #creaAbilitaAttiva()}.</p>
 *
 * <p>I cooldown sono un primo valore, da bilanciare giocando (Step 7): le abilità
 * più forti (Scambia mazzo, Congela) hanno il cooldown più lungo.</p>
 */
public enum Legend {
    ROCCIA("La Roccia",
            "Roccia", "un +2 da solo non ha effetto su di lui: non pesca e non salta il turno;"
                    + " un accumulo dello stacking lo subisce come tutti",
            "Il Castigatore", "un giocatore a scelta pesca 4 carte",
            new PassivaRoccia(), new EffettoPescaBersaglio(4, OriginePesca.CASTIGATORE), 4),

    MERCANTE("Il Mercante",
            "Salesman", "a ogni penalita di pesca pesca una carta in meno, tranne che con la roulette",
            "Gifted card", "regala 2 carte a caso della propria mano a un giocatore a scelta; servono almeno 4 carte",
            new PassivaSalesman(), new EffettoRegalaCarte(2), 3),

    FANTASMA("Il Fantasma",
            "Ghost", "non puo essere scelto come bersaglio da carte e abilita",
            "Scambia mazzo", "scambia la propria mano con un giocatore a scelta che ha piu di una carta",
            new PassivaGhost(), EffettoScambiaMano.abilitaScambiaMazzo(), 5),

    DALTONICO("Il Daltonico",
            "Daltonismo", "puo giocare carte rosse sul verde e carte verdi sul rosso",
            "Arcobaleno", "per questo turno si puo giocare qualsiasi carta, anche se non e compatibile",
            new PassivaDaltonico(), new EffettoArcobaleno(), 4),

    FREEZER("Il Freezer",
            "Pelle di ghiaccio", "la carta Blocca non ha effetto su di lui",
            "Congela", "un giocatore a scelta salta il suo prossimo turno e intanto e come se non ci fosse",
            new PassivaPelleDiGhiaccio(), new EffettoCongela(1), 5),

    ACROBATA("L'Acrobata",
            "Doppia pesca", "quando pesca pesca 2 carte, ne tiene una e rimette l'altra in fondo al mazzo;"
                    + " solo nella partita Standard",
            "Double card", "dopo questo turno se ne gioca subito un altro",
            new PassivaDoppiaPesca(), new EffettoTurnoExtra(), 4);

    private final String nome;
    private final String nomePassiva;
    private final String descrizionePassiva;
    private final String nomeAbilita;
    private final String descrizioneAbilita;
    private final IPassiva passiva;
    private final Ieffetto effettoAttivo;
    private final int cooldown;

    Legend(String nome, String nomePassiva, String descrizionePassiva, String nomeAbilita,
           String descrizioneAbilita,
           IPassiva passiva, Ieffetto effettoAttivo, int cooldown) {
        this.nome = Objects.requireNonNull(nome);
        this.nomePassiva = Objects.requireNonNull(nomePassiva);
        this.descrizionePassiva = Objects.requireNonNull(descrizionePassiva);
        this.nomeAbilita = Objects.requireNonNull(nomeAbilita);
        this.descrizioneAbilita = Objects.requireNonNull(descrizioneAbilita);
        this.passiva = Objects.requireNonNull(passiva);
        this.effettoAttivo = Objects.requireNonNull(effettoAttivo);
        this.cooldown = cooldown;
    }

    /** Nome del Legend mostrato all'utente (es. "La Roccia"); il menu lo usa anche per riconoscere la scelta. */
    public String getNome() {
        return nome;
    }

    public String getNomePassiva() {
        return nomePassiva;
    }

    public String getDescrizionePassiva() {
        return descrizionePassiva;
    }

    public String getNomeAbilita() {
        return nomeAbilita;
    }

    /**
     * Cosa fa l'abilità, in forma impersonale: la stessa frase serve al menu (chi sceglie
     * il Legend) e al messaggio dell'evento quando qualcuno la usa (tutti i giocatori).
     */
    public String getDescrizioneAbilita() {
        return descrizioneAbilita;
    }

    public IPassiva getPassiva() {
        return passiva;
    }

    /** Turni del possessore che servono per riusare l'abilità attiva. */
    public int getCooldown() {
        return cooldown;
    }

    /** Nuova abilità attiva, pronta, per un giocatore che ha scelto questo Legend. */
    public AbilitaAttiva creaAbilitaAttiva() {
        return new AbilitaAttiva(effettoAttivo, cooldown);
    }
}
