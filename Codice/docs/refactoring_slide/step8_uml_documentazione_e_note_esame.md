# Step 8 — Allineamento finale di UML, Documentazione e Note Terminologiche per l'Esame

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`../audit_architetturale.md`](../audit_architetturale.md) (`[B4]` + Ambiguità 1–3) · **Step precedente:** [`step7_incapsulamento_contesto_effetti.md`](step7_incapsulamento_contesto_effetti.md)

Una volta congelato il codice negli Step 1–7, questo ultimo step risolve **`[B4]`** riallineando tutti i diagrammi UML e i documenti architetturali allo stato effettivo del sistema rifattorizzato, e fissa il **vocabolario esatto delle dispense della professoressa** per rispondere con rigore alle domande teoriche/architetturali in sede di esame orale (Ambiguità 1–3 dell'audit).

---

## 1. Riferimenti alle dispense del corso

- **Unified Process & Parallel Modeling** (`03-chap2.pdf`, `16-Chap16.pdf`, `17-Chap17.pdf`): nel processo iterativo UP, i modelli di progettazione — in particolare il **Design Class Diagram (DCD)** e i **Sequence Diagram** delle operazioni di sistema — devono riflettere fedelmente le classi, le visibilità, la navigabilità delle associazioni e le firme dell'iterazione consegnata.
- **Layered Architecture & Application/Mediation Layer** (`14-Chap12-13-14.pdf`).
- **GRASP & GoF Design Patterns** (`17-Chap17.pdf`, `17-Chap17-part2.pdf`, `20-Chap23-24-25.pdf`, `22-DesignPatterns.pdf`, `23-DesignPatternForPOS.pdf`, `24-Chap26.pdf`, `25-OtherDesignPatterns.pdf`).

---

## 2. Dettaglio degli artefatti da aggiornare (`[B4]`)

### 2.1 `docs/domain_class_diagram.puml` (Design Class Diagram — DCD)
Oggi il diagramma contiene ancora classi eliminate nelle iterazioni precedenti (`CartaNumero`, `CartaSpeciale`, `EsitoGiocata`, `EsitoGiocataDto`) e non mostra le strutture introdotte dagli Step 3–6 né i refactoring degli Step 1–7. Va aggiornato includendo:
1. **Struttura a package unificata (Step 3):**
   - `unolegends.ui` (`UnoLegendsCli`, `SetupCli`, `PartitaCli`, `InputConsole`, `StileAnsiCli`)
   - `unolegends.controller` (`ImpostazioniPartita`, `UnoLegendsGame`, `ConvertitoreStato`, `DescrittoreEventi`, `StatoPartitaDto`)
   - `unolegends.model` (`Partita`, `OrdineDiGioco`, `Classifica`, `RegistroEventi`, `EventoPartita` sealed, `Carta`, `Colore` puro senza ANSI, `ValoreCarta`, `Mazzo`, `PilaDegliScarti`, `Giocatore`, `ConfigurazionePartita`, `PartitaFactory`, `RegoleFactory`, `RegoleDiGioco`, `MazzoFactory`, `StandardMazzoFactory`, `NoMercyMazzoFactory`, `FaseTurno`, `Accumulo`, `AzioneInAttesa`, `RichiestaInput`)
   - `unolegends.model.effetti` (`IEffetto`, `EffettoNullo`, `EffettoComposito`, `EffettoConBersaglio`, e gli effetti concreti in `PascalCase`)
   - `unolegends.model.legend` (`Legend`, `AbilitaAttiva`, `IPassiva` con `annullaPenalitaPesca` e `modificaPescaForzata`, `Passiva*`)
   - `unolegends.model.rules` e `unolegends.model.rules.impl` (le 7 interfacce `IStrategia*` e le 11 strategie concrete, collegate a `RegoleDiGioco` tramite le sole interfacce e istanziate da `RegoleFactory`).
2. **Notazione UML conforme a `16-Chap16.pdf`:**
   - frecce di navigabilità unidirezionali (mai `ui` $\leftarrow$ `controller` o `controller` $\leftarrow$ `model`);
   - dipendenze tratteggiate (`..>`) per Factory e parametri;
   - corretta visibilità `-` / `~` / `+` su `Partita` e nota sulla scelta (Alternativa A di `refactoring_package.md`, Step 7 saltato) di mantenere `public` i mutatori usati da `model.effetti` per evitare un'interfaccia di sola delega.

### 2.2 `docs/GiocaTurno_Step2_SequenceDiagram.puml` (e flusso Setup)
- Verificare e riallineare i nomi dei metodi e dei partecipanti: `PartitaCli` $\rightarrow$ `UnoLegendsGame.giocaCarta(indice)` $\rightarrow$ `Partita.giocaCarta(indice)` (`fase.consenteGiocata()`, `isCartaGiocabile(...)`, `IEffetto.attivaEffetto(partita)`, `RegistroEventi.registra(EventoPartita.*)`) e successivo ciclo `prelevaMessaggi()` + `richiediStato()`.

### 2.3 `docs/roles_and_patterns.md` e `Codice/README.md`
- Sostituire tutti i riferimenti obsoleti (`CartaNumero`/`CartaSpeciale`, `EsitoGiocataDto`, `Ieffetto`, `Effetto_*`, `unolegends.domain.rules`, `TipoEvento`, colori ANSI nel model).
- Focalizzare la descrizione dell'interfaccia utente sulla **CLI** (`unolegends.ui` + `StileAnsiCli`) che verrà dimostrata all'esame, lasciando comunque un cenno fedele al fatto che `unolegends.ui.gui` resta pienamente compilabile e funzionante sullo stesso `controller` (con `StatoPartitaDto.Carta` privo di `testo`).
- Allineare i nomi dei ruoli architetturali alle definizioni esatte delle dispense (vedi §3 qui sotto).

---

## 3. Allineamento terminologico per l'esame orale (Ambiguità 1–3)

Da inserire come sezione dedicata in `docs/roles_and_patterns.md` (utile anche come traccia di esposizione all'orale):

### 3.1 Ruolo di `unolegends.controller` vs GRASP Controller (`14-Chap12-13-14.pdf` vs `17-Chap17-part2.pdf`)
- **Possibile domanda della docente:** *"Nelle mie slide su GRASP (`17-Chap17-part2.pdf`), il Controller (`Register`) sta dentro il Domain Layer e non esistono DTO. Perché voi avete un package `controller` separato dal `model` con uno `StatoPartitaDto`?"*
- **Risposta allineata alle dispense:**
  Nell'architettura a 6 layer presentata in **`14-Chap12-13-14.pdf`** (*Layered Architecture*), tra il **UI / Presentation Layer** e il **Domain Layer** è previsto esplicitamente l'**Application / Mediation Layer**, la cui responsabilità nelle slide è: *"handles presentation layer requests, workflow, session state, consolidation/transformation of disparate data for presentation"*.
  Nel nostro progetto:
  - `unolegends.controller` (`ImpostazioniPartita`, `UnoLegendsGame`, `ConvertitoreStato`, `DescrittoreEventi`, `StatoPartitaDto`) realizza esattamente questo **Application / Mediation Layer**, disaccoppiando completamente la CLI dai tipi interni del dominio;
  - `Partita` svolge all'interno del **Domain Layer** il ruolo di **Domain Coordinator / Facade di dominio** (analogo a `Register`/`Sale` in `17-Chap17-part2.pdf`), delegando poi ai rispettivi *Information Expert* (`OrdineDiGioco`, `Classifica`, `Giocatore`, `RegoleDiGioco`).

### 3.2 `RegistroEventi` ("pull") vs GoF *Observer* (`23-DesignPatternForPOS.pdf`) e `FaseTurno` vs GoF *State* (`25-OtherDesignPatterns.pdf`)
- **Perché `RegistroEventi` pull anziché *Observer*:**
  La CLI (`PartitaCli`) è intrinsecamente **sincrona e sequenziale** su un unico thread: invia un comando di sistema e attende la risposta prima di ridisegnare il prompt. Con il modello *pull* (`prelevaMessaggi()`), la dipendenza resta strettamente dall'alto verso il basso (`ui` $\rightarrow$ `controller` $\rightarrow$ `model`) senza callback asincroni né rischio di rientro in `Partita` a metà di una transizione di turno, pur mantenendo eventi strutturati (`sealed interface EventoPartita`) immediatamente adattabili a un *Observer* qualora servissero notifiche *push* asincrone.
- **Perché `FaseTurno` enum anziché *State*:**
  In `Partita`, `FaseTurno` governa essenzialmente la **guardia di ammissibilità** iniziale dei comandi (`consenteGiocata()`, `fase == ATTESA_INPUT`, `fase == ATTESA_UNO`), mentre la logica di business vera e propria è già delegata polimorficamente a `RegoleDiGioco`, `IEffetto` e `AzioneInAttesa`. Introdurre 6 classi *State* avrebbe richiesto di esporre i campi interni di `Partita` alle classi stato aumentando l'accoppiamento senza eliminare complessità ciclomativa reale.

### 3.3 Pattern aggiuntivi rispetto alle slide monografiche (*Null Object*, *Template Method*, *Command*)
- **`EffettoNullo` (e lista `passive` vuota):** applica l'idioma *Null Object* (estensione naturale di **GRASP Polymorphism**, `20-Chap23-24-25.pdf`) per evitare `if (effetto != null)` in `Carta` e `Partita`.
- **`EffettoConBersaglio` (*Template Method*) e `AzioneInAttesa` (*Command*):** entrambi presenti nella **tabella ufficiale dei 23 pattern GoF** nelle slide del corso (`22-DesignPatterns.pdf`, `23-DesignPatternForPOS.pdf`, `25-OtherDesignPatterns.pdf`); `EffettoConBersaglio` fattorizza l'algoritmo di selezione/validazione del bersaglio lasciando astratto il passo `applicaAlBersaglio`, mentre `AzioneInAttesa` incapsula l'effetto sospeso e il suo completamento quando il turno transita in `ATTESA_INPUT`.

---

## 4. Verifica finale pre-consegna

1. **Rendering dei diagrammi PlantUML:** verificare che `domain_class_diagram.puml` e `GiocaTurno_Step2_SequenceDiagram.puml` vengano renderizzati senza errori di sintassi PlantUML e non contengano alcun nome di classe obsoleto.
2. **Controllo coerenza globale:** verificare che tutti i link nei file `.md` di `docs/` e `README.md` puntino ai percorsi e ai nomi di package aggiornati (`unolegends.model.rules`, `IEffetto`, `RegoleFactory`, `StileAnsiCli`).
3. **Compilazione finale e verifica sia CLI sia GUI:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   java -cp out unolegends.ui.UnoLegendsCli
   java -cp out unolegends.ui.gui.UnoLegendsGui
   ```
4. **Messaggio di commit suggerito:**
   `docs: aggiorna diagrammi UML, README e roles_and_patterns al codice rifattorizzato`
