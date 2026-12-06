# Step 5 — Razionalizzazione della validazione del Setup e separazione dalla CLI

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`../audit_architetturale.md`](../audit_architetturale.md) (`[M4]`) · **Step precedente:** [`step4_deduplicazione_regole_pesca_e_passive.md`](step4_deduplicazione_regole_pesca_e_passive.md) · **Step successivo:** [`step6_eventi_coesi_polimorfici.md`](step6_eventi_coesi_polimorfici.md)

Questo step risolve l'incongruenza di **Gravità MEDIA `[M4]`** nel caso d'uso *Configura Partita*, eliminando:
1. la regola di default sui nomi giocatori (`"Giocatore" + i`) oggi cablata dentro la vista `SetupCli` (che rende irraggiungibile `ErroreConfigurazione.NOME_VUOTO`);
2. la triplice esecuzione in cascata della validazione e la doppia conversione `String` $\rightarrow$ `Enum` tra `SetupCli`, `ImpostazioniPartita` e `ConfigurazionePartita`.

---

## 1. Problema attuale e riferimenti alle dispense

### Cosa succede oggi all'avvio di una partita
1. **Regola sui nomi predefiniti nella View (`SetupCli.scegliGiocatori`, righe 81–84):**
   `SetupCli` costruisce `"Giocatore" + i` e, se l'input è vuoto (`nome.isEmpty()`), sostituisce il valore prima ancora di chiamare il controller. Due conseguenze:
   - la politica "come si chiama un giocatore senza nome" (o se un nome vuoto sia ammesso) è decisa dalla UI anziché dal Model/Controller (e se l'utente preme spazio `"   "`, `nome.isEmpty()` è `false` in `SetupCli`, salvo poi fallire dopo `strip()` nel model!);
   - nel Model esiste `ErroreConfigurazione.NOME_VUOTO` + relativo messaggio in `ImpostazioniPartita.messaggioPer`, che con invio vuoto non scatta mai.
2. **Tripla validazione e doppio parsing (`SetupCli` $\rightarrow$ `ImpostazioniPartita` $\rightarrow$ `ConfigurazionePartita`):**
   - **Passaggio 1:** `SetupCli.configura()` chiama `ImpostazioniPartita.verificaImpostazioni(...)`, che fa il parsing di `modalita`, `opzioni` e `legend` da stringa a enum e invoca `ConfigurazionePartita.verifica(...)` (che normalizza i nomi e calcola `conOpzioniObbligatorie`).
   - **Passaggio 2:** subito dopo (`if (errore == null)`), `SetupCli` chiama `ImpostazioniPartita.avviaPartita(...)`, la quale **richiama da capo `verificaImpostazioni(...)`** (rifacendo tutto il parsing e `ConfigurazionePartita.verifica(...)`), e **poi rifà una seconda volta dentro `avviaPartita` il parsing** `opzioneDaNome`, `legendDaNome`, `modalitaDaNome`!
   - **Passaggio 3:** `new ConfigurazionePartita(...)` riesegue una terza volta `normalizzaNomi`, `conOpzioniObbligatorie` e `verifica(...)`.

### Fonti della docente violate
- **Model-View Separation Principle** (`14-Chap12-13-14.pdf`, `17-Chap17.pdf`): le regole di validazione, normalizzazione e valori predefiniti appartengono al Domain/Application layer, non alla View.
- **Duplicated Code & Clean Refactoring** (`17-Chap17-part2.pdf`, `19-Chap20.pdf`): evitare conversioni e controlli ripetuti inutilmente lungo la catena di chiamata.

---

## 2. Scelte progettuali e alternative valutate

### Scelta 5.A — Gestione del nome giocatore lasciato vuoto (`invio`)

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **5.A1 Centralizzare il nome predefinito nel Model (`ConfigurazionePartita.nomePredefinito(int)`)** | `ConfigurazionePartita` espone `nomePredefinito(int numeroGiocatore)` (`"Giocatore" + numeroGiocatore`) e in `normalizzaNomi` sostituisce ogni stringa vuota/blank (`strip().isEmpty()`) con il rispettivo nome predefinito; `SetupCli` chiede solo il prompt (mostrando il suggerimento ricevuto da `ImpostazioniPartita.getNomeGiocatorePredefinito(i)`) e passa la riga grezza al controller; `ErroreConfigurazione.NOME_VUOTO` (non più necessario perché un nome vuoto viene normalizzato) viene rimosso | Mantiene la comodità UX di premere Invio rapido durante la demo d'esame in CLI; gestisce anche `"   "` (spazi); sposta la regola nel Model ed elimina un valore enum incoerente | Rimuove `NOME_VUOTO` | ✅ **Scelta** |
| 5.A2 Vietare il nome vuoto e far scattare `ErroreConfigurazione.NOME_VUOTO` | Rimuovere il default da `SetupCli` e lasciare che `ConfigurazionePartita.verifica` rifiuti l'input vuoto | Mantiene `NOME_VUOTO` attivo | Peggiora l'esperienza d'uso in sede d'esame (costringe a digitare a mano tutti i nomi a ogni prova in CLI) e confligge con `PannelloSetup` che precompila `"Giocatore" + i` | ❌ Scartata |

> **Nota alternativa rapida:** se invece preferite che `ConfigurazionePartita` continui a rifiutare `null` / liste malformate da codice chiamante ma il default valga per qualsiasi UI, `normalizzaNomi` trasforma `""` / `"   "` in `"Giocatore" + (i + 1)`: in questo modo sia `SetupCli` sia eventuali altre viste ottengono gratis la stessa regola di dominio (e se due giocatori lasciano vuoto o uno scrive `"Giocatore1"` e il primo lascia vuoto, `NOMI_DUPLICATI` lo intercetta regolarmente!).

### Scelta 5.B — Eliminare il doppio parsing in `ImpostazioniPartita`

Estraiamo in `ImpostazioniPartita` un piccolo record privato `ScelteConvertite(ModalitaDiGioco modalita, Set<OpzionePartita> opzioni, List<Legend> legend, String erroreFormato)` prodotto da un unico metodo `private static ScelteConvertite convertiScelte(...)`:
- **`verificaImpostazioni(...)`:** chiama `convertiScelte(...)`; se `erroreFormato != null` lo restituisce, altrimenti chiama `ConfigurazionePartita.verifica(...)` e traduce l'eventuale `ErroreConfigurazione`.
- **`avviaPartita(...)`:** chiama `convertiScelte(...)` **una sola volta** (senza richiamare `verificaImpostazioni` né rifare gli stream `opzioneDaNome` / `legendDaNome`!) e passa direttamente gli enum al costruttore `new ConfigurazionePartita(...)`, la cui guardia interna lancia `IllegalArgumentException` in caso di violazione delle precondizioni.
- In **`ConfigurazionePartita`:** separare un metodo privato `validaGiaNormalizzati(...)` chiamato sia dal costruttore compatto (dopo aver normalizzato **una sola volta** i campi del record) sia dal metodo statico pubblico `verifica(...)`. Così anche il doppio `normalizzaNomi` + `conOpzioniObbligatorie` dentro `new ConfigurazionePartita(...)` sparisce.

---

## 3. Dettaglio delle modifiche file per file

1. **`unolegends.model.ErroreConfigurazione`**
   - Rimuovere `NOME_VUOTO` (poiché un nome vuoto o composto di soli spazi viene normalizzato dal dominio in `"GiocatoreN"`, salvo il controllo successivo `NOMI_DUPLICATI` che resta attivo).

2. **`unolegends.model.ConfigurazionePartita`**
   - Aggiungere `public static String nomePredefinito(int indiceUnoBased)` $\rightarrow$ `"Giocatore" + indiceUnoBased`.
   - Aggiornare `normalizzaNomi(List<String> nomi)`: per ogni indice `i`, fa `strip()` e se la stringa risultante è vuota usa `nomePredefinito(i + 1)`.
   - Estrarre `private static ErroreConfigurazione validaNormalizzati(List<String> nomi, Set<OpzionePartita> opzioniAttive, List<Legend> legend)` in modo che il costruttore compatto normalizzi i campi una sola volta e poi chiami `validaNormalizzati(...)`, mentre `verifica(...)` normalizzi e chiami `validaNormalizzati(...)`.

3. **`unolegends.controller.ImpostazioniPartita`**
   - Aggiungere `public static String getNomePredefinito(int numeroGiocatore)` che delega a `ConfigurazionePartita.nomePredefinito(numeroGiocatore)`.
   - Estrarre `private static ScelteConvertite convertiScelte(String modalita, Set<String> opzioni, List<String> legend)` eliminando la duplicazione dei cicli di ricerca `modalitaDaNome`, `opzioneDaNome`, `legendDaNome` tra `verificaImpostazioni` e `avviaPartita`.
   - Rimuovere `case NOME_VUOTO` da `messaggioPer(ErroreConfigurazione)`.

4. **`unolegends.ui.SetupCli`**
   - In `scegliGiocatori()`:
     ```java
     for (int i = 1; i <= numero; i++) {
         String predefinito = ImpostazioniPartita.getNomePredefinito(i);
         System.out.print("Nome del giocatore " + i + " (invio = " + predefinito + "): ");
         nomi.add(input.leggiRiga());
     }
     ```
     `SetupCli` non decide più né costruisce il valore di fallback: raccoglie l'input grezzo dell'utente e lo consegna al controller.

5. **Aggiornamento e controllo hook nella GUI (`unolegends.ui.gui.PannelloSetup`)**
   - `PannelloSetup` precompila i campi di testo con `"Giocatore" + (i + 1)` alla riga 127 e nel metodo `nomi()` (righe 262–269) sostituisce il testo vuoto con `"Giocatore" + (i + 1)` prima di chiamare `ImpostazioniPartita.verificaImpostazioni(...)` (che abilita/disabilita il pulsante `Inizia la partita` e aggiorna la label d'errore in tempo reale su ogni `DocumentEvent`).
   - **Aggiornamento minimo per coerenza:** sostituire alla riga 127 `"Giocatore" + (i + 1)` con `ImpostazioniPartita.getNomePredefinito(i + 1)` e in `nomi()` (righe 265–266) restituire direttamente `campiNome.get(i).getText()` (così anche sulla GUI la normalizzazione dei nomi lasciati vuoti passa dal dominio esattamente come nella CLI, senza cambiare di una virgola l'aspetto grafico!).
   - **Contratto da non rompere:** `ImpostazioniPartita.verificaImpostazioni(...)` deve continuare a restituire `null` se valido oppure la stringa d'errore per la UI, e `getModalitaDisponibili()`, `getOpzioniConfigurabili()`, `descriviOpzione()`, `richiedeLegend()`, `getLegendDisponibili()`, `descriviLegend()` devono restare invariati perché `PannelloSetup` li usa tutti per popolare dinamicamente pulsanti, interruttori e tendine.

---

## 4. Verifica prima del commit

1. **Compilazione pulita:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   ```
2. **Test funzionali su `SetupCli`:**
   - premendo Invio su tutti i giocatori $\rightarrow$ nomi assegnati `"Giocatore1"`, `"Giocatore2"`, ...;
   - digitando `"   "` (soli spazi) sul giocatore 1 e `"Giocatore1"` sul giocatore 2 $\rightarrow$ intercettato correttamente come `"Due giocatori non possono avere lo stesso nome."`;
   - attivando Endless con 2 giocatori $\rightarrow$ rifiutato e richiesto nuovo setup.
3. **Smoke test GUI (`UnoLegendsGui`):** avviare `java -cp out unolegends.ui.gui.UnoLegendsGui` e verificare su `PannelloSetup` che:
   - i 6 campi nome si aprano già precompilati (`Giocatore1`..`Giocatore6`);
   - svuotando un campo il pulsante `Inizia la partita` resti abilitato e avvii la partita con il nome predefinito;
   - scrivendo due nomi uguali (o lasciando vuoto il campo 1 e scrivendo `Giocatore1` nel campo 2) compaia il messaggio rosso d'errore e il pulsante si disabiliti;
   - attivando Endless con 2 giocatori compaia l'errore corretto.
4. **Messaggio di commit suggerito:**
   `refactor: centralizza normalizzazione nomi e rimuovi validazione duplicata nel setup`
