# Step 3 — Unificazione dei package del Dominio, `RegoleFactory` e allineamento Pattern Creazionali

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`audit_architetturale.md`](audit_architetturale.md) (`[A2]`, `[M7]`) · **Step precedente:** [`step2_separazione_ansi_model_view.md`](step2_separazione_ansi_model_view.md) · **Step successivo:** [`step4_deduplicazione_regole_pesca_e_passive.md`](step4_deduplicazione_regole_pesca_e_passive.md)

Questo step risolve l'incongruenza di **Gravità ALTA `[A2]`** e quella di **Gravità MEDIA `[M7]`**:
1. riunisce tutto il Domain Layer sotto un unico prefisso coerente di package;
2. separa in una *Simple Factory* dedicata (`RegoleFactory`) l'istanziazione delle 11 strategie concrete oggi cablata dentro il *Context* `RegoleDiGioco`;
3. allinea l'implementazione del pattern *Singleton* (`StandardMazzoFactory`, `NoMercyMazzoFactory`) e la documentazione di `MazzoFactory` alla formulazione esatta delle dispense della docente.

---

## 1. Problema attuale e riferimenti alle dispense

### Cosa viola oggi il codice
1. **Doppio prefisso per lo stesso layer (`[A2.1]`):** il Domain Layer usa contemporaneamente `unolegends.model` (con `.effetti` e `.legend`) e `unolegends.domain.rules` (con `.impl`). Inoltre `unolegends.model` (`RegoleDiGioco`) importa `unolegends.domain.rules` e `.impl`, mentre `unolegends.domain.rules` importa `unolegends.model` (`Partita`, `Giocatore`, `Carta`, `Colore`, `Accumulo`).
2. **`RegoleDiGioco` è insieme *Context* e *Factory* di tutte le implementazioni concrete (`[A2.2]`):** `RegoleDiGioco` possiede i metodi statici `standard(Set)` e `noMercy(Set)` che fanno `new` di tutte le 11 classi di `rules.impl`. Di conseguenza il *Context* delle Strategy dipende direttamente dal sottopackage `.impl` anziché solo dalle interfacce `IStrategia*`.
3. **Scostamento dalla formulazione canonica di *Singleton* e *Abstract Factory* (`[M7]`):**
   - `StandardMazzoFactory` e `NoMercyMazzoFactory` usano eager initialization statica (`private static final ... INSTANCE = new ...`) e costruttore `private`, mentre le slide del corso presentano la struttura canonica GoF con **lazy initialization**, costruttore `protected` e `public static synchronized getInstance()`.
   - `MazzoFactory` dichiara nel Javadoc di creare *"famiglie di oggetti legate al mazzo"*, ma restituisce un solo tipo concreto `Mazzo`.

### Fonti della docente violate
- **Package Naming & Layering** (`14-Chap12-13-14.pdf`): il nome del layer deve comparire in modo uniforme nei package che lo compongono (es. `<app>.<layer>.<partizione>`), evitando prefissi eterogenei per lo stesso strato logico.
- **Simple Factory / Pure Fabrication + Low Coupling & High Cohesion** (`24-Chap26.pdf`, `02-CourseKeyPoints.pdf`): nel caso di studio POS della docente, `Sale` (il *Context* della strategia di prezzo) conosce **solo** l'interfaccia `ISalePricingStrategy`, mentre la creazione delle strategie concrete è delegata a una classe dedicata `PricingStrategyFactory` (*Pure Fabrication* / *Simple Factory*).
- **Singleton & Abstract Factory** (`22-DesignPatterns.pdf`, `23-DesignPatternForPOS.pdf`, `24-Chap26.pdf`): struttura canonica UML e codice Java del Singleton con istanziazione pigra sincronizzata.

---

## 2. Scelte progettuali e alternative valutate

### Scelta 3.A — Quale prefisso unico adottare per il Domain Layer (`[A2.1]`)

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **3.A1 Unificare tutto sotto `unolegends.model.*`** | Spostare `unolegends.domain.rules` $\rightarrow$ `unolegends.model.rules` e `unolegends.domain.rules.impl` $\rightarrow$ `unolegends.model.rules.impl`, eliminando la cartella `domain/` | Tocca solo i 18 file delle regole + `RegoleDiGioco`; coerente con la terminologia MVC del progetto (`ui`, `controller`, `model`, `model.effetti`, `model.legend`, `model.rules`); storia Git pulitissima | Usa il termine `model` anziché `domain` | ✅ **Scelta** |
| 3.A2 Rinominare tutto `unolegends.model.*` in `unolegends.domain.*` | Spostare 73 file da `model` a `domain` | Usa il termine `domain` di Larman (`14-Chap12-13-14.pdf`) | Diff enorme su quasi tutti i file del progetto e rottura della continuità con i documenti `step2`–`step6` | ❌ Scartata |

