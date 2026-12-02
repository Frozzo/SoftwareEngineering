package unolegends.controller;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import unolegends.model.Accumulo;
import unolegends.model.Carta;
import unolegends.model.Colore;
import unolegends.model.FaseTurno;
import unolegends.model.Giocatore;
import unolegends.model.Partita;
import unolegends.model.RichiestaInput;
import unolegends.model.TipoRichiesta;
import unolegends.model.legend.AbilitaAttiva;

/**
 * Costruisce lo {@link StatoPartitaDto} a partire da una {@link Partita}: è l'unico punto
 * in cui il model diventa dati di presentazione.
 *
 * <p>GRASP <b>Pure Fabrication</b>: la conversione non è un concetto del dominio, e
 * lasciarla in {@link UnoLegendsGame} mescolava due responsabilità (ricevere i comandi
 * della UI e preparare ciò che la UI mostra). Separata, il controller resta un semplice
 * punto di ingresso e questa classe ha un solo motivo per cambiare: un dato nuovo da
 * mostrare. Visibile solo nel package {@code controller}: la UI non la conosce.</p>
 *
 * <p>Qui si scrivono anche le frasi delle richieste di input: il model indica solo il
 * {@link TipoRichiesta}.</p>
 *
 * <p>Attenzione: la GUI riconosce lo stato di un giocatore dal testo ("eliminato",
 * "terminato al posto n. ..."). Cambiare quelle frasi in {@link #descriviStato}
 * richiede di controllare anche la GUI.</p>
 */
final class ConvertitoreStato {
    private final Partita partita;

    ConvertitoreStato(Partita partita) {
        this.partita = Objects.requireNonNull(partita, "partita non puo essere null");
    }

    /** Snapshot della partita, già convertito in dati di presentazione. */
    StatoPartitaDto converti() {
        Colore coloreAttuale = partita.getColoreAttuale();
        return new StatoPartitaDto(
                convertiFase(partita.getFase()),
                partita.getNomeGiocatoreAttivo(),
                convertiMano(),
                convertiCartaInCima(partita.getPilaDegliScarti().getCartaInCima(), coloreAttuale),
                convertiCarta(partita.getCartaAppenaPescata(), false),
                convertiRichiesta(partita.getRichiestaInputInAttesa()),
                convertiGiocatori(),
                partita.isSensoOrario(),
                partita.getClassifica().stream().map(Giocatore::getNome).toList(),
                convertiAccumulo(partita.getAccumulo()),
                abilitaDisponibile(),
                coloreAttuale == null || coloreAttuale == Colore.NERO ? null : coloreAttuale.getNome(),
                partita.getNumeroCarteNelMazzo());
    }

    /**
     * Mano del giocatore di turno. Per ogni carta dice anche se adesso si può giocare:
     * lo decidono le regole ({@link Partita#isCartaGiocabile}), il controller lo chiede
     * solo nelle fasi in cui {@code giocaCarta} è ammesso, così la UI può evidenziare
     * le carte senza conoscere le regole.
     */
    private List<StatoPartitaDto.Carta> convertiMano() {
        FaseTurno fase = partita.getFase();
        boolean siPuoGiocare = fase == FaseTurno.NORMALE || fase == FaseTurno.POST_PESCA
                || fase == FaseTurno.RISPOSTA_STACKING;
        Giocatore attivo = partita.getGiocatori().get(partita.getIndiceGiocatoreAttivo());
        return partita.getManoGiocatoreAttivo().stream()
                .map(c -> convertiCarta(c, siPuoGiocare && partita.isCartaGiocabile(attivo, c)))
                .collect(Collectors.toList());
    }

    /** Nome dell'abilità che il giocatore di turno può usare ora, oppure null. */
    private String abilitaDisponibile() {
        if (!partita.isAbilitaUsabile()) {
            return null;
        }
        return partita.getGiocatori().get(partita.getIndiceGiocatoreAttivo()).getLegend().getNomeAbilita();
    }

