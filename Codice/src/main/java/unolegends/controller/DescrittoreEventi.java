package unolegends.controller;

import unolegends.model.EventoPartita;
import unolegends.model.OriginePesca;

/**
 * Racconta gli {@link EventoPartita} del model con una frase per l'utente.
 *
 * <p>GRASP <b>Pure Fabrication</b>: il model registra <i>cosa</i> è successo (tipo
 * dell'evento e dati), questa classe decide <i>come</i> raccontarlo. Prima stava dentro
 * {@link UnoLegendsGame}; separata, chi cerca "come si dice questo evento" sa dove
 * guardare e il controller resta un punto di ingresso. Visibile solo nel package
 * {@code controller}.</p>
 *
 * <p>Gli {@code switch} sono esaustivi: aggiungendo un {@code TipoEvento} o un'
 * {@link OriginePesca} il compilatore obbliga a scrivere anche la frase. I nomi fissi
 * (Legend, passiva, abilità) li fornisce il {@link unolegends.model.Legend}; qui si
 * compone solo la frase.</p>
 */
final class DescrittoreEventi {
    private DescrittoreEventi() {
    }

    /** Frase che racconta l'evento. */
    static String descrivi(EventoPartita evento) {
        String giocatore = evento.nomeGiocatore();
        return switch (evento.tipo()) {
            case PESCA_VOLONTARIA -> evento.quantita() == 0
                    ? giocatore + " non pesca nulla: mazzo e scarti sono esauriti."
                    : giocatore + " pesca " + descriviNumeroCarte(evento.quantita()) + ".";
            case PESCA_FORZATA -> evento.quantita() == 0
                    ? giocatore + " non pesca nessuna carta" + descriviOrigine(evento.origine()) + "."
                    : giocatore + " pesca " + descriviNumeroCarte(evento.quantita())
                            + descriviOrigine(evento.origine()) + ".";
            case TURNO_SALTATO -> giocatore + " salta il turno.";
            case SENSO_INVERTITO -> "Il senso di gioco si inverte.";
            case COLORE_SCELTO -> giocatore + " sceglie il colore "
                    + evento.colore().formatta(evento.colore().getNome()) + ".";
            case UNO_DICHIARATO -> giocatore + " dichiara UNO!";
            case GIOCATORE_TERMINATO -> giocatore + " ha finito le carte: si classifica al posto n. " + evento.quantita() + "!";
            case GIOCATORE_ELIMINATO -> giocatore + " e eliminato: le sue carte tornano nel mazzo.";
            case MANI_SCAMBIATE -> giocatore + " scambia la mano con " + evento.altroGiocatore() + ".";
            case MANI_PASSATE -> giocatore + " gioca lo 0: tutti passano la mano al giocatore successivo.";
            case CARTE_SCARTATE -> evento.quantita() == 0
                    ? giocatore + " non ha altre carte di colore " + evento.colore().getNome().toLowerCase() + " da scartare."
                    : giocatore + " scarta " + descriviNumeroCarte(evento.quantita()) + " di colore "
                            + evento.colore().formatta(evento.colore().getNome().toLowerCase()) + ".";
            case TURNO_EXTRA -> "Tutti saltano il turno: " + giocatore + " gioca ancora.";
            case ACCUMULO_AUMENTATO -> "Stacking: l'accumulo sale a " + descriviNumeroCarte(evento.quantita()) + ".";
            // Le carte pescate le racconta subito dopo l'evento PESCA_FORZATA.
            case PENALITA_ACCETTATA -> giocatore + " non risponde allo stacking e accetta la penalita.";
            // La descrizione dell'abilità è impersonale apposta: va bene sia nel menu sia qui.
            case ABILITA_USATA -> giocatore + " (" + evento.legend().getNome() + ") usa l'abilita "
                    + evento.legend().getNomeAbilita() + ": " + evento.legend().getDescrizioneAbilita() + ".";
            case PESCA_RIDOTTA -> "Passiva " + evento.legend().getNomePassiva() + ": " + giocatore + " evita "
                    + descriviNumeroCarte(evento.quantita()) + ".";
            case BLOCCO_EVITATO -> "Passiva " + evento.legend().getNomePassiva() + ": il Blocca non ha effetto su "
                    + giocatore + ".";
            case GIOCATORE_CONGELATO -> giocatore + " congela " + evento.altroGiocatore()
                    + ": saltera il suo prossimo turno.";
            case TURNO_CONGELATO -> giocatore + " e congelato e salta il turno.";
            case CARTE_REGALATE -> giocatore + " regala " + descriviNumeroCarte(evento.quantita())
                    + " a " + evento.altroGiocatore() + ".";
            case CARTA_SCELTA -> giocatore + " tiene una carta e ne rimette " + evento.quantita()
                    + " in fondo al mazzo.";
        };
    }

    private static String descriviNumeroCarte(int quantita) {
        return quantita == 1 ? "1 carta" : quantita + " carte";
    }

    private static String descriviOrigine(OriginePesca origine) {
        return switch (origine) {
            case VOLONTARIA -> "";
            case PIU_DUE -> " per un +2";
            case PIU_QUATTRO -> " per un +4";
            case PENALITA_UNO -> " di penalita: UNO non dichiarato";
            case PIU_SEI -> " per un +6";
            case PIU_DIECI -> " per un +10";
            case ROULETTE -> " con la roulette";
            case ACCUMULO -> " accumulate con lo stacking";
            case CASTIGATORE -> " per Il Castigatore";
        };
    }
}
