# Audit Architetturale e Conformità alle Dispense del Corso — UnoLegends

Revisione completa dei package del progetto dedicati a **CLI, Controller e Dominio** (`unolegends.ui`, `unolegends.controller`, `unolegends.model`, `unolegends.model.effetti`, `unolegends.model.legend`, `unolegends.domain.rules`, `unolegends.domain.rules.impl`), confrontati esclusivamente con le **27 dispense** del taccuino *Software Process, Quality, and Layered Design*.

---

## Indice
1. [Panoramica dei Flussi](#1-panoramica-dei-flussi)
2. [Riepilogo e Dettaglio delle Incongruenze](#2-riepilogo-e-dettaglio-delle-incongruenze)
   - [Quadro Sinottico](#quadro-sinottico)
   - [Gravità ALTA](#gravità-alta)
   - [Gravità MEDIA](#gravità-media)
   - [Gravità BASSA](#gravità-bassa)
3. [Ambiguità rispetto alle Dispense](#3-ambiguità-rispetto-alle-dispense)
4. [Punti di Forza](#4-punti-di-forza)

---

## 1. Panoramica dei Flussi

Il sistema è strutturato attorno a **due casi d'uso principali**, ciascuno servito da una vista CLI dedicata e da un controller dedicato.

### Caso d'Uso 1 — *Configura Partita* (Setup)

```text
Attore (Utente)
  ──> View: SetupCli.configura()
        ──> Controller: ImpostazioniPartita.getModalitaDisponibili() / getOpzioniConfigurabili() / getLegendDisponibili()
        ──> Controller: ImpostazioniPartita.verificaImpostazioni(...)
              ──> Domain: ConfigurazionePartita.verifica(...) ──> ritorna ErroreConfigurazione (o null)
        ──> Controller: ImpostazioniPartita.avviaPartita(...)
              ──> Domain: new ConfigurazionePartita(...)
              ──> Creator/Factory: PartitaFactory.creaPartita(config)
                    ──> MazzoFactory.creaMazzo() (StandardMazzoFactory / NoMercyMazzoFactory)
                    ──> RegoleDiGioco.standard(opzioni) / noMercy(opzioni)
                    ──> new Giocatore(...) + new PilaDegliScarti(...) + new Partita(...)
              ──> Domain: partita.iniziaGioco()
        <── ritorna istanza di UnoLegendsGame alla View
```

### Caso d'Uso 2 — *Gioca Turno* (Ciclo di gioco)

```text
Attore (Utente)
  ──> View: PartitaCli.gioca()
        ──> Controller (operazione di sistema): UnoLegendsGame.giocaCarta(i) / pescaCarta() /
            passaTurno() / accettaPenalita() / usaAbilita() / rispondiInput(s) / completaDichiarazioneUno(b)
              ──> Domain Coordinator: Partita.<comando>()
                    ──> RegoleDiGioco (IStrategia* + IPassiva del Giocatore)
                    ──> Giocatore / Mazzo / PilaDegliScarti / OrdineDiGioco / Classifica (Information Expert)
                    ──> Ieffetto.attivaEffetto(...)
                    ──> RegistroEventi.registra(EventoPartita)
        ──> Controller (lettura stato ed eventi):
              UnoLegendsGame.prelevaMessaggi() ──> Partita.prelevaEventi() ──> DescrittoreEventi.descrivi(...)
              UnoLegendsGame.richiediStato()   ──> ConvertitoreStato.converti() ──> StatoPartitaDto
        <── Aggiornamento visuale nella View (console CLI)
```

### Valutazione di conformità dei flussi rispetto allo schema del corso
- **Direzione delle dipendenze verticali (`14-Chap12-13-14.pdf`):** **Rispettata** secondo una *strict layered architecture* (`ui` $\rightarrow$ `controller` $\rightarrow$ `model` & `domain.rules`). Nessuna classe in `unolegends.ui` importa tipi del dominio.
- **Inoltro delle operazioni di sistema (`14-Chap12-13-14.pdf`, `17-Chap17.pdf`, `18-Chap18-19.pdf`):** **Rispettato.** La View CLI cattura gli eventi di input e delega subito le operazioni di sistema a `ImpostazioniPartita` e `UnoLegendsGame`, che a loro volta delegano a `Partita` senza trattenere stato di business (evitando l'anti-pattern *Bloated Controller* di `17-Chap17-part2.pdf`).
- **Scostamenti rilevati nei flussi:** contaminazione di formattazione visuale ANSI nel Model (`Colore`, `Carta`) e alcune duplicazioni di regole/validazioni tra i layer (dettagliate di seguito).

---

## 2. Riepilogo e Dettaglio delle Incongruenze

### Quadro Sinottico

| ID | Gravità | Incongruenza | Classi / File Principali |
|---|---|---|---|
| **A1** | 🔴 **ALTA** | Codici ANSI di terminale nel Domain Layer | `Colore`, `Carta`, `EffettoSceltaCartaPescata`, `DescrittoreEventi` |
| **A2** | 🔴 **ALTA** | Package spezzati nel Domain, ciclo e Context accoppiato alle impl | `unolegends.model`, `unolegends.domain.rules`, `RegoleDiGioco` |
| **M1** | 🟠 **MEDIA** | Regola fasi ammesse duplicata e mancato riuso metodi esistenti | `Partita`, `ConvertitoreStato` |
| **M2** | 🟠 **MEDIA** | Ciclo di pesca condizionata duplicato | `StrategiaPescaFinoAGiocabile`, `Partita` |
| **M3** | 🟠 **MEDIA** | `verificaEliminazioni()` omessa nella Doppia Pesca | `Partita` (`pescaConScelta`) |
| **M4** | 🟠 **MEDIA** | Validazione ripetuta in cascata e default nomi nella CLI | `SetupCli`, `ImpostazioniPartita`, `ConfigurazionePartita` |
| **M5** | 🟠 **MEDIA** | Doppio calcolo passive di pesca e accoppiamento col salto turno | `Partita` (`isPenalitaAnnullata`, `applicaPescaForzata`) |
| **M6** | 🟠 **MEDIA** | Record eventi unico pieno di `null` + `switch` su 21 tipi | `EventoPartita`, `TipoEvento`, `DescrittoreEventi` |
| **M7** | 🟠 **MEDIA** | Varianti non canoniche di *Singleton* e *Abstract Factory* | `StandardMazzoFactory`, `NoMercyMazzoFactory`, `MazzoFactory` |
| **B1** | 🟡 **BASSA** | Metodi, valori enum, overload e commenti morti | `Giocatore`, `OriginePesca`, `OrdineDiGioco`, `ConfigurazionePartita`, `MazzoFactory` |
| **B2** | 🟡 **BASSA** | Incoerenze nelle naming convention | `Ieffetto`, `Effetto_*` |
| **B3** | 🟡 **BASSA** | Visibilità `public` ampia dei mutatori interni di `Partita` | `Partita` |
| **B4** | 🟡 **BASSA** | Diagrammi UML e documentazione non allineati al codice | `domain_class_diagram.puml`, `roles_and_patterns.md`, `README.md` |

---

### Gravità ALTA

#### `[A1]` Codici di escape ANSI del terminale cablati nel Domain Layer
- **File / Classi / Metodi:** `Colore.java` (`ansiCode`, `ANSI_RESET`, `formatta`), `Carta.java` (`getDescrizioneBreve`), `EffettoSceltaCartaPescata.java`, `DescrittoreEventi.java`.
- **Problema:** `Colore` e `Carta` formattano il testo con escape ANSI da console direttamente dentro il Model; `EffettoSceltaCartaPescata` usa stringhe ANSI come opzioni di dominio (costringendo a usare `.strip()` per non tagliare il carattere `ESC`); anche `DescrittoreEventi` (nel controller) inietta sequenze ANSI per il terminale.
- **Riferimento alle fonti:** **Model-View Separation Principle** e **Separation of Concerns** (`14-Chap12-13-14.pdf`, `17-Chap17.pdf`, `18-Chap18-19.pdf`, `24-Chap26.pdf`): il Domain layer non deve occuparsi di *come* i dati vengono mostrati o stampati (`ProcessSaleConsole` vive in `UI::Text`), così la logica applicativa resta indipendente dalla tecnologia di output.
- **Soluzione consigliata:** Rimuovere `ansiCode` e `formatta` da `Colore` e i metodi ANSI da `Carta` (lasciando solo `toTestoBase()` o dati puri). Spostare la colorazione ANSI esclusivamente nel package `unolegends.ui`.

#### `[A2]` Incoerenza nei nomi di package del Domain Layer, dipendenza ciclica e Context accoppiato alle implementazioni
- **File / Classi / Metodi:** package `unolegends.model` $\leftrightarrow$ `unolegends.domain.rules` / `.impl` e `RegoleDiGioco.java` (`standard`, `noMercy`).
- **Problema:**
  1. Lo stesso Domain layer è spezzato tra due prefissi diversi (`unolegends.model` e `unolegends.domain.rules`) che dipendono ciclicamente l'uno dall'altro.
  2. `RegoleDiGioco` è sia il *Context* delle Strategy sia la Factory statica che istanzia direttamente tutte le 11 classi concrete di `domain.rules.impl`.
- **Riferimento alle fonti:** **Package naming & Layering** (`14-Chap12-13-14.pdf`: il nome del layer va incluso in modo uniforme nel package, es. `...domain.<partizione>`), **Open-Closed Principle** (`02-CourseKeyPoints.pdf`) e **Simple Factory / Pure Fabrication** (`24-Chap26.pdf`: separare la creazione delle strategie in una `PricingStrategyFactory` dedicata per preservare *Low Coupling* e *High Cohesion*).
- **Soluzione consigliata:** Raccogliere il dominio sotto un prefisso unico (es. `unolegends.domain.*` o `unolegends.model.rules.*`) ed estrarre `standard(...)` e `noMercy(...)` in una `RegoleFactory` (*Simple Factory*), così `RegoleDiGioco` dipende solo dalle interfacce `IStrategia*` e mai da `.impl`.

---

### Gravità MEDIA

#### `[M1]` Regola di dominio sulle fasi ammesse duplicata tra Model e Controller
- **File / Classi / Metodi:** `Partita.java` (`giocaCarta`), `ConvertitoreStato.java` (`convertiMano`).
- **Problema:** La condizione `fase == NORMALE || fase == POST_PESCA || fase == RISPOSTA_STACKING` è cablata sia in `Partita.giocaCarta` sia in `ConvertitoreStato.convertiMano`. Inoltre `Partita.giocaCarta` non riusa `Partita.isCartaGiocabile`, e `ConvertitoreStato` estrae `partita.getGiocatori().get(partita.getIndiceGiocatoreAttivo())` invece di usare `partita.getGiocatoreAttivo()`.
- **Riferimento alle fonti:** **Information Expert**, **Model-View Separation** e **Duplicated Code** (`17-Chap17.pdf`, `17-Chap17-part2.pdf`, `19-Chap20.pdf`); linea guida di `24-Chap26.pdf` (evitare di estrarre figli da aggregati quando esiste già il metodo sull'oggetto).
- **Soluzione consigliata:** Spostare `consenteGiocata()` in `FaseTurno` (*Information Expert*); riusare `isCartaGiocabile` in `giocaCarta` e `getGiocatoreAttivo()` in `ConvertitoreStato`.

#### `[M2]` Ciclo di pesca condizionata duplicato
- **File / Classi / Metodi:** `StrategiaPescaFinoAGiocabile.java` (`pesca`) e `Partita.java` (`applicaPescaFinoA`).
- **Problema:** Entrambi i metodi contengono lo stesso identico ciclo `while (true)` con `pescaSingola`, guardia su `null`, aggiunta alla lista e arresto su condizione `|| isDaEliminare`.
- **Riferimento alle fonti:** **Duplicated Code** (`17-Chap17-part2.pdf`: *"assign the responsibility causing duplicated code to a single element and remove the duplications"*) e **Refactoring** (`19-Chap20.pdf`: *Extract Method*).
- **Soluzione consigliata:** Estrarre in `Partita` un metodo `pescaFinoA(Giocatore, Predicate<Carta>)` privo di evento e richiamarlo sia da `applicaPescaFinoA` sia da `StrategiaPescaFinoAGiocabile`.

#### `[M3]` Bypass di `IStrategiaPesca` e omissione di `verificaEliminazioni()` nella Doppia Pesca
- **File / Classi / Metodi:** `Partita.java` (`pescaCarta`, `pescaConScelta`).
- **Problema:** Con `carteTraCuiScegliere > 1` (passiva dell'Acrobata), `pescaConScelta` non invoca mai `verificaEliminazioni()` (a differenza del ramo normale in `pescaCarta`). Se si combinano `StrategiaPescaSingola` e una `IStrategiaCondizioneSconfitta`, l'eliminazione non scatta.
- **Riferimento alle fonti:** **Protected Variations** (`20-Chap23-24-25.pdf`) e coerenza dei contratti di operazione (`18-Chap18-19.pdf`).
- **Soluzione consigliata:** Chiamare `verificaEliminazioni()` (con eventuale `chiudiTurno()` se il giocatore viene eliminato) anche nei punti di uscita di `pescaConScelta`.

#### `[M4]` Validazione ripetuta in cascata e regola di default nella View CLI
- **File / Classi / Metodi:** `SetupCli.java`, `ImpostazioniPartita.java`, `ConfigurazionePartita.java`.
- **Problema:**
  1. `SetupCli` sostituisce i nomi vuoti con `"Giocatore" + i` direttamente nella View, collocando una regola di default nella UI e rendendo irraggiungibile `ErroreConfigurazione.NOME_VUOTO` nel Model.
  2. All'avvio, verifica e normalizzazione vengono eseguite in `SetupCli` tramite `verificaImpostazioni`, ripetute in `avviaPartita` e ripetute una terza volta nel costruttore di `ConfigurazionePartita`.
- **Riferimento alle fonti:** **Model-View Separation** (`14-Chap12-13-14.pdf`) e **Duplicated Code** (`17-Chap17-part2.pdf`, `19-Chap20.pdf`).
- **Soluzione consigliata:** Spostare la generazione del nome predefinito (se voluta) in un unico punto del Controller/Model; in `ImpostazioniPartita.avviaPartita` convertire una sola volta le stringhe in enum lasciando la guardia al costruttore di `ConfigurazionePartita`.

#### `[M5]` Doppio calcolo delle passive di pesca e accoppiamento implicito col salto turno
- **File / Classi / Metodi:** `Partita.java` (`accettaPenalita`, `applicaPenalitaPesca`, `isPenalitaAnnullata`, `applicaPescaForzata`).
- **Problema:** `regole.calcolaCartePescaForzata` viene invocato due volte consecutive per la stessa penalità; inoltre `isPenalitaAnnullata` deduce l'esenzione dal salto turno dal solo fatto che `carte == 0` (con una ipotetica penalità da 1 carta, `PassivaSalesman` riducendo `1 -> 0` otterrebbe anche l'immunità al salto turno).
- **Riferimento alle fonti:** **High Cohesion** (`17-Chap17-part2.pdf`) e **Polymorphism** (`20-Chap23-24-25.pdf`): non confondere lo sconto numerico con l'immunità al salto turno.
- **Soluzione consigliata:** Calcolare `carteDaPescare` una sola volta e distinguere esplicitamente in `IPassiva` l'immunità completa alla penalità dallo sconto di carte.

#### `[M6]` Record eventi generico a bassa coesione dati + `switch` centrale su 21 tipi
- **File / Classi / Metodi:** `EventoPartita.java`, `TipoEvento.java`, `DescrittoreEventi.java`.
- **Problema:** `EventoPartita` ha 7 campi di cui la maggioranza resta `null`/`0` in quasi tutte le istanze, e ogni nuovo evento richiede modifiche in 3 file diversi (`TipoEvento`, `EventoPartita`, `DescrittoreEventi`).
- **Riferimento alle fonti:** **Data Cohesion / High Cohesion** (`17-Chap17-part2.pdf`), **Polymorphism** e **Replace Conditional with Polymorphism** (`19-Chap20.pdf`, `20-Chap23-24-25.pdf`).
- **Soluzione consigliata:** Sostituire il record unico pieno di `null` con una `sealed interface EventoPartita` e piccoli record coesi per ciascun evento (come già ipotizzato nel Javadoc della classe).

#### `[M7]` Scostamento dalla formulazione canonica del corso per *Singleton* e *Abstract Factory*
- **File / Classi / Metodi:** `StandardMazzoFactory.java`, `NoMercyMazzoFactory.java`, `MazzoFactory.java`.
- **Problema:**
  1. Nelle slide i Singleton usano **lazy initialization** (`if (instance == null)`), costruttore `protected` e `synchronized getInstance()`, mentre qui usano eager init statica e costruttore `private`.
  2. `MazzoFactory` restituisce un solo tipo **concreto** (`Mazzo`), mentre nelle slide *Abstract Factory* restituisce una *famiglia di prodotti astratti* tipizzati a interfacce.
- **Riferimento alle fonti:** **Singleton** (`23-DesignPatternForPOS.pdf`, `24-Chap26.pdf`) e **Abstract Factory** (`22-DesignPatterns.pdf`).
- **Soluzione consigliata:** Scelta valida in Java moderno, ma in sede d'esame va **giustificata esplicitamente** (eager init thread-safe garantita dal classloader JVM; `MazzoFactory` come Factory polimorfica di configurazioni di `Mazzo`), oppure allineata allo schema delle slide se la docente richiede aderenza letterale.
- **Esito (2026-12-10):** il Singleton, prima allineato alle slide (Step 3 delle slide, scelta 3.C), è stato **tolto**: le factory sono senza stato e l'enum `ModalitaDiGioco` ne crea già un'istanza sola, quindi il pattern era ridondante. Motivazione completa in [`refactoring_singleton.md`](../refactoring/refactoring_singleton.md). Il punto 2 resta risolto chiamando `MazzoFactory` *Factory polimorfica*.

---

### Gravità BASSA

#### `[B1]` Metodi, costanti e commenti morti non più utilizzati
- **File / Classi / Metodi:** `Giocatore.java` (`estraiCarta`), `OriginePesca.java` (`VOLONTARIA`), `OrdineDiGioco.java` (`getGiocatori`), `ConfigurazionePartita.java` (overload a 3 argomenti, `haOpzione`, `numeroGiocatori`), `ImpostazioniPartita.java` (overload a 3 argomenti), `MazzoFactory.java`.
- **Problema:** Tutti gli elementi elencati non sono mai richiamati nel codice (e `OriginePesca.VOLONTARIA` tiene vivo un ramo morto in `DescrittoreEventi`). In `MazzoFactory` compaiono `public abstract` ridondanti su un'interfaccia e un commento `//@deprecated` che rimanda al metodo stesso.
- **Riferimento alle fonti:** **Refactoring e pulizia del codice** (`19-Chap20.pdf`: codice breve, compatto, chiaro e privo di elementi obsoleti).
- **Soluzione consigliata:** Rimuovere il codice morto e ripulire `MazzoFactory` lasciando solo `Mazzo creaMazzo();`.

#### `[B2]` Incoerenza nelle naming convention
- **File / Classi / Metodi:** `Ieffetto.java`, `Effetto_Nullo`, `Effetto_Blocca_Turno`, `Effetto_Cambia_colore`, `Effetto_cambio_giro`, `Effetto_pescata_carte`.
- **Problema:**
  1. `Ieffetto` ha la `e` minuscola (a differenza di `IPassiva`, `IStrategia*`).
  2. I 5 effetti iniziali usano `snake_case` misto, mentre gli altri 13 effetti dello stesso package usano `PascalCase`.
  3. Nelle slide del corso il nome della superclasse/pattern va come **suffisso** (`GoSquare`, `PercentDiscountPricingStrategy`), mentre nel progetto è usato come prefisso (`Effetto*`, `Strategia*`, `Passiva*`).
- **Riferimento alle fonti:** **Naming conventions** (`20-Chap23-24-25.pdf`, `24-Chap26.pdf`, `19-Chap20.pdf`).
- **Soluzione consigliata:** Rinominare almeno `Ieffetto` in `IEffetto` e i 5 `Effetto_*` in `PascalCase` (`EffettoNullo`, `EffettoBloccaTurno`, `EffettoCambiaColore`, `EffettoCambioGiro`, `EffettoPescataCarte`).

#### `[B3]` Visibilità `public` ampia dei mutatori interni di `Partita`
- **File / Classi / Metodi:** `Partita.java` (`segnalaSaltoTurno`, `applicaColoreScelto`, `scartaSottoLaCima`, `registraEvento`, ecc.).
- **Problema:** Poiché gli effetti risiedono nel sottopackage `model.effetti`, questi mutatori interni di `Partita` sono stati resi `public` e risultano quindi visibili anche al layer `controller`.
- **Riferimento alle fonti:** **Incapsulamento e visibilità** (`10-OOP vs Procedural programming.pdf`, `16-Chap16.pdf`, `18-Chap18-19.pdf`).
- **Soluzione consigliata:** Passare agli effetti un'interfaccia di contesto ristretta (o collocare `Partita` ed effetti nello stesso package mantenendo visibilità package-private).

#### `[B4]` Artefatti UML e documentazione non allineati all'iterazione corrente
- **File / Classi / Metodi:** `domain_class_diagram.puml`, `roles_and_patterns.md`, `README.md`.
- **Problema:** Riportano ancora `CartaNumero`/`CartaSpeciale`, `EsitoGiocata`/`EsitoGiocataDto` e non documentano `Legend`, `NoMercy`, `OrdineDiGioco`, `Classifica` e `ImpostazioniPartita`.
- **Riferimento alle fonti:** **Unified Process & modelli paralleli** (`03-chap2.pdf`, `16-Chap16.pdf`, `17-Chap17.pdf`: mantenere allineati DCD, diagrammi di interazione e codice dell'iterazione).
- **Soluzione consigliata:** Rigenerare/aggiornare il Class Diagram UML (DCD) e `roles_and_patterns.md` prima della consegna finale.

---

## 3. Ambiguità rispetto alle Dispense

> [!NOTE]
> Le 3 scelte progettuali seguenti non violano direttamente le dispense, ma richiedono attenzione terminologica in sede di discussione d'esame perché le slide trattano configurazioni leggermente diverse o non coprono alcuni pattern adottati.

1. **Ruolo di `unolegends.controller` rispetto al GRASP Controller (`14-Chap12-13-14.pdf` vs `17-Chap17-part2.pdf`):**
   - Nelle slide `17-Chap17-part2.pdf` e `18-Chap18-19.pdf`, il **GRASP Controller** (`Register`) vive dentro il **Domain Layer** e le dispense **non menzionano mai i DTO**.
   - Nel codice attuale, `Partita` svolge il ruolo di coordinatore del dominio, mentre `ImpostazioniPartita`, `UnoLegendsGame`, `ConvertitoreStato`, `DescrittoreEventi` e `StatoPartitaDto` costituiscono l'**Application / Mediation Layer** descritto nell'architettura a 6 layer di `14-Chap12-13-14.pdf` (*"handles presentation layer requests, workflow, session state, consolidation/transformation of disparate data for presentation"*). All'esame conviene presentarlo con questa esatta definizione di `14-Chap12-13-14.pdf`.
2. **Registro Eventi "Pull" (`RegistroEventi`) vs Pattern GoF *Observer* (`23-DesignPatternForPOS.pdf`) e `FaseTurno` vs *State* (`25-OtherDesignPatterns.pdf`):**
   - Le dispense illustrano **Observer** per notificare i cambi di stato del Domain alla UI (`23-DesignPatternForPOS.pdf`) e **State** per variare il comportamento al cambiare dello stato interno (`25-OtherDesignPatterns.pdf`). L'approccio attuale (*pull* con `prelevaMessaggi()` ed enum `FaseTurno`) rispetta pienamente il layering dall'alto verso il basso, ma non applica quei due pattern GoF: verificare se i vincoli d'esame richiedano obbligatoriamente Observer o State.
3. **Pattern citati nei Javadoc ma non spiegati nel dettaglio nelle slide (*Null Object*, *Template Method*, *Command*):**
   - **Null Object** (`Effetto_Nullo`, lista `passive` vuota) **non compare** nelle 27 dispense.
   - **Template Method** (`EffettoConBersaglio`) e **Command** (`AzioneInAttesa`) compaiono **solo nella tabella generale dei 23 pattern GoF** (`22-DesignPatterns.pdf`, `23-DesignPatternForPOS.pdf`, `25-OtherDesignPatterns.pdf`) senza slide dedicate. Sono ottime scelte progettuali, ma vanno motivate autonomamente in sede di discussione.

---

## 4. Punti di Forza

1. **Isolamento rigoroso della UI CLI dal Dominio (`14-Chap12-13-14.pdf`, `17-Chap17.pdf`):** L'intera interfaccia a riga di comando (`unolegends.ui`: `UnoLegendsCli`, `SetupCli`, `PartitaCli`, `InputConsole`) comunica esclusivamente con il layer `controller` (`ImpostazioniPartita`, `UnoLegendsGame`, `StatoPartitaDto`), senza importare **una sola classe** di `unolegends.model` o `unolegends.domain.rules`. Ciò permette di sostituire o affiancare la CLI con altre viste senza toccare il dominio.
2. **Separazione dei Controller per Caso d'Uso (`17-Chap17-part2.pdf`):** La divisione tra `ImpostazioniPartita` (*Configura partita*) e `UnoLegendsGame` (*Gioca turno*), unita all'estrazione di `ConvertitoreStato` e `DescrittoreEventi` come **Pure Fabrication** (`20-Chap23-24-25.pdf`), evita con grande pulizia l'anti-pattern del **Bloated Controller**.
3. **Applicazione esemplare di *Information Expert* e *High Cohesion* nel Dominio (`17-Chap17.pdf`, `17-Chap17-part2.pdf`):** Lo scorporo di `OrdineDiGioco` (unico esperto dello scorrimento circolare, salti, turni extra e congelamenti) e `Classifica` (esperta di terminati, eliminati e podio finale) mantiene `Partita` focalizzata sul coordinamento del turno senza trasformarla in un *Blob Object*. Anche `Giocatore.scambiaManoCon` rispetta fedelmente *Information Expert*.
4. **Uso maturo di *Strategy*, *Composite* e *Polymorphism* (`20-Chap23-24-25.pdf`, `23-DesignPatternForPOS.pdf`, `24-Chap26.pdf`):**
   - L'unificazione di `Carta` sostituendo l'ereditarietà sterile (`CartaNumero`/`CartaSpeciale`) con la composizione su `Ieffetto` elimina sottoclassi quasi identiche (code smell esplicitamente segnalato in `19-Chap20.pdf`).
   - `EffettoComposito` applica il pattern **Composite** in combinazione con **Strategy** esattamente come `CompositePricingStrategy` nel caso di studio POS (`24-Chap26.pdf`), calcolando polimorficamente sia `isAmmessoComeCartaIniziale()` sia `getValorePenalita()` senza `instanceof`.
   - Le 7 famiglie di regole in `RegoleDiGioco` e l'interfaccia `IPassiva` per le abilità dei Legend incarnano **Protected Variations** e **Open-Closed Principle** (`02-CourseKeyPoints.pdf`, `20-Chap23-24-25.pdf`): aggiungere un nuovo effetto, una nuova passiva o una nuova strategia non richiede alcun `if`/`switch` sul tipo dentro `Partita`.