> **Nota sulla dipendenza tra `model` e `model.rules`:** spostando anche `RegoleDiGioco`? No: lasciando `Partita`, `Carta`, `Giocatore`, `RegoleDiGioco` in `unolegends.model` ed estraendo `RegoleFactory` (vedi Scelta 3.B), `RegoleDiGioco` importa **solo** le 7 interfacce astratte `unolegends.model.rules.IStrategia*` e **zero** classi concrete di `unolegends.model.rules.impl`! Solo `RegoleFactory` conosce `.impl`. Se si vuole eliminare anche il riferimento incrociato residuo tra `model` e `model.rules`, è possibile spostare `RegoleDiGioco` e `RegoleFactory` dentro `unolegends.model.rules`? Attenzione: `Partita` (in `model`) userebbe `RegoleDiGioco` (in `model.rules`), mentre `IStrategia*` (in `model.rules`) usano `Partita` e `Giocatore` (in `model`). Poiché in Java le strategie operano sulle entità fondamentali del dominio (`Partita`, `Giocatore`, `Carta`), la separazione essenziale richiesta da `24-Chap26.pdf` è che **nessuna classe di `unolegends.model` dipenda da `unolegends.model.rules.impl`** salvo la Factory dedicata (`Dipendenza verso le astrazioni`, *Dependency Inversion* / *Protected Variations*).

### Scelta 3.B — Estrazione di `RegoleFactory` (`[A2.2]`)

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **3.B1 Nuova classe `RegoleFactory` in `unolegends.model`** | Spostare `standard(Set<OpzionePartita>)`, `noMercy(Set<OpzionePartita>)`, `creaRegole(ConfigurazionePartita)` e `SOGLIA_ELIMINAZIONE_NO_MERCY` da `RegoleDiGioco` / `PartitaFactory` in una *Simple Factory* `RegoleFactory` | `RegoleDiGioco` diventa un puro *Context* di Strategy ad alta coesione: importa solo le 7 interfacce `IStrategia*`, mai `rules.impl`; replica esattamente il ruolo di `PricingStrategyFactory` in `24-Chap26.pdf` | Una piccola classe in più (circa 60 righe) | ✅ **Scelta** |
| 3.B2 Lasciare i factory method statici su `RegoleDiGioco` | Nessuna modifica | Una classe in meno | Viola *Low Coupling* e *Open-Closed*: ogni nuova strategia concreta costringe a modificare e ricompilare `RegoleDiGioco` | ❌ Scartata |

### Scelta 3.C — Allineamento di `StandardMazzoFactory`, `NoMercyMazzoFactory` e `MazzoFactory` (`[M7]`)

> **Rivista il 2026-12-10:** la parte sul *Singleton* è stata superata. Il Singleton è stato tolto dalle due factory perché ridondante: sono senza stato e l'enum `ModalitaDiGioco` ne crea già un'unica istanza. Motivazione e alternative in [`../refactoring/refactoring_singleton.md`](../refactoring/refactoring_singleton.md). Resta valida la parte su `MazzoFactory` come *Factory polimorfica*.

| Aspetto | Scelta adottata | Motivazione rispetto alle slide |
|---|---|---|
| **`StandardMazzoFactory` e `NoMercyMazzoFactory` (*Singleton*)** | Allineare alla forma canonica delle slide `23-DesignPatternForPOS.pdf` e `24-Chap26.pdf`: campo `private static ... instance;`, costruttore `protected`, metodo `public static synchronized ... getInstance()` con lazy initialization (`if (instance == null) { instance = new ...(); }`) | Elimina qualsiasi obiezione formale in sede d'esame confrontando il codice riga per riga con il diagramma e lo snippet del Singleton nelle slide della professoressa |
| **`MazzoFactory` (*Factory polimorfica* vs *Abstract Factory*)** | Mantenere l'interfaccia `MazzoFactory` (combinata con *Singleton* esattamente come le factory di `23-DesignPatternForPOS.pdf`), ma **correggere il Javadoc** chiarendo che agisce come **Factory polimorfica** (variante semplificata ad un solo prodotto rispetto all'*Abstract Factory* generale di `22-DesignPatterns.pdf`, perché l'unificazione di `Carta` + `IEffetto` ha eliminato la necessità di gerarchie parallele di prodotti `CartaStandard`/`CartaNoMercy`) | Onestà architetturale rigorosa: trasforma una potenziale critica all'orale in una dimostrazione di padronanza della differenza tra *Factory polimorfica* e *Abstract Factory* |

