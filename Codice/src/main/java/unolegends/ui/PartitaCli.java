package unolegends.ui;

import java.io.IOException;
import java.util.List;

import unolegends.controller.StatoPartitaDto;
import unolegends.controller.UnoLegendsGame;
import unolegends.model.Accumulo;
import unolegends.model.Carta;
import unolegends.model.Giocatore;

/**
 * Partita in corso nella CLI: il caso d'uso "Gioca turno" in versione testuale,
 * gemello di {@code PannelloTavolo} della GUI.
 *
 * <p>A ogni giro del ciclo stampa i messaggi degli eventi, rilegge lo stato e fa un
 * unico {@code switch} esaustivo sulla fase: la fase la decide il model, la CLI non la
 * deduce da altri dati e sceglie solo come presentarla. I comandi passano tutti da
 * {@link UnoLegendsGame}; se uno viene rifiutato lo si dice e il ciclo ripropone la
 * stessa fase. La CLI non conosce le regole: quali carte e abilità si possono usare lo
 * dice il DTO o lo decide il model rifiutando il comando.</p>
 */
final class PartitaCli {
    private static final int SECONDI_PER_UNO = 5;

    private final UnoLegendsGame controller;
    private final InputConsole input;

    PartitaCli(UnoLegendsGame controller, InputConsole input) {
        this.controller = controller;
        this.input = input;
    }

    void gioca() throws IOException {
        System.out.println();
        System.out.println("Puoi giocare una carta dalla mano oppure pescare; dopo la pesca puoi giocare una carta o passare.");
        System.out.println("Le carte in mano sono numerate da 0 in poi e vengono mostrate come 'numero colore'.");
        System.out.println("Il sistema mostra automaticamente lo stato dopo ogni scelta.");
        System.out.println();
        boolean continua = true;
        while (continua) {
            controller.prelevaMessaggi().forEach(System.out::println);
            StatoPartitaDto stato = controller.richiediStato();
            // Switch esaustivo: una fase nuova nel DTO non compila finché non la si gestisce qui.
            continua = switch (stato.fase()) {
                case TERMINATA -> {
                    mostraClassifica(stato);
                    yield false;
                }
                case ATTESA_INPUT -> {
                    rispondiARichiesta(stato);
                    yield true;
                }
                case ATTESA_UNO -> {
                    controller.completaDichiarazioneUno(attendiDichiarazioneUno());
                    System.out.println();
                    yield true;
                }
                case RISPOSTA_STACKING -> turnoRispostaStacking(stato);
                case POST_PESCA -> turnoDopoPesca(stato);
                case NORMALE -> turnoNormale(stato);
            };
        }
    }

    // ------------------------------------------------------------------
    // Una funzione per fase. Quelle che restituiscono boolean danno false
    // se il giocatore ha scelto di uscire.
    // ------------------------------------------------------------------

    /**
     * Inizio del turno: giocare, pescare, uscire o usare l'abilità del Legend. La voce
     * dell'abilità compare solo se il DTO dice che adesso è usabile.
     */
    private boolean turnoNormale(StatoPartitaDto stato) throws IOException {
        mostraStato(stato);
        String abilita = stato.abilitaDisponibile();
        System.out.println("Scegli:\n 0) gioca carta\n 1) pesca carta\n 2) esci"
                + (abilita == null ? "" : "\n 3) usa l'abilita " + abilita));
        String scelta = input.leggiScelta();
        switch (scelta) {
            case "0" -> chiediEGiocaCarta();
            case "1" -> {
                if (!controller.pescaCarta()) {
                    System.out.println("Pesca non consentita.");
                }
            }
            case "2" -> {
                return false;
            }
            case "3" -> {
                if (abilita == null) {
                    System.out.println("Comando non riconosciuto.");
                } else {
                    System.out.println(controller.usaAbilita() ? "Abilita usata." : "Abilita non utilizzabile ora.");
                }
            }
            default -> System.out.println("Comando non riconosciuto.");
        }
        return true;
    }

    /**
     * Stacking: rispondere con una carta di pesca di valore sufficiente oppure accettare
     * la penalità. La CLI mostra solo la soglia ricevuta nel DTO; se la carta scelta non
     * va bene la rifiuta il model.
     */
    private boolean turnoRispostaStacking(StatoPartitaDto stato) throws IOException {
        mostraStato(stato);
        StatoPartitaDto.Accumulo accumulo = stato.accumulo();
        System.out.println("Stacking in corso: " + accumulo.carteDaPescare() + " carte accumulate.");
        System.out.println("Puoi rispondere con una carta +" + accumulo.valoreMinimoRisposta()
                + " o superiore (di qualsiasi colore), oppure accettare e pescarle tutte.");
        System.out.println("Scegli:\n 0) rispondi con una carta\n 1) accetta la penalita\n 2) esci");
        String scelta = input.leggiScelta();
        switch (scelta) {
            case "0" -> chiediEGiocaCarta();
            case "1" -> {
                if (!controller.accettaPenalita()) {
                    System.out.println("Comando non consentito.");
                }
            }
            case "2" -> {
                return false;
            }
            default -> System.out.println("Comando non riconosciuto.");
        }
        return true;
    }

