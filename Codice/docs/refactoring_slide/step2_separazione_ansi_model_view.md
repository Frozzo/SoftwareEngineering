# Step 2 — Separazione Model-View: rimozione dei codici ANSI dal Dominio e dal Controller

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`../audit_architetturale.md`](../audit_architetturale.md) (`[A1]`) · **Step precedente:** [`step1_pulizia_codice_e_naming.md`](step1_pulizia_codice_e_naming.md) · **Step successivo:** [`step3_package_dominio_e_factory.md`](step3_package_dominio_e_factory.md)

Questo step risolve l'incongruenza di **Gravità ALTA `[A1]`**: elimina ogni sequenza di escape ANSI (`\u001B[31m`, `\u001B[0m`, ecc.) da `unolegends.model` e da `unolegends.controller`, spostando la responsabilità della colorazione da terminale esclusivamente nel package della vista testuale (`unolegends.ui`).

---

## 1. Problema attuale e riferimenti alle dispense

### Cosa viola oggi il codice
1. **`Colore.java` (Domain Layer):** contiene `ANSI_RESET = "\u001B[0m"`, il campo `ansiCode` e il metodo `formatta(String)`. Un enum di dominio conosce così la codifica VT100/ANSI di un terminale testuale.
2. **`Carta.java` (Domain Layer):** espone `getDescrizioneBreve()` e `getDescrizioneBreve(Colore)` che restituiscono stringhe con escape ANSI incorporati.
3. **`EffettoSceltaCartaPescata.java` (Domain Layer):** costruisce le opzioni di dominio della `RichiestaInput` usando `Carta::getDescrizioneBreve` (stringhe ANSI!) ed è costretto nel metodo `trovaCarta` a usare `.strip()` invece di `.trim()` con un commento esplicito perché `trim()` taglierebbe il carattere di controllo `ESC` (`\u001B`, ASCII 27).
4. **`DescrittoreEventi.java` (Controller Layer):** inietta codici ANSI nei messaggi di `COLORE_SCELTO` e `CARTE_SCARTATE` tramite `evento.colore().formatta(...)` (motivo per cui `unolegends.ui.gui.Tema` aveva dovuto introdurre una regex `senzaAnsi(...)` per ripulire le stringhe provenienti dal controller).

### Fonti della docente violate
- **Model-View Separation Principle** (`14-Chap12-13-14.pdf`, `17-Chap17.pdf`, `18-Chap18-19.pdf`): gli oggetti di dominio (Model) non devono mai sapere *come* verranno visualizzati né formattare stringhe specifiche per un dispositivo di output (terminale, finestra grafica, web).
- **Separation of Concerns & Layered Architecture** (`14-Chap12-13-14.pdf`, `24-Chap26.pdf`): nello studio di caso POS delle slide, la stampa/formattazione per console risiede in `ProcessSaleConsole` dentro il package `UI::Text`, mai nelle classi del Domain layer né nel Controller.

---

## 2. Scelte progettuali e alternative valutate

### Scelta 2.A — Come rappresentare le carte in `StatoPartitaDto.Carta` e colorarle nella CLI

Oggi `StatoPartitaDto.Carta(String valore, String colore, String testo, boolean giocabile)` trasporta un campo `testo` già pre-colorato con codici ANSI (e per la carta in cima agli scarti, se è un jolly nero con colore scelto `Rosso`, `colore` resta `"Nero"` mentre `testo` contiene `"+4 rosso"` colorato di rosso ANSI).

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **2.A1 Dati puri nel DTO + formattatore `StileAnsiCli` in `unolegends.ui`** | `StatoPartitaDto.Carta(String valore, String colore, boolean giocabile)` contiene solo dati puri senza ridondanze; per la carta in cima la CLI legge già `stato.coloreAttuale()` presente nel DTO; una piccola classe package-private `StileAnsiCli` in `unolegends.ui` mappa il nome del colore (`"Rosso"`, `"Verde"`, ...) nel codice ANSI | Separazione netta Model-View; DTO privo di campi ridondanti; `unolegends.ui` continua a non importare `Colore` del model | `PartitaCli` chiama `StileAnsiCli.formattaCarta(...)` invece di stampare `.testo()` | ✅ **Scelta** |
| 2.A2 Mantenere `testo` senza ANSI nel DTO + ricolorare con regex nella CLI | `testo` resta `"7 rosso"` in chiaro e la CLI cerca le parole dei colori nella stringa | Minima modifica a `StatoPartitaDto` | Fragile: basato su parsing di sottostringhe anziché sui campi strutturati `valore` e `colore` già presenti nel DTO | ❌ Scartata |

