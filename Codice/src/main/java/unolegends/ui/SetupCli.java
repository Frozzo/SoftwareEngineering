package unolegends.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unolegends.controller.ImpostazioniPartita;
import unolegends.controller.UnoLegendsGame;

/**
 * Menu di setup della CLI: il caso d'uso "Configura partita" in versione testuale,
 * gemello di {@code PannelloSetup} della GUI.
 *
 * <p>Parla solo con {@link ImpostazioniPartita}: le modalità, le opzioni e i Legend
 * da proporre li elenca il controller, e la validità delle scelte la verifica il model.
 * Questa classe decide solo l'ordine delle domande e come porle.</p>
 */
final class SetupCli {
    private final InputConsole input;

    SetupCli(InputConsole input) {
        this.input = input;
    }

    /**
     * Raccoglie le scelte e avvia la partita. Ordine: modalità, opzioni (una domanda
     * sì/no ciascuna), numero e nomi dei giocatori e, se le opzioni lo richiedono, il
     * Legend di ogni giocatore. Le scelte si verificano prima di avviare: se non sono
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
        return modalita.get(input.scegliDaElenco("Scegli la modalita:", modalita));
    }

    private Set<String> scegliOpzioni(String modalita) throws IOException {
        Set<String> attive = new HashSet<>();
        for (String opzione : ImpostazioniPartita.getOpzioniConfigurabili(modalita)) {
            System.out.println(opzione + ": " + ImpostazioniPartita.descriviOpzione(opzione) + ".");
            if (input.chiediSiNo("Attivare " + opzione + "?")) {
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
        System.out.println("Legend disponibili:");
        for (String legend : liberi) {
            System.out.println(" - " + legend + ": " + ImpostazioniPartita.descriviLegend(legend) + ".");
        }
        List<String> scelti = new ArrayList<>();
        for (String nome : nomi) {
            int indice = input.scegliDaElenco(nome + ", scegli il tuo Legend:", liberi);
            scelti.add(liberi.remove(indice));
        }
        return scelti;
    }
}