    /** Dopo una pesca volontaria: l'indice di una carta da giocare oppure 'p' per passare. */
    private boolean turnoDopoPesca(StatoPartitaDto stato) throws IOException {
        mostraStato(stato);
        if (stato.cartaAppenaPescata() != null) {
            System.out.println("Carta pescata: " + stato.cartaAppenaPescata().testo());
        }
        System.out.println("Scegli: indica l'indice della carta che vuoi giocare oppure 'p' per passare il turno.");
        String scelta = input.leggiScelta();
        if ("p".equalsIgnoreCase(scelta)) {
            System.out.println(controller.passaTurno() ? "Turno passato." : "Passaggio turno non consentito.");
            return true;
        }
        giocaCarta(scelta);
        return true;
    }

    /**
     * Unico punto che risponde alle richieste di input, qualunque sia la loro origine
     * (carta iniziale, jolly, bersaglio di una carta o di un'abilità, Doppia pesca).
     * L'indice lo controlla {@link InputConsole#scegliDaElenco}; se la risposta non va
     * bene per il model la richiesta resta aperta e il ciclo la ripropone.
     */
    private void rispondiARichiesta(StatoPartitaDto stato) throws IOException {
        System.out.println(stato.nomeGiocatoreAttivo() + ", rispondi:");
        StatoPartitaDto.Richiesta richiesta = stato.richiestaInput();
        String risposta;
        if (richiesta.opzioni().isEmpty()) {
            System.out.println(richiesta.messaggio());
            risposta = input.leggiScelta();
        } else {
            risposta = richiesta.opzioni().get(input.scegliDaElenco(richiesta.messaggio(), richiesta.opzioni()));
            System.out.println("Hai scelto: " + risposta);
        }
        if (!controller.rispondiInput(risposta)) {
            System.out.println("Risposta non valida. Riprova.");
        }
    }

    private boolean attendiDichiarazioneUno() throws IOException {
        System.out.print("Dichiara UNO entro " + SECONDI_PER_UNO + " secondi: ");
        String risposta = input.leggiRigaEntro(SECONDI_PER_UNO);
        return "uno".equalsIgnoreCase(risposta);
    }

    private void chiediEGiocaCarta() throws IOException {
        System.out.println("Digita l'indice della carta da giocare.");
        giocaCarta(input.leggiScelta());
    }

    /**
     * Se la carta richiede un input (per esempio un colore), la richiesta arriva al
     * prossimo giro del ciclo con la fase ATTESA_INPUT.
     */
    private void giocaCarta(String testoIndice) {
        Integer indiceCarta = InputConsole.comeIndice(testoIndice);
        if (indiceCarta == null) {
            System.out.println("Valore non valido.");
            return;
        }
        System.out.println(controller.giocaCarta(indiceCarta) ? "Carta giocata." : "Mossa non valida.");
    }

    // ------------------------------------------------------------------
    // Stampa dello stato
    // ------------------------------------------------------------------

    /** La mano è numerata da 0, così l'utente sceglie una carta con il suo indice. */
    private static void mostraStato(StatoPartitaDto stato) {
        System.out.println();
        System.out.println("Giocatori (senso " + (stato.sensoOrario() ? "orario" : "antiorario") + "):");
        for (StatoPartitaDto.Giocatore giocatore : stato.giocatori()) {
            System.out.println((giocatore.diTurno() ? " > " : "   ") + giocatore.nome()
                    + " - " + giocatore.numeroCarte() + (giocatore.numeroCarte() == 1 ? " carta" : " carte")
                    + " (" + giocatore.stato() + ")" + descriviLegend(giocatore));
        }
        System.out.println("Giocatore attivo: " + stato.nomeGiocatoreAttivo());
        System.out.println("Carta in cima: " + (stato.cartaInCima() == null ? "nessuna" : stato.cartaInCima().testo()));
        System.out.println("Mano:");
        List<StatoPartitaDto.Carta> mano = stato.mano();
        for (int i = 0; i < mano.size(); i++) {
            System.out.println(i + ") " + mano.get(i).testo());
        }
        System.out.println();
    }

    /** " [Legend, abilita pronta]" oppure " [Legend, abilita tra N turni]"; vuoto senza Legend. */
    private static String descriviLegend(StatoPartitaDto.Giocatore giocatore) {
        if (giocatore.legend() == null) {
            return "";
        }
        String abilita = giocatore.ricaricaAbilita() == 0
                ? "abilita pronta"
                : "abilita tra " + giocatore.ricaricaAbilita() + (giocatore.ricaricaAbilita() == 1 ? " turno" : " turni");
        return " [" + giocatore.legend() + ", " + abilita + "]";
    }

    private static void mostraClassifica(StatoPartitaDto stato) {
        System.out.println();
        System.out.println("Partita terminata. Vince " + stato.nomeVincitore() + "!");
        System.out.println("Classifica:");
        List<String> classifica = stato.classifica();
        for (int i = 0; i < classifica.size(); i++) {
            System.out.println(" " + (i + 1) + ". " + classifica.get(i));
        }
    }
}
