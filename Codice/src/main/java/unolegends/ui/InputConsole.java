package unolegends.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.List;

/**
 * Lettura dell'input da tastiera per la CLI: righe, sì/no, numeri e scelte da un
 * elenco numerato.
 *
 * <p>È l'unica classe della CLI che conosce il {@link BufferedReader}: le altre chiedono
 * una risposta e la ricevono già controllata. Così il modo di leggere e di ripetere
 * una domanda sbagliata è scritto una volta sola, sia per il setup ({@link SetupCli})
 * sia per la partita ({@link PartitaCli}). Non sa nulla del gioco.</p>
 */
final class InputConsole {
    private static final String PROMPT = "> ";

    private final BufferedReader reader;

    InputConsole(BufferedReader reader) {
        this.reader = reader;
    }

    /** Legge una riga senza spazi esterni; se l'input finisce (Ctrl+Z / Ctrl+D) chiude la CLI con IOException. */
    String leggiRiga() throws IOException {
        String riga = reader.readLine();
        if (riga == null) {
            throw new IOException("Input terminato.");
        }
        return riga.trim();
    }

    /** Stampa il prompt "> " e legge la risposta. */
    String leggiScelta() throws IOException {
        System.out.print(PROMPT);
        return leggiRiga();
    }

    boolean chiediSiNo(String domanda) throws IOException {
        while (true) {
            System.out.print(domanda + " (s/n): ");
            String risposta = leggiRiga();
            if ("s".equalsIgnoreCase(risposta)) {
                return true;
            }
            if ("n".equalsIgnoreCase(risposta)) {
                return false;
            }
            System.out.println("Rispondi 's' oppure 'n'.");
        }
    }

    /** Ripete la domanda finché la risposta non è un numero compreso fra minimo e massimo. */
    int chiediNumero(String domanda, int minimo, int massimo) throws IOException {
        while (true) {
            System.out.print(domanda);
            Integer letto = comeIndice(leggiRiga());
            if (letto != null && letto >= minimo && letto <= massimo) {
                return letto;
            }
            System.out.println("Valore non valido.");
        }
    }

    /**
     * Stampa il titolo e le opzioni numerate da 0, e ripete finché l'utente non sceglie
     * un indice esistente.
     *
     * @return l'indice scelto (non la stringa, così il chiamante può anche togliere
     *         l'opzione dall'elenco, come fa la scelta dei Legend)
     */
    int scegliDaElenco(String titolo, List<String> opzioni) throws IOException {
        if (opzioni.isEmpty()) {
            throw new IllegalArgumentException("nessuna opzione da scegliere");
        }
        while (true) {
            System.out.println(titolo);
            for (int i = 0; i < opzioni.size(); i++) {
                System.out.println(i + ") " + opzioni.get(i));
            }
            Integer indice = comeIndice(leggiScelta());
            if (indice != null && indice < opzioni.size()) {
                return indice;
            }
            System.out.println("Scelta non valida.");
        }
    }

    /**
     * Aspetta una riga per al massimo il numero di secondi indicato, stampando un punto
     * a ogni secondo che passa. Usa {@code ready()} e non {@code readLine()}, che
     * bloccherebbe l'attesa finché l'utente non preme invio.
     *
     * @return la riga letta, oppure null se il tempo è scaduto
     */
    String leggiRigaEntro(int secondi) throws IOException {
        for (int secondo = 1; secondo <= secondi; secondo++) {
            long fineAttesa = System.currentTimeMillis() + 1000;
            while (System.currentTimeMillis() < fineAttesa) {
                if (reader.ready()) {
                    return leggiRiga();
                }
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
            System.out.print(".");
        }
        return null;
    }

    /** Il testo come indice non negativo, oppure null se non è un intero o è negativo. */
    static Integer comeIndice(String testo) {
        try {
            int indice = Integer.parseInt(testo);
            return indice >= 0 ? indice : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