---

## 3. Dettaglio delle modifiche file per file

1. **Spostamento package delle regole (`18 file`)**
   - Spostare le 7 interfacce `IStrategia*.java` da `src/main/java/unolegends/domain/rules/` a `src/main/java/unolegends/model/rules/` cambiando la dichiarazione `package unolegends.model.rules;`.
   - Spostare le 11 classi `Strategia*.java` da `src/main/java/unolegends/domain/rules/impl/` a `src/main/java/unolegends/model/rules/impl/` cambiando `package` e gli `import` verso `unolegends.model.rules.*`.
   - Rimuovere la directory vuota `src/main/java/unolegends/domain/`.

2. **Creazione di `unolegends.model.RegoleFactory` (*Pure Fabrication / Simple Factory*)**
   - Classe `public final class RegoleFactory` con costruttore `private`.
   - Espone:
     - `public static final int SOGLIA_ELIMINAZIONE_NO_MERCY = 25;`
     - `public static RegoleDiGioco creaPer(ConfigurazionePartita config)` (con `switch` esaustivo su `config.modalita()`)
     - `public static RegoleDiGioco standard(Set<OpzionePartita> opzioni)`
     - `public static RegoleDiGioco noMercy(Set<OpzionePartita> opzioni)`
   - È **l'unica classe** di `unolegends.model` che importa `unolegends.model.rules.impl.*`.

3. **Pulizia di `unolegends.model.RegoleDiGioco` e `PartitaFactory`**
   - Da `RegoleDiGioco`: rimuovere tutti gli 11 `import unolegends.domain.rules.impl.*` e i metodi statici `standard`, `noMercy`, `finePartita`, `accumulo` e `SOGLIA_ELIMINAZIONE_NO_MERCY`. Aggiornare gli `import` delle 7 interfacce a `unolegends.model.rules.*`.
   - In `PartitaFactory`: sostituire il metodo privato `creaRegole(config)` con la chiamata diretta `RegoleFactory.creaPer(config)`.

4. **Allineamento Singleton in `StandardMazzoFactory` e `NoMercyMazzoFactory` + Javadoc `MazzoFactory`**
   - In entrambe le factory:
     ```java
     private static StandardMazzoFactory instance;

     protected StandardMazzoFactory() {
     }

     public static synchronized StandardMazzoFactory getInstance() {
         if (instance == null) {
             instance = new StandardMazzoFactory();
         }
         return instance;
     }
     ```
   - Aggiornare il Javadoc di `MazzoFactory` per descrivere chiaramente il ruolo di interfaccia Factory polimorfica combinata con *Singleton* (`23-DesignPatternForPOS.pdf`).

5. **Controllo hook GUI (`unolegends.ui.gui`)**
   - `UnoLegendsGui`, `PannelloSetup` e `PannelloTavolo` non importano alcun package di dominio (`model` o `domain.rules`), quindi non richiedono alcuna modifica di `import` o chiamata.

---

## 4. Verifica prima del commit

1. **Verifica architetturale degli `import`:**
   - Controllare che la cartella `src/main/java/unolegends/domain` non esista più.
   - Controllare che `unolegends.model.rules.impl` sia importato **esclusivamente** da `RegoleFactory.java`.
2. **Compilazione pulita:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   ```
3. **Smoke test CLI:** avviare sia una partita Standard (con Stacking + Endless) sia una partita No Mercy, verificando la creazione del mazzo da 108 e da 168 carte e il funzionamento delle regole.
4. **Smoke test GUI (`UnoLegendsGui`):** avviare `java -cp out unolegends.ui.gui.UnoLegendsGui`, provare l'avvio di una partita Standard e di una No Mercy verificando che mazzo, regole e badge dello stacking si mostrino correttamente.
5. **Messaggio di commit suggerito:**
   `refactor: unifica package rules in model, estrai RegoleFactory e allinea Singleton`
