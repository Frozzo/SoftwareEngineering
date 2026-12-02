package unolegends.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import unolegends.model.ConfigurazionePartita;
import unolegends.model.ErroreConfigurazione;
import unolegends.model.ModalitaDiGioco;
import unolegends.model.OpzionePartita;
import unolegends.model.Partita;
import unolegends.model.PartitaFactory;
import unolegends.model.legend.Legend;

/**
 * GRASP Controller del caso d'uso <b>Configura partita</b>: il menu di setup.
 *
 * <p>Fino al refactoring del 2026-11-30 questi metodi stavano in
 * {@link UnoLegendsGame}, che era quindi metà statica (il setup) e metà legata a una
 * partita in corso. GRASP ammette un controller per caso d'uso: il setup e il gioco
 * sono due casi d'uso distinti e ognuno ha la sua classe. Il passaggio fra i due è
 * {@link #avviaPartita}, che restituisce il controller della partita.</p>
 *
 * <p>La UI usa solo stringhe: elenca modalità, opzioni e Legend, verifica le scelte
 * ({@link #verificaImpostazioni}) e avvia la partita. Non servono DTO né eccezioni
 * dedicate: la verifica restituisce la frase d'errore oppure {@code null}. La UI non sa
 * quali opzioni sono obbligatorie in una modalità né quale opzione porta i Legend: lo
 * chiede qui ({@link #getOpzioniConfigurabili(String)}, {@link #richiedeLegend(Set)}).</p>
 *
 * <p>Nomi e descrizioni di modalità, opzioni e Legend sono campi dei rispettivi enum
 * del model (dati fissi delle entità); qui si compongono solo le frasi (descrizione di
 * un Legend nel menu, messaggi d'errore) e si riconoscono le scelte dal nome.</p>
 */
public final class ImpostazioniPartita {
    private ImpostazioniPartita() {
    }

    /** Nomi delle modalità selezionabili nel menu, nell'ordine in cui mostrarle. */
    public static List<String> getModalitaDisponibili() {
        return Arrays.stream(ModalitaDiGioco.values()).map(ModalitaDiGioco::getNome).toList();
    }

    /**
     * Nomi delle opzioni che l'utente può attivare o no nella modalità indicata.
     * Quelle obbligatorie per la modalità non compaiono: vengono attivate da sole.
     */
    public static List<String> getOpzioniConfigurabili(String modalita) {
        ModalitaDiGioco scelta = Objects.requireNonNull(modalitaDaNome(modalita), "modalita sconosciuta");
        return Arrays.stream(OpzionePartita.values())
                .filter(scelta::isConfigurabile)
                .map(OpzionePartita::getNome)
                .toList();
    }

    /** Frase che spiega l'opzione, da mostrare prima di chiedere se attivarla. */
    public static String descriviOpzione(String opzione) {
        return Objects.requireNonNull(opzioneDaNome(opzione), "opzione sconosciuta").getDescrizione();
    }

    /**
     * true se con queste opzioni ogni giocatore deve scegliere un Legend. La UI lo
     * chiede qui invece di confrontare il nome dell'opzione: non sa quale opzione porta
     * i Legend.
     */
    public static boolean richiedeLegend(Set<String> opzioni) {
        return opzioni.stream().anyMatch(nome -> opzioneDaNome(nome) == OpzionePartita.LEGEND);
    }

    /** Nomi dei Legend selezionabili, nell'ordine in cui mostrarli. */
    public static List<String> getLegendDisponibili() {
        return Arrays.stream(Legend.values()).map(Legend::getNome).toList();
    }

    /**
     * Frase che spiega passiva, attiva e cooldown del Legend, da mostrare nel menu. I
     * pezzi (nomi e descrizioni) sono dati del {@link Legend}; qui si compone solo la frase.
     */
    public static String descriviLegend(String legend) {
        Legend scelto = Objects.requireNonNull(legendDaNome(legend), "legend sconosciuto");
        return "passiva " + scelto.getNomePassiva() + " (" + scelto.getDescrizionePassiva() + "); attiva "
                + scelto.getNomeAbilita() + " (" + scelto.getDescrizioneAbilita() + ", ricarica "
                + scelto.getCooldown() + " turni)";
    }

    public static int getMinimoGiocatori() {
        return ConfigurazionePartita.MIN_GIOCATORI;
    }

    public static int getMassimoGiocatori() {
        return ConfigurazionePartita.MAX_GIOCATORI;
    }

    /**
     * Controlla le scelte del menu prima di avviare la partita. La validazione la
     * fa il model ({@link ConfigurazionePartita#verifica}); qui il motivo viene
     * tradotto in una frase per l'utente.
     *
     * @return la frase da mostrare se le scelte non sono valide, oppure {@code null} se sono valide
     */
    public static String verificaImpostazioni(String modalita, Set<String> opzioni, List<String> nomiGiocatori) {
        return verificaImpostazioni(modalita, opzioni, nomiGiocatori, List.of());
    }