### Scelta 2.B — Opzioni di `EffettoSceltaCartaPescata` (Doppia pesca dell'Acrobata)

In `EffettoSceltaCartaPescata`, le opzioni di `RichiestaInput(TipoRichiesta.SCELTA_CARTA, opzioni)` diventano testo puro tramite `Carta::toTestoBase` (es. `"7 rosso"`, `"+2 blu"`).
- **Nel Model (`EffettoSceltaCartaPescata`):** niente più codici ANSI nelle opzioni né dipendenza dal comportamento di `trim()` vs `strip()` sul carattere `ESC`.
- **Nella CLI (`PartitaCli.rispondiARichiesta`):** la CLI riceve la lista `richiesta.opzioni()` (es. `["Rosso", "Verde", "Blu", "Giallo"]` per `SCELTA_COLORE`, `["7 rosso", "+2 blu"]` per `SCELTA_CARTA`, o i nomi dei giocatori per `SCELTA_GIOCATORE`). `StileAnsiCli` può colorare a video le opzioni mostrate all'utente mentre `PartitaCli` invia comunque a `controller.rispondiInput(risposta)` la stringa pura originale `richiesta.opzioni().get(indiceScelto)`! Così l'utente vede in console esattamente gli stessi colori ANSI di prima, ma **solo a livello di rendering CLI**.

---

## 3. Dettaglio delle modifiche file per file

### 3.1 Domain Layer (`unolegends.model` e `unolegends.model.effetti`)

1. **`unolegends.model.Colore`**
   - Rimuovere `ANSI_RESET`, il campo `ansiCode`, il parametro `ansiCode` dal costruttore e il metodo `formatta(String)`.
   - Aggiornare il Javadoc: *"Rappresenta i colori delle carte di gioco (`ROSSO`, `VERDE`, `BLU`, `GIALLO` e `NERO` per le carte jolly)."*
   ```java
   public enum Colore {
       ROSSO("Rosso"),
       VERDE("Verde"),
       BLU("Blu"),
       GIALLO("Giallo"),
       NERO("Nero");

       private final String nome;

       Colore(String nome) {
           this.nome = nome;
       }

       public String getNome() {
           return nome;
       }
   }
   ```

2. **`unolegends.model.Carta`**
   - Rimuovere entrambi i metodi ANSI `getDescrizioneBreve()` e `getDescrizioneBreve(Colore)`.
   - Mantenere únicamente `toTestoBase()` (es. `"7 rosso"`, `"+4 nero"`), puro testo di dominio utile per `EffettoSceltaCartaPescata` e per il debug (`toString()`).

3. **`unolegends.model.effetti.EffettoSceltaCartaPescata`**
   - In `getRichiestaInput(Partita)`: sostituire `Carta::getDescrizioneBreve` con `Carta::toTestoBase`.
   - In `trovaCarta(String)`: confrontare `c.toTestoBase().equalsIgnoreCase(risposta.strip())`.
   - Rimuovere dal Javadoc il paragrafo sul carattere `ESC` dei codici ANSI.

### 3.2 Controller / Mediation Layer (`unolegends.controller`)

4. **`unolegends.controller.DescrittoreEventi`**
   - In `case COLORE_SCELTO`: sostituire `evento.colore().formatta(evento.colore().getNome())` con `evento.colore().getNome().toLowerCase(Locale.ROOT)` (o `evento.colore().getNome()`).
   - In `case CARTE_SCARTATE`: sostituire `evento.colore().formatta(evento.colore().getNome().toLowerCase())` con `evento.colore().getNome().toLowerCase(Locale.ROOT)`.
   - Ora tutte le frasi prodotte da `DescrittoreEventi` sono stringhe pure indipendenti dal canale di output.

5. **`unolegends.controller.StatoPartitaDto` e `ConvertitoreStato`**
   - In `StatoPartitaDto.Carta`: cambiare il record in `public record Carta(String valore, String colore, boolean giocabile)` rimuovendo il campo `String testo` legato alla CLI.
   - In `ConvertitoreStato`: semplificare `convertiCarta(Carta, boolean)` in `new StatoPartitaDto.Carta(carta.getValoreCarta().getValore(), carta.getColore().getNome(), giocabile)` ed eliminare `convertiCartaInCima` (poiché `coloreAttuale` è già un campo esplicito di `StatoPartitaDto`).

### 3.3 Presentation Layer CLI (`unolegends.ui`)

