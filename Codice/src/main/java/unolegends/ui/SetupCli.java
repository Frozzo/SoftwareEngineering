package unolegends.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unolegends.controller.ImpostazioniPartita;
import unolegends.controller.UnoLegendsGame;

/**
 * Menu di setup della CLI: il caso d'uso "Configura partita" in versione
 * testuale,
 * gemello di {@code PannelloSetup} della GUI.
 *
 * <p>
 * Parla solo con {@link ImpostazioniPartita}: le modalità, le opzioni e i
 * Legend
 * da proporre li elenca il controller, e la validità delle scelte la verifica
 * il model.
 * Questa classe decide solo l'ordine delle domande e come porle.
 * </p>
 */
final class SetupCli {
    private final InputConsole input;

    SetupCli(InputConsole input) {
        this.input = input;
    }

    /**
     * Raccoglie le scelte e avvia la partita. Ordine: modalità, opzioni (una
     * domanda
     * sì/no ciascuna), numero e nomi dei giocatori e, se le opzioni lo richiedono,
     * il
     * Legend di ogni giocatore. Le scelte si verificano prima di avviare: se non
     * sono
     * valide (per esempio Endless con 2 giocatori) mostra il motivo, scritto dal
     * controller, e ripete il setup da capo.
     */
    UnoLegendsGame configura() throws IOException {
        while (true) {
            System.out.println();
            System.out.println("=== Nuova partita ===");
            String modalita = scegliModalita();
            Set<String> opzioniAttive = scegliOpzioni(modalita);
            List<String> nomi = scegliGiocatori();
            List<String> legend = ImpostazioniPartita.richiedeLegend(opzioniAttive)
                    ? scegliLegend(nomi)
                    : List.of();
            String errore = ImpostazioniPartita.verificaImpostazioni(modalita, opzioniAttive, nomi, legend);
            if (errore == null) {
                return ImpostazioniPartita.avviaPartita(modalita, opzioniAttive, nomi, legend);
            }
            System.out.println("Impostazioni non valide: " + errore);
            System.out.println("Ripetiamo la configurazione.");
        }
    }

    /** Con una sola modalità non chiede nulla e la annuncia. */
    private String scegliModalita() throws IOException {
        List<String> modalita = ImpostazioniPartita.getModalitaDisponibili();
        if (modalita.size() == 1) {
            System.out.println("Modalita: " + modalita.get(0));
            return modalita.get(0);
        }
        return modalita.get(input.scegliDaElenco(
                "Scegli la modalita di gioco e il mazzo, potrai modificare alcune regole successivamente:", modalita));
    }

    private Set<String> scegliOpzioni(String modalita) throws IOException {
        Set<String> attive = new HashSet<>();
        System.out.println();
        System.out.println("--- Opzioni e regole (" + modalita + ") ---");
        for (String opzione : ImpostazioniPartita.getOpzioniConfigurabili(modalita)) {
            System.out.println(avvolgi(" * " + opzione + ": ", ImpostazioniPartita.descriviOpzione(opzione) + ".", 78));
            if (input.chiediSiNo("   Attivare " + opzione + "?")) {
                attive.add(opzione);
            }
        }
        return attive;
    }

    /** Un nome lasciato vuoto viene gestito con il nome predefinito dal dominio. */
    private List<String> scegliGiocatori() throws IOException {
        int minimo = ImpostazioniPartita.getMinimoGiocatori();
        int massimo = ImpostazioniPartita.getMassimoGiocatori();
        int numero = input.chiediNumero("Numero di giocatori (" + minimo + "-" + massimo + "): ", minimo, massimo);
        List<String> nomi = new ArrayList<>();
        for (int i = 1; i <= numero; i++) {
            String predefinito = ImpostazioniPartita.getNomePredefinito(i);
            System.out.print("Nome del giocatore " + i + " (invio = " + predefinito + "): ");
            nomi.add(input.leggiRiga());
        }
        return nomi;
    }

    /**
     * Ogni giocatore sceglie un Legend fra quelli non ancora presi. Togliere dalla
     * lista quelli già scelti è solo una comodità: che non ci siano doppioni lo
     * verifica comunque il model.
     */
    private List<String> scegliLegend(List<String> nomi) throws IOException {
        List<String> liberi = new ArrayList<>(ImpostazioniPartita.getLegendDisponibili());
        List<String> scelti = new ArrayList<>();
        for (int i = 0; i < nomi.size(); i++) {
            String nome = nomi.get(i).strip();
            String nomeVisualizzato = nome.isEmpty() ? ImpostazioniPartita.getNomePredefinito(i + 1) : nome;
            List<String> voci = liberi.stream()
                    .map(SetupCli::formattaVoceLegend)
                    .toList();
            int indice = input.scegliDaElenco(nomeVisualizzato + ", scegli il tuo Legend:", voci);
            scelti.add(liberi.remove(indice));
        }
        return scelti;
    }

    private static String formattaVoceLegend(String legend) {
        String descrizione = ImpostazioniPartita.descriviLegend(legend);
        String[] parti = descrizione.split("; attiva ", 2);
        if (parti.length < 2) {
            return legend + System.lineSeparator() + avvolgi("     ", descrizione, 78);
        }
        String passiva = parti[0].replaceFirst("^passiva ", "");
        String attiva = parti[1];
        return legend
                + System.lineSeparator() + avvolgi("     Passiva : ", passiva, 78)
                + System.lineSeparator() + avvolgi("     Attiva  : ", attiva, 78)
                + System.lineSeparator() + "   ------------------------------------------------------------";
    }

    // avvolgi implementato per mandare a capo automaticamente sulle parole entro 78
    // colonne
    private static String avvolgi(String prefisso, String testo, int larghezza) {
        String rientro = " ".repeat(prefisso.length());
        StringBuilder out = new StringBuilder(prefisso);
        int colonna = prefisso.length();
        for (String parola : testo.split(" ")) {
            if (colonna > prefisso.length() && colonna + 1 + parola.length() > larghezza) {
                out.append(System.lineSeparator()).append(rientro).append(parola);
                colonna = rientro.length() + parola.length();
            } else {
                if (colonna > prefisso.length()) {
                    out.append(' ');
                    colonna++;
                }
                out.append(parola);
                colonna += parola.length();
            }
        }
        return out.toString();
    }
}