    /**
     * Come {@link #verificaImpostazioni(String, Set, List)}, con i Legend dei giocatori
     * nello stesso ordine dei nomi (lista vuota se la partita è senza Legend).
     *
     * @return la frase da mostrare se le scelte non sono valide, oppure {@code null} se sono valide
     */
    public static String verificaImpostazioni(String modalita, Set<String> opzioni, List<String> nomiGiocatori,
                                              List<String> legend) {
        ModalitaDiGioco modalitaScelta = modalitaDaNome(modalita);
        if (modalitaScelta == null) {
            return "Modalita sconosciuta: " + modalita + ".";
        }
        Set<OpzionePartita> opzioniScelte = EnumSet.noneOf(OpzionePartita.class);
        for (String nome : opzioni) {
            OpzionePartita opzione = opzioneDaNome(nome);
            if (opzione == null) {
                return "Opzione sconosciuta: " + nome + ".";
            }
            opzioniScelte.add(opzione);
        }
        List<Legend> legendScelti = new ArrayList<>();
        for (String nome : legend) {
            Legend scelto = legendDaNome(nome);
            if (scelto == null) {
                return "Legend sconosciuto: " + nome + ".";
            }
            legendScelti.add(scelto);
        }
        ErroreConfigurazione errore = ConfigurazionePartita.verifica(modalitaScelta, nomiGiocatori, opzioniScelte,
                legendScelti);
        return errore == null ? null : messaggioPer(errore);
    }

    /**
     * Crea e avvia la partita descritta dalle scelte del menu e restituisce il
     * controller della partita in corso. Le scelte vanno controllate prima con
     * {@link #verificaImpostazioni}: se non sono valide questo metodo lancia una
     * {@link IllegalArgumentException}, perché è un errore di programmazione della UI
     * e non un caso da mostrare all'utente.
     */
    public static UnoLegendsGame avviaPartita(String modalita, Set<String> opzioni, List<String> nomiGiocatori) {
        return avviaPartita(modalita, opzioni, nomiGiocatori, List.of());
    }

    /** Come {@link #avviaPartita(String, Set, List)}, con i Legend dei giocatori. */
    public static UnoLegendsGame avviaPartita(String modalita, Set<String> opzioni, List<String> nomiGiocatori,
                                              List<String> legend) {
        String errore = verificaImpostazioni(modalita, opzioni, nomiGiocatori, legend);
        if (errore != null) {
            throw new IllegalArgumentException(errore);
        }
        Set<OpzionePartita> opzioniScelte = EnumSet.noneOf(OpzionePartita.class);
        opzioni.forEach(nome -> opzioniScelte.add(opzioneDaNome(nome)));
        List<Legend> legendScelti = legend.stream().map(ImpostazioniPartita::legendDaNome).toList();
        ConfigurazionePartita config = new ConfigurazionePartita(modalitaDaNome(modalita), nomiGiocatori,
                opzioniScelte, legendScelti);

        Partita partita = PartitaFactory.creaPartita(config);
        partita.iniziaGioco();
        return new UnoLegendsGame(partita);
    }

    /** Il Legend con quel nome, oppure null se non esiste. */
    private static Legend legendDaNome(String nome) {
        return Arrays.stream(Legend.values())
                .filter(l -> l.getNome().equalsIgnoreCase(nome == null ? "" : nome.strip()))
                .findFirst()
                .orElse(null);
    }

    /** La modalità con quel nome, oppure null se non esiste. */
    private static ModalitaDiGioco modalitaDaNome(String nome) {
        return Arrays.stream(ModalitaDiGioco.values())
                .filter(m -> m.getNome().equalsIgnoreCase(nome))
                .findFirst()
                .orElse(null);
    }

    /** L'opzione con quel nome, oppure null se non esiste. */
    private static OpzionePartita opzioneDaNome(String nome) {
        return Arrays.stream(OpzionePartita.values())
                .filter(o -> o.getNome().equalsIgnoreCase(nome))
                .findFirst()
                .orElse(null);
    }

    private static String messaggioPer(ErroreConfigurazione errore) {
        return switch (errore) {
            case NUMERO_GIOCATORI_NON_VALIDO -> "Il numero di giocatori deve essere tra "
                    + ConfigurazionePartita.MIN_GIOCATORI + " e " + ConfigurazionePartita.MAX_GIOCATORI + ".";
            case NOME_VUOTO -> "Il nome di un giocatore non puo essere vuoto.";
            case NOMI_DUPLICATI -> "Due giocatori non possono avere lo stesso nome.";
            case GIOCATORI_INSUFFICIENTI_PER_ENDLESS -> "La modalita Endless richiede almeno "
                    + ConfigurazionePartita.MIN_GIOCATORI_ENDLESS + " giocatori.";
            case LEGEND_MANCANTI -> "Con l'opzione Legend ogni giocatore deve scegliere un Legend.";
            case LEGEND_SENZA_OPZIONE -> "Per scegliere i Legend bisogna attivare l'opzione Legend.";
            case LEGEND_DUPLICATI -> "Due giocatori non possono scegliere lo stesso Legend.";
        };
    }
}
