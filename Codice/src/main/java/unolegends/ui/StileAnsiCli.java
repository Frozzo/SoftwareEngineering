package unolegends.ui;

import java.util.Locale;

import unolegends.controller.StatoPartitaDto;

/**
 * Formattazione ANSI per la sola interfaccia a riga di comando ({@code unolegends.ui}).
 *
 * <p>Unico punto del progetto che conosce i codici di escape del terminale, in
 * applicazione del principio <b>Model-View Separation</b>: il dominio e il controller
 * espongono soltanto dati puri ({@link StatoPartitaDto.Carta}, nomi di colori, testi base).</p>
 */
final class StileAnsiCli {
    private static final String ANSI_RESET = "\u001B[0m";

    private StileAnsiCli() {
    }

    static String formattaCarta(StatoPartitaDto.Carta carta) {
        return formattaConColore(carta.valore(), carta.colore());
    }

    static String formattaCartaInCima(StatoPartitaDto.Carta cartaInCima, String coloreAttuale) {
        String coloreDaMostrare = "Nero".equalsIgnoreCase(cartaInCima.colore()) && coloreAttuale != null
                ? coloreAttuale
                : cartaInCima.colore();
        return formattaConColore(cartaInCima.valore(), coloreDaMostrare);
    }

    static String coloraOpzione(String opzione) {
        if (opzione == null) {
            return "";
        }
        String codiceDiretto = codiceAnsi(opzione);
        if (codiceDiretto != null) {
            return codiceDiretto + opzione + ANSI_RESET;
        }
        int spazio = opzione.lastIndexOf(' ');
        if (spazio > 0) {
            String codiceFinale = codiceAnsi(opzione.substring(spazio + 1));
            if (codiceFinale != null) {
                return codiceFinale + opzione + ANSI_RESET;
            }
        }
        return opzione;
    }

    private static String formattaConColore(String valore, String nomeColore) {
        String testo = valore + " " + nomeColore.toLowerCase(Locale.ROOT);
        String codice = codiceAnsi(nomeColore);
        return codice == null ? testo : codice + testo + ANSI_RESET;
    }

    private static String codiceAnsi(String nomeColore) {
        if (nomeColore == null) {
            return null;
        }
        return switch (nomeColore.strip().toLowerCase(Locale.ROOT)) {
            case "rosso" -> "\u001B[31m";
            case "verde" -> "\u001B[32m";
            case "blu" -> "\u001B[34m";
            case "giallo" -> "\u001B[33m";
            case "nero" -> "\u001B[30m";
            default -> null;
        };
    }
}