6. **Nuova classe `unolegends.ui.StileAnsiCli` (package-private, `final`)**
   - Unico posto dell'intero progetto che contiene codici di escape ANSI (`\u001B[31m`, `\u001B[32m`, `\u001B[34m`, `\u001B[33m`, `\u001B[90m` / `\u001B[30m`, `\u001B[0m`).
   - Metodi statici:
     - `String formattaCarta(StatoPartitaDto.Carta carta)`: restituisce `valore + " " + colore.toLowerCase()` avvolto nel codice ANSI corrispondente a `carta.colore()`.
     - `String formattaCartaInCima(StatoPartitaDto.Carta cartaInCima, String coloreAttuale)`: se la carta è `"Nero"` e `coloreAttuale != null`, mostra e colora con `coloreAttuale` (esattamente come faceva prima `getDescrizioneBreve(coloreAttuale)`).
     - `String coloraOpzione(String opzione)`: se l'opzione corrisponde a un colore o termina con il nome di un colore (per `SCELTA_COLORE` e `SCELTA_CARTA`), la restituisce colorata per la stampa in console, senza alterare il valore inviato al controller.

7. **`unolegends.ui.PartitaCli` e `unolegends.ui.InputConsole`**
   - In `PartitaCli.mostraStato`: usare `StileAnsiCli.formattaCartaInCima(stato.cartaInCima(), stato.coloreAttuale())` e `StileAnsiCli.formattaCarta(mano.get(i))`.
   - In `PartitaCli.turnoDopoPesca`: usare `StileAnsiCli.formattaCarta(stato.cartaAppenaPescata())`.
   - In `PartitaCli.rispondiARichiesta`: mostrare a video le opzioni passate per `StileAnsiCli.coloraOpzione(...)`, ma estrarre `String risposta = richiesta.opzioni().get(indice)` dalla lista pura e inviarla a `controller.rispondiInput(risposta)`.

### 3.4 Aggiornamento minimo degli hook nella GUI (`unolegends.ui.gui`)

Senza cambiare layout o grafica della GUI, è necessario aggiornare il punto in cui `PannelloTavolo` istanzia il record `StatoPartitaDto.Carta`:

8. **`unolegends.ui.gui.PannelloTavolo` e `Tema`**
   - **Aggiornamento obbligatorio (`PannelloTavolo.comeCarte`, riga 1136):** la costruzione delle carte della Doppia Pesca passava 4 argomenti (`valore, colore, opzione, false`). Rimosso `testo` da `StatoPartitaDto.Carta`, aggiornare alla firma a 3 argomenti:
     ```java
     carte.add(new StatoPartitaDto.Carta(pulito.substring(0, spazio),
             Character.toUpperCase(colore.charAt(0)) + colore.substring(1), false));
     ```
   - **Verifica sugli altri hook di `PannelloTavolo`:**
     - `PannelloTavolo` non ha mai letto `carta.testo()`: per disegnare mano, scarti e voli legge solo `carta.valore()`, `carta.colore()`, `carta.giocabile()` e `stato.coloreAttuale()`.
     - `aggiornaPilaVisiva()` confronta `.equals(cima)` su `StatoPartitaDto.Carta` (che continua a confrontare valore, colore e `giocabile=false`, invariato).
     - `Tema.senzaAnsi(...)` (usato alle righe 169, 1034, 1040, 1055, 1096, 1129) può essere lasciato invariato (diventa un no-op innocuo su stringhe già pulite) oppure rimosso in seguito; lasciarlo così garantisce zero regressioni visive e mantiene intatta la compatibilità sia con stringhe pulite sia con eventuali codici futuri.

---

## 4. Verifica prima del commit

1. **Controllo isolamento ANSI:** cercare `\u001B` in tutto `src/main/java` e verificare che compaia solo in `unolegends/ui/StileAnsiCli.java` (oltre all'eventuale regex di pulizia in `Tema.java` se mantenuta).
2. **Compilazione pulita:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   ```
3. **Smoke test CLI:** verificare in console che:
   - le carte della mano e la carta in cima compaiano colorate come prima;
   - giocando un Jolly (`+4` o `cambia colore`), la carta in cima assuma il colore scelto;
   - con **L'Acrobata** in partita Standard, la scelta della Doppia Pesca mostri le 2 carte pescate e accetti correttamente l'indice scelto.
4. **Smoke test GUI (`UnoLegendsGui`):** avviare `java -cp out unolegends.ui.gui.UnoLegendsGui` e verificare:
   - che il pannello `CRONACA` e gli avvisi sul tavolo mostrino i messaggi di colore e scarto senza caratteri strani;
   - che giocando un Jolly la scelta del colore e il bagliore del colore attivo attorno agli scarti funzionino come prima;
   - che con **L'Acrobata** il modale della Doppia Pesca disegni entrambe le carte e completi il clic correttamente (`comeCarte`).
5. **Messaggio di commit suggerito:**
   `refactor: sposta formattazione ANSI dal model alla CLI (Model-View Separation)`