    private static StatoPartitaDto.Accumulo convertiAccumulo(Accumulo accumulo) {
        return accumulo == null
                ? null
                : new StatoPartitaDto.Accumulo(accumulo.totale(), accumulo.valoreUltimaCarta());
    }

    private List<StatoPartitaDto.Giocatore> convertiGiocatori() {
        String nomeAttivo = partita.getNomeGiocatoreAttivo();
        boolean partitaInCorso = partita.getFase() != FaseTurno.TERMINATA;
        return partita.getGiocatori().stream()
                .map(g -> new StatoPartitaDto.Giocatore(g.getNome(), g.getMano().size(), descriviStato(g),
                        partitaInCorso && g.getNome().equals(nomeAttivo),
                        g.getLegend() == null ? null : g.getLegend().getNome(),
                        ricarica(g.getAbilitaAttiva())))
                .toList();
    }

    private static int ricarica(AbilitaAttiva abilita) {
        return abilita == null ? 0 : abilita.getTurniDiRicarica();
    }

    private String descriviStato(Giocatore giocatore) {
        return switch (giocatore.getStato()) {
            case IN_GIOCO -> giocatore.isCongelato() ? "congelato" : "in gioco";
            case TERMINATO -> "terminato al posto n. " + (partita.getGiocatoriTerminati().indexOf(giocatore) + 1);
            case ELIMINATO -> "eliminato";
        };
    }

    private static StatoPartitaDto.Fase convertiFase(FaseTurno fase) {
        return switch (fase) {
            case NORMALE -> StatoPartitaDto.Fase.NORMALE;
            case POST_PESCA -> StatoPartitaDto.Fase.POST_PESCA;
            case ATTESA_INPUT -> StatoPartitaDto.Fase.ATTESA_INPUT;
            case ATTESA_UNO -> StatoPartitaDto.Fase.ATTESA_UNO;
            case RISPOSTA_STACKING -> StatoPartitaDto.Fase.RISPOSTA_STACKING;
            case TERMINATA -> StatoPartitaDto.Fase.TERMINATA;
        };
    }

    /**
     * Converte una carta nel DTO, preservando null quando non esiste una carta da
     * visualizzare.
     */
    private static StatoPartitaDto.Carta convertiCarta(Carta carta, boolean giocabile) {
        return carta == null
                ? null
                : new StatoPartitaDto.Carta(carta.getValoreCarta().getValore(), carta.getColore().getNome(),
                        carta.getDescrizioneBreve(), giocabile);
    }

    /**
     * Carta in cima agli scarti: nel testo un jolly nero viene mostrato con il colore
     * scelto; il colore della carta resta "Nero" (la GUI mostra il colore scelto a
     * parte, con {@code coloreAttuale}). Da quando le carte sono un'unica classe basta
     * guardare il colore, senza {@code instanceof}.
     */
    private static StatoPartitaDto.Carta convertiCartaInCima(Carta carta, Colore coloreAttuale) {
        if (carta == null) {
            return null;
        }
        String testo = carta.getColore() == Colore.NERO && coloreAttuale != null && coloreAttuale != Colore.NERO
                ? carta.getDescrizioneBreve(coloreAttuale)
                : carta.getDescrizioneBreve();
        return new StatoPartitaDto.Carta(carta.getValoreCarta().getValore(), carta.getColore().getNome(),
                testo, false);
    }

    /**
     * Converte la richiesta del model nel DTO, scrivendo qui la frase da mostrare:
     * il model indica solo il {@link TipoRichiesta}.
     */
    private static StatoPartitaDto.Richiesta convertiRichiesta(RichiestaInput richiesta) {
        return richiesta == null
                ? null
                : new StatoPartitaDto.Richiesta(messaggioPer(richiesta.getTipo()), richiesta.getOpzioni());
    }

    private static String messaggioPer(TipoRichiesta tipo) {
        return switch (tipo) {
            case SCELTA_COLORE -> "Scegli il colore da assegnare alla carta:";
            case SCELTA_GIOCATORE -> "Scegli il giocatore bersaglio:";
            case SCELTA_CARTA -> "Doppia pesca: scegli la carta da tenere (l'altra torna in fondo al mazzo):";
        };
    }
}
