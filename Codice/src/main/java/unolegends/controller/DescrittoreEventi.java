package unolegends.controller;

import java.util.Locale;

import unolegends.model.EventoPartita;
import unolegends.model.OriginePesca;

/**
 * Racconta gli {@link EventoPartita} del model con una frase per l'utente.
 *
 * <p>GRASP <b>Pure Fabrication</b>: il model registra <i>cosa</i> è successo tramite
 * record coesi nella gerarchia sigillata {@link EventoPartita}, questa classe decide
 * <i>come</i> raccontarlo. Visibile solo nel package {@code controller}.</p>
 *
 * <p>Gli {@code switch} sono esaustivi grazie a {@code sealed interface EventoPartita}:
 * aggiungendo un nuovo evento o un'{@link OriginePesca}, il compilatore obbliga a
 * gestirne anche la frase.</p>
 */
final class DescrittoreEventi {
    private DescrittoreEventi() {
    }

    /** Frase che racconta l'evento. */
    static String descrivi(EventoPartita evento) {
        return switch (evento) {
            case EventoPartita.PescaVolontaria e -> e.cartePescate() == 0
                    ? e.nomeGiocatore() + " non pesca nulla: mazzo e scarti sono esauriti."
                    : e.nomeGiocatore() + " pesca " + descriviNumeroCarte(e.cartePescate()) + ".";
            case EventoPartita.PescaForzata e -> e.cartePescate() == 0
                    ? e.nomeGiocatore() + " non pesca nessuna carta" + descriviOrigine(e.origine()) + "."
                    : e.nomeGiocatore() + " pesca " + descriviNumeroCarte(e.cartePescate())
                            + descriviOrigine(e.origine()) + ".";
            case EventoPartita.TurnoSaltato e -> e.nomeGiocatore() + " salta il turno.";
            case EventoPartita.SensoInvertito e  -> e.nomeGiocatore() + " inverte il senso di gioco.";
            case EventoPartita.ColoreScelto e -> e.nomeGiocatore() + " sceglie il colore "
                    + e.colore().getNome().toLowerCase(Locale.ROOT) + ".";
            case EventoPartita.UnoDichiarato e -> e.nomeGiocatore() + " dichiara UNO!";
            case EventoPartita.GiocatoreTerminato e -> e.nomeGiocatore()
                    + " ha finito le carte: si classifica al posto n. " + e.posizione() + "!";
            case EventoPartita.GiocatoreEliminato e -> e.nomeGiocatore()
                    + " e eliminato: le sue carte tornano nel mazzo.";
            case EventoPartita.ManiScambiate e -> e.nomeGiocatore()
                    + " scambia la mano con " + e.altroGiocatore() + ".";
            case EventoPartita.ManiPassate e -> e.nomeGiocatore()
                    + " gioca lo 0: tutti passano la mano al giocatore successivo.";
            case EventoPartita.CarteScartate e -> e.carteScartate() == 0
                    ? e.nomeGiocatore() + " non ha altre carte di colore "
                            + e.colore().getNome().toLowerCase(Locale.ROOT) + " da scartare."
                    : e.nomeGiocatore() + " scarta " + descriviNumeroCarte(e.carteScartate()) + " di colore "
                            + e.colore().getNome().toLowerCase(Locale.ROOT) + ".";
            case EventoPartita.TurnoExtra e -> "Tutti saltano il turno: " + e.nomeGiocatore() + " gioca ancora.";
            case EventoPartita.AccumuloAumentato e -> "Stacking: l'accumulo sale a "
                    + descriviNumeroCarte(e.totaleCarte()) + ".";
            case EventoPartita.PenalitaAccettata e -> e.nomeGiocatore()
                    + " non risponde allo stacking e accetta la penalita.";
            case EventoPartita.AbilitaUsata e -> e.nomeGiocatore() + " (" + e.legend().getNome() + ") usa l'abilita "
                    + e.legend().getNomeAbilita() + ": " + e.legend().getDescrizioneAbilita() + ".";
            case EventoPartita.PescaRidotta e -> "Passiva " + e.legend().getNomePassiva() + ": "
                    + e.nomeGiocatore() + " evita " + descriviNumeroCarte(e.carteEvitate()) + ".";
            case EventoPartita.BloccoEvitato e -> "Passiva " + e.legend().getNomePassiva()
                    + ": il Blocca non ha effetto su " + e.nomeGiocatore() + ".";
            case EventoPartita.GiocatoreCongelato e -> e.nomeGiocatore() + " congela " + e.bersaglioCongelato()
                    + ": saltera il suo prossimo turno.";
            case EventoPartita.TurnoCongelato e -> e.nomeGiocatore() + " e congelato e salta il turno.";
            case EventoPartita.CarteRegalate e -> e.nomeGiocatore() + " regala "
                    + descriviNumeroCarte(e.carteRegalate()) + " a " + e.destinatario() + ".";
            case EventoPartita.CartaScelta e -> e.nomeGiocatore() + " tiene una carta e ne rimette "
                    + e.carteRimesseNelMazzo() + " in fondo al mazzo.";
        };
    }

    private static String descriviNumeroCarte(int quantita) {
        return quantita == 1 ? "1 carta" : quantita + " carte";
    }

    private static String descriviOrigine(OriginePesca origine) {
        return switch (origine) {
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
