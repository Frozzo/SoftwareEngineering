package unolegends.ui;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

import unolegends.controller.UnoLegendsGame;

/**
 * Punto di avvio della CLI (hotseat, da 2 a 6 giocatori).
 *
 * <p>Mostra il menu iniziale e poi passa la mano alle due classi dei casi d'uso:
 * {@link SetupCli} configura la partita e restituisce il controller, {@link PartitaCli}
 * la gioca. È lo stesso schema del controller ({@code ImpostazioniPartita} →
 * {@code UnoLegendsGame}) e della GUI ({@code PannelloSetup} → {@code PannelloTavolo}).
 * La lettura dell'input è condivisa tramite {@link InputConsole}.</p>
 *
 * <p>Come tutta la UI, il package non importa classi di {@code unolegends.model}: parla
 * solo con il package {@code controller}.</p>
 */
public final class UnoLegendsCli {
    private UnoLegendsCli() {
    }

    public static void main(String[] args) throws IOException {
        System.out.println("UnoLegends - CLI");
        System.out.println();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            InputConsole input = new InputConsole(reader);
            System.out.println("Menu iniziale:");
            System.out.println("0) Nuova partita");
            System.out.println("1) Esci");
            String sceltaIniziale = input.leggiScelta();
            if ("1".equals(sceltaIniziale)) {
                System.out.println("Uscita.");
                return;
            }
            if (!"0".equals(sceltaIniziale)) {
                System.out.println("Scelta non valida. Digita '0' per iniziare oppure '1' per uscire.");
                return;
            }

            UnoLegendsGame controller = new SetupCli(input).configura();
            new PartitaCli(controller, input).gioca();
        }
    }
}
