# UnoLegends — Mappatura Ruoli, Layer e Pattern

Mappatura aggiornata delle classi, dei layer architetturali e dei pattern adottati nel codice post-refactoring (`Step 1`–`6` di `docs/allineamento_slide/`).

---

## 1. Architettura a Layer (`14-Chap12-13-14.pdf`)

1. **Presentation / UI Layer (`unolegends.ui`, CLI target d'esame; `unolegends.ui.gui` alternativa Swing):**
   - `UnoLegendsCli`: punto di ingresso (`main`), gestisce il menu iniziale.
   - `SetupCli`: caso d'uso *Configura partita* (parla solo con `ImpostazioniPartita`).
   - `PartitaCli`: caso d'uso *Gioca turno* (parla solo con `UnoLegendsGame` e legge `StatoPartitaDto`).
   - `InputConsole` (*Pure Fabrication*): incapsula `BufferedReader` per input sincroni e attesa a tempo (`leggiRigaEntro`).
   - `StileAnsiCli`: unico punto del progetto che applica i codici di escape ANSI per colorare carte e opzioni su console (*Model-View Separation*).
   - `unolegends.ui.gui` (`UnoLegendsGui`, `PannelloSetup`, `PannelloTavolo`, `DisegnoCarte`, `Tema`, `Componenti`): vista grafica Swing alternativa che condivide esattamente lo stesso layer `unolegends.controller` senza importare il dominio.
2. **Application / Mediation Layer (`unolegends.controller`):**
   - `ImpostazioniPartita`: controller del caso d'uso *Configura partita*; espone solo stringhe verso la UI, converte le scelte una sola volta e delega la validazione a `ConfigurazionePartita.verifica(...)` e l'avvio a `PartitaFactory`.
   - `UnoLegendsGame`: facciata/mediatore del caso d'uso *Gioca turno*; inoltra i comandi di sistema a `Partita` senza trattenere stato di business.
   - `ConvertitoreStato` (*Pure Fabrication*): traduce `Partita` nello snapshot immutabile `StatoPartitaDto` (`Fase`, `Carta`, `Accumulo`, `Richiesta`, `Giocatore`).
   - `DescrittoreEventi` (*Pure Fabrication*): traduce i record della gerarchia sigillata `EventoPartita` in frasi pure per la UI tramite `switch` esaustivo.
3. **Domain Layer (`unolegends.model`, `.effetti`, `.legend`, `.rules`, `.rules.impl`):**
   - `Partita`: **Domain Coordinator**; orchestra il turno delegando a `RegoleDiGioco`, `OrdineDiGioco`, `Classifica`, `Giocatore`, `Mazzo`, `PilaDegliScarti` e `IEffetto`. (I mutatori invocati dagli effetti restano `public` per convenzione come da Alternativa A in [`refactoring_package.md`](../refactoring/refactoring_package.md), avendo scelto di non introdurre interfacce di sola delega).
   - `OrdineDiGioco`, `Classifica`, `Giocatore`, `Mazzo`, `PilaDegliScarti`, `FaseTurno` (*Information Expert*): ciascuno gestisce le proprie regole e invarianti (es. `FaseTurno.consenteGiocata()`, `Giocatore.scambiaManoCon`).
   - `PartitaFactory` (*Creator / Factory*) e `RegoleFactory` (*Pure Fabrication / Simple Factory*): istanziano `Partita`, mazzo, giocatori e strategie concrete (`unolegends.model.rules.impl`).
   - `MazzoFactory` (*Factory polimorfica*) + `StandardMazzoFactory` / `NoMercyMazzoFactory` (*Concrete Factory*, senza stato; **non** Singleton: l'unica istanza la crea l'enum `ModalitaDiGioco`, vedi [`refactoring_singleton.md`](../refactoring/refactoring_singleton.md)): costruiscono i mazzi Standard (108 carte) e No Mercy (168 carte).
   - `RegoleDiGioco` (*Context* di 7 famiglie *Strategy* `IStrategia*`) + `IPassiva` / `Passiva*` (*Polymorphism / Protected Variations*): separano immunità completa (`annullaPenalitaPesca` de La Roccia) e sconto numerico (`modificaPescaForzata` di Salesman).
   - `Carta` + `IEffetto` (*Strategy* + *Composite* `EffettoComposito` + *Null Object* `EffettoNullo` + *Template Method* `EffettoConBersaglio`): composizione al posto dell'ereditarietà sterile `CartaNumero`/`CartaSpeciale`.
   - `Legend`, `AbilitaAttiva` (*Information Expert*) e `AzioneInAttesa` (*Command*).
   - `EventoPartita` (`sealed interface` con 21 record coesi, senza campi `null` e senza `TipoEvento`) + `RegistroEventi` (*Pure Fabrication*).

---

## 2. Allineamento Terminologico per l'Esame Orale

### 2.1 Ruolo di `unolegends.controller` vs GRASP Controller (`14-Chap12-13-14.pdf` vs `17-Chap17-part2.pdf`)
- Nelle slide GRASP (`17-Chap17-part2.pdf`), il Controller (`Register`) vive nel Domain Layer e non usa DTO.
- Nell'architettura a 6 layer di **`14-Chap12-13-14.pdf`**, tra UI e Domain Layer è previsto l'**Application / Mediation Layer**, che *"handles presentation layer requests, workflow, session state, consolidation/transformation of disparate data for presentation"*.
- Nel progetto: `unolegends.controller` (`ImpostazioniPartita`, `UnoLegendsGame`, `ConvertitoreStato`, `DescrittoreEventi`, `StatoPartitaDto`) realizza esattamente questo **Application / Mediation Layer**, mentre `Partita` svolge nel **Domain Layer** il ruolo di **Domain Coordinator**.

### 2.2 `RegistroEventi` ("pull") vs GoF *Observer* (`23-DesignPatternForPOS.pdf`) e `FaseTurno` vs GoF *State* (`25-OtherDesignPatterns.pdf`)
- **Perché `RegistroEventi` pull anziché *Observer*:** la CLI (`PartitaCli`) è sincrona e sequenziale su un unico thread. Con il modello *pull* (`prelevaMessaggi()`), le dipendenze restano strettamente dall'alto verso il basso (`ui` $\rightarrow$ `controller` $\rightarrow$ `model`) senza callback asincroni né rischio di rientro in `Partita` a metà turno, pur mantenendo eventi strutturati (`sealed interface EventoPartita`) facilmente adattabili a *Observer*.
- **Perché `FaseTurno` enum anziché *State*:** `FaseTurno` governa solo la guardia di ammissibilità dei comandi (`consenteGiocata()`, `ATTESA_INPUT`, `ATTESA_UNO`), mentre la variabilità di business è già delegata a `RegoleDiGioco`, `IEffetto` e `AzioneInAttesa`. Sei classi *State* avrebbero esposto i campi interni di `Partita` aumentando l'accoppiamento senza ridurre complessità reale.

### 2.3 Pattern aggiuntivi rispetto alle slide monografiche (*Null Object*, *Template Method*, *Command*)
- **`EffettoNullo` (e lista `passive` vuota):** idioma *Null Object* (estensione di **GRASP Polymorphism**, `20-Chap23-24-25.pdf`) per evitare controlli `if (effetto != null)` in `Carta` e `Partita`.
- **`EffettoConBersaglio` (*Template Method*) e `AzioneInAttesa` (*Command*):** presenti nella tabella generale dei 23 pattern GoF (`22-DesignPatterns.pdf`, `23-DesignPatternForPOS.pdf`, `25-OtherDesignPatterns.pdf`); il primo fattorizza la scelta/validazione del bersaglio lasciando astratto `applicaAlBersaglio`, il secondo incapsula l'azione sospesa in `ATTESA_INPUT`.

---

## 3. Terminologia: Attore vs Oggetto di Dominio

- **`Utente` (attore):** persona esterna al sistema che interagisce con `SetupCli` / `PartitaCli` inviando comandi al controller.
- **`Giocatore` (oggetto dominio):** entità interna del Domain Layer creata da `PartitaFactory` e gestita da `Partita` e `OrdineDiGioco`.
