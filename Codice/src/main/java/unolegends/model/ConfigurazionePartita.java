package unolegends.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import unolegends.model.legend.Legend;

public record ConfigurazionePartita(ModalitaDiGioco modalita, List<String> nomiGiocatori,
                                    Set<OpzionePartita> opzioni, List<Legend> legend) {

    public static final int MIN_GIOCATORI = 2;
    public static final int MAX_GIOCATORI = 6;
    public static final int MIN_GIOCATORI_ENDLESS = 3;

    /**
     * Pulisce i dati e ripete i controlli di {@link #verifica}. Se le scelte non sono
     * valide lancia {@link IllegalArgumentException}: chi crea la configurazione deve
     * averle già controllate con {@code verifica}, quindi qui un errore è un bug.
     */
    public ConfigurazionePartita {
        nomiGiocatori = normalizzaNomi(nomiGiocatori);
        opzioni = conOpzioniObbligatorie(modalita, opzioni);
        legend = List.copyOf(legend);

        ErroreConfigurazione errore = validaNormalizzati(nomiGiocatori, opzioni, legend);
        if (errore != null) {
            throw new IllegalArgumentException("Configurazione non valida: " + errore);
        }
    }

    /** Nome predefinito assegnato dal dominio quando un giocatore lascia il nome vuoto. */
    public static String nomePredefinito(int numeroGiocatore) {
        return "Giocatore" + numeroGiocatore;
    }
    /**
     * Controlla le scelte del menu prima di creare la configurazione: le pulisce come
     * il costruttore e poi le valida. Non lancia eccezioni.
     *
     * @return il primo errore trovato, oppure {@code null} se le scelte sono valide
     */
    public static ErroreConfigurazione verifica(ModalitaDiGioco modalita, List<String> nomiGiocatori,
                                                Set<OpzionePartita> opzioni, List<Legend> legend) {
        List<String> nomi = normalizzaNomi(nomiGiocatori);
        Set<OpzionePartita> opzioniAttive = conOpzioniObbligatorie(modalita, opzioni);
        return validaNormalizzati(nomi, opzioniAttive, legend);
    }

    /**
     * Controlli su dati già puliti, nell'ordine: numero di giocatori, nomi duplicati
     * (senza distinguere maiuscole), minimo di giocatori per Endless, Legend.
     * Restituisce il primo errore trovato, oppure {@code null}.
     */
    private static ErroreConfigurazione validaNormalizzati(List<String> nomi, Set<OpzionePartita> opzioniAttive,
                                                           List<Legend> legend) {
        if (nomi.size() < MIN_GIOCATORI || nomi.size() > MAX_GIOCATORI) {
            return ErroreConfigurazione.NUMERO_GIOCATORI_NON_VALIDO;
        }
        Set<String> nomiVisti = new HashSet<>();
        for (String nome : nomi) {
            if (!nomiVisti.add(nome.toLowerCase())) {
                return ErroreConfigurazione.NOMI_DUPLICATI;
            }
        }
        if (opzioniAttive.contains(OpzionePartita.ENDLESS) && nomi.size() < MIN_GIOCATORI_ENDLESS) {
            return ErroreConfigurazione.GIOCATORI_INSUFFICIENTI_PER_ENDLESS;
        }
        return verificaLegend(opzioniAttive.contains(OpzionePartita.LEGEND), nomi.size(), legend);
    }

    /**
     * Un Legend a testa con l'opzione Legend, nessuno senza; mai lo stesso Legend due volte.
     * Restituisce l'errore sui Legend, oppure {@code null}.
     */
    private static ErroreConfigurazione verificaLegend(boolean conLegend, int numeroGiocatori, List<Legend> legend) {
        if (!conLegend) {
            return legend.isEmpty() ? null : ErroreConfigurazione.LEGEND_SENZA_OPZIONE;
        }
        if (legend.size() != numeroGiocatori) {
            return ErroreConfigurazione.LEGEND_MANCANTI;
        }
        if (Set.copyOf(legend).size() != legend.size()) {
            return ErroreConfigurazione.LEGEND_DUPLICATI;
        }
        return null;
    }

    /**
     * Toglie gli spazi esterni dai nomi; a chi lascia il nome vuoto dà il nome
     * predefinito con la sua posizione (1 = primo giocatore).
     */
    private static List<String> normalizzaNomi(List<String> nomi) {
        List<String> risultato = new ArrayList<>(nomi.size());
        for (int i = 0; i < nomi.size(); i++) {
            String pulito = nomi.get(i).strip();
            risultato.add(pulito.isEmpty() ? nomePredefinito(i + 1) : pulito);
        }
        return List.copyOf(risultato);
    }

    /**
     * Opzioni scelte più quelle sempre attive nella modalità (es. lo stacking in No Mercy),
     * così chi legge la configurazione non deve gestire quel caso a parte.
     */
    private static Set<OpzionePartita> conOpzioniObbligatorie(ModalitaDiGioco modalita, Set<OpzionePartita> opzioni) {
        EnumSet<OpzionePartita> tutte = EnumSet.noneOf(OpzionePartita.class);
        tutte.addAll(opzioni);
        tutte.addAll(modalita.getOpzioniObbligatorie());
        return Collections.unmodifiableSet(tutte);
    }
}
