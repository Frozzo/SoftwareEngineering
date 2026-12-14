# UnoLegends — Documentazione Tecnica Completa del Codice, Architettura e Flussi Dati

Questo documento descrive **nel dettaglio e in modo fedele al codice sorgente attuale** l'architettura, le classi, lo stato interno, i design pattern e tutti i flussi dati/controllo del progetto **UnoLegends** (situato in `SoftwareEngineering/Codice/src/main/java`).

---

## 1. Avvio e Compilazione

Dalla cartella `SoftwareEngineering/Codice` (PowerShell):

```powershell
javac -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
java -cp out unolegends.ui.UnoLegendsCli
```

La CLI apre un **menu di setup** (modalità, opzioni come Endless, numero di giocatori da 2 a 6 e nomi) e poi avvia una partita hotseat con mazzo standard (108 carte). Dallo Step 3; dettagli e motivazioni in [`docs/iterazioni/step3_terza_iter.md`](docs/iterazioni/step3_terza_iter.md).

---

## 2. Architettura a Strati (Layering) e Regole di Dipendenza

Il sistema è organizzato in **4 macro-strati / 5 package** con separazione netta tra presentazione, coordinamento casi d'uso, modello di dominio e strategie di regole:

```text
┌─────────────────────────────────────────────────────────────────────────┐
│  VIEW / UI  (package: unolegends.ui)                                    │
│  CLI: UnoLegendsCli, SetupCli, PartitaCli, InputConsole, StileAnsiCli   │
│  GUI (ui.gui): UnoLegendsGui, PannelloSetup, PannelloTavolo, ...        │
│  - Dipende SOLO da unolegends.controller.*                              │
│  - NON importa né riceve MAI classi di unolegends.model.*               │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ comandi + DTO immutabili
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│  APPLICATION / MEDIATION LAYER  (package: unolegends.controller)        │
│  ImpostazioniPartita, UnoLegendsGame, ConvertitoreStato,                │
│  DescrittoreEventi, StatoPartitaDto (record con Fase, Carta, ...)       │
│  - Unico punto d'ingresso della UI                                      │
│  - Avvia la partita tramite PartitaFactory                              │
│  - Converte oggetti del model in DTO immutabili (dati puri)             │
│  - Traduce gli eventi sigillati e le richieste in frasi per la UI       │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ delega operazioni di dominio
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│  MODEL / DOMINIO  (package: unolegends.model)                           │
│  Partita (Coordinator), OrdineDiGioco, Classifica, RegistroEventi,      │
│  Giocatore, Mazzo, PilaDegliScarti, Carta, Colore, ValoreCarta,         │
│  StatoGiocatore, ModalitaDiGioco, OpzionePartita, ConfigurazionePartita,│
│  IEffetto + model.effetti, Legend + model.legend, FaseTurno,            │
│  AzioneInAttesa, RichiestaInput, TipoRichiesta, EventoPartita (sealed), │
│  PartitaFactory, RegoleFactory, MazzoFactory, Standard/NoMercyMazzoF.,  │
│  RegoleDiGioco                                                          │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │ Protected Variations (Strategy)
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│  DOMAIN RULES  (packages: unolegends.model.rules / .impl)               │
│  Interfacce IStrategia* e implementazioni standard/No Mercy/Endless     │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 3. Catalogo Completo delle Classi e Responsabilità

### 3.1 Package `unolegends.ui`

La CLI è divisa come il controller e la GUI: una classe per caso d'uso più una per l'input (dettagli e motivazioni in `docs/refactoring/refactoring_cli.md`). Solo `UnoLegendsCli` è pubblica; le altre sono package-private.

- **`UnoLegendsCli`** (`final class`, costruttore privato, entrypoint `main`): menu iniziale (`0` nuova partita, `1` esce), poi `new SetupCli(input).configura()` e `new PartitaCli(controller, input).gioca()`.
- **`SetupCli`** (caso d'uso *Configura partita*, gemello di `PannelloSetup`): `configura()` chiede modalità, una domanda sì/no per ogni opzione configurabile, numero e nomi dei giocatori e, se servono, i Legend; se `ImpostazioniPartita.verificaImpostazioni` rifiuta le scelte mostra il motivo e ripete. Restituisce l'`UnoLegendsGame` creato da `avviaPartita`.
- **`PartitaCli`** (caso d'uso *Gioca turno*, gemello di `PannelloTavolo`): `gioca()` a ogni iterazione stampa i messaggi degli eventi (`controller.prelevaMessaggi()`), legge lo stato (`controller.richiediStato()`) e fa un unico `switch` esaustivo su `stato.fase()`: `turnoNormale`, `turnoRispostaStacking`, `turnoDopoPesca`, `rispondiARichiesta`, dichiarazione UNO (`SECONDI_PER_UNO` = 5), fine partita. `mostraStato` stampa la tabella dei giocatori (carte, stato, chi è di turno, Legend e ricarica) e il senso di gioco; `mostraClassifica` la classifica finale.
- **`InputConsole`** (Pure Fabrication, l'unica che conosce il `BufferedReader`): `leggiRiga`, `leggiScelta` (prompt `> `), `chiediSiNo`, `chiediNumero(domanda, min, max)`, `scegliDaElenco(titolo, opzioni)` (elenco numerato da 0, ripete finché l'indice non è valido; usato per modalità, Legend e richieste di input), `leggiRigaEntro(secondi)` (attesa con `ready()` per la finestra UNO) e `convertiInNumeroPositivo(testo)`.

- **`StileAnsiCli`** *(Pure Fabrication)*: unico punto del progetto che conosce i codici di escape ANSI del terminale, formattando le carte e colorando le opzioni mostrate in console a partire dai dati puri di `StatoPartitaDto`.

### 3.1-bis Package `unolegends.ui.gui` (interfaccia grafica)

Alternativa grafica alla CLI, in Swing (incluso nel JDK). Avvio: `java -cp out unolegends.ui.gui.UnoLegendsGui`.
Rispetta la stessa regola della CLI: importa solo `unolegends.controller` (comandi di `UnoLegendsGame`, stato da `StatoPartitaDto`).

- **`UnoLegendsGui`**: `main`, finestra; alterna la schermata di setup e il tavolo con accanto la "Cronaca" (messaggi degli eventi).
- **`PannelloSetup`**: modalità, opzioni (interruttori), numero di giocatori, nomi e Legend. Le scelte le elenca e le verifica il controller (`verificaImpostazioni` a ogni modifica: il pulsante di avvio si abilita solo con scelte valide).
- **`PannelloTavolo`**: tavolo disegnato con Java2D. Il giocatore di turno è in basso con la mano scoperta, gli altri seduti intorno in ordine di gioco; al centro mazzo (cliccabile per pescare) e scarti con il colore attivo, l'anello del senso di gioco e il badge dello stacking. Si gioca cliccando le carte (quelle giocabili, segnalate dal DTO, sono illuminate). Un unico `switch` sulla fase decide la finestra da mostrare: scelta del colore/bersaglio/carta (`rispondiInput`), pulsante UNO con 5 secondi (`completaDichiarazioneUno`), classifica finale. Opzione hotseat: al cambio di turno la mano resta coperta finché il nuovo giocatore non clicca. Le animazioni (carte giocate e pescate) si ricavano confrontando due stati consecutivi.
- **`DisegnoCarte`**: disegna fronte e retro delle carte da valore e colore (stringhe del DTO), senza immagini esterne.
- **`Tema`**, **`Componenti`**: colori, caratteri e componenti Swing con lo stile del gioco.

Per la GUI e per la CLI il DTO espone le carte come tipo interno `StatoPartitaDto.Carta(valore, colore, giocabile)` (dati puri senza ANSI), più `coloreAttuale` e `carteNelMazzo`. `giocabile` lo calcola il controller con `Partita.isCartaGiocabile` solo nelle fasi in cui `giocaCarta` è ammesso (`FaseTurno.consenteGiocata()`).

### 3.2 Package `unolegends.controller`

Dal refactoring del 2026-11-30 il package ha **un controller per caso d'uso** più due classi di supporto (dettagli e motivazioni in `docs/refactoring/refactoring_controller.md`).

- **`ImpostazioniPartita`** *(GRASP Controller del caso d'uso "Configura partita")*: classe `final` con soli metodi statici, solo stringhe verso la UI.
  - `getModalitaDisponibili() : List<String>`, `getOpzioniConfigurabili(String modalita) : List<String>` (le opzioni obbligatorie della modalità non compaiono) e `descriviOpzione(String) : String`;
  - `getMinimoGiocatori()` / `getMassimoGiocatori()`;
  - `verificaImpostazioni(String modalita, Set<String> opzioni, List<String> nomi) : String`: converte le stringhe in `ModalitaDiGioco` / `OpzionePartita`, chiama `ConfigurazionePartita.verifica(...)` e traduce l'eventuale `ErroreConfigurazione` in frase; restituisce `null` se le scelte sono valide.
  - `avviaPartita(String modalita, Set<String> opzioni, List<String> nomi) : UnoLegendsGame`: crea la `ConfigurazionePartita`, chiama `PartitaFactory.creaPartita(config)` e `iniziaGioco()`, e restituisce il controller della partita. Le scelte vanno verificate prima: se non sono valide lancia `IllegalArgumentException` (errore di programmazione della UI).
  - Legend (Step 6): `richiedeLegend(Set<String> opzioni)` dice se le opzioni scelte prevedono i Legend; `getLegendDisponibili()` e `descriviLegend(String)` li elencano; `getNomePredefinito(int)` espone il nome di default dal dominio. `verificaImpostazioni` e `avviaPartita` ricevono sempre 4 parametri (con `List<String> legend`) e convertono le scelte una sola volta tramite `convertiScelte`.
  - Nomi e descrizioni di modalità, opzioni e Legend sono **campi degli enum del model** (`getNome()`, `getDescrizione()`, ...); qui si compongono solo le frasi (`descriviLegend`, `messaggioPer(ErroreConfigurazione)`) e si riconoscono le scelte dal nome (`modalitaDaNome`, `opzioneDaNome`, `legendDaNome`).
  - Nessun DTO e nessuna classe di eccezione per il setup: solo stringhe, e l'errore come valore restituito.
- **`UnoLegendsGame`** *(GRASP Controller / GoF Facade del caso d'uso "Gioca turno")*:
  - Mantiene `private final Partita partita` e un `ConvertitoreStato`; il costruttore è package-private (lo chiama `ImpostazioniPartita.avviaPartita`).
  - API esposte alla UI:
    - `richiediStato() : StatoPartitaDto` — delega a `ConvertitoreStato`.
    - `giocaCarta(int indiceCarta) : boolean` — inoltra a `partita.giocaCarta(...)`; `true` se la giocata è accettata (completata oppure in attesa di input).
    - `rispondiInput(String risposta) : boolean` — unico punto per rispondere a qualunque richiesta di input; inoltra a `partita.rispondiInput(...)`.
    - `completaDichiarazioneUno(boolean unoDichiarato) : boolean` — inoltra a `partita.completaDichiarazioneUno(...)`; `true` se il comando è accettato (la penalità arriva come evento).
    - `pescaCarta() : boolean` — inoltra a `partita.pescaCarta()`.
    - `passaTurno() : boolean` — inoltra a `partita.passaTurno()`.
    - `accettaPenalita() : boolean` (Step 5) — inoltra a `partita.accettaPenalita()`.
    - `usaAbilita() : boolean` (Step 6) — inoltra a `partita.usaAbilita()`; se l'abilità chiede un bersaglio la fase diventa `ATTESA_INPUT` e si risponde con `rispondiInput`.
    - `prelevaMessaggi() : List<String>` — preleva gli `EventoPartita` registrati da `Partita` e li fa raccontare da `DescrittoreEventi`.
- **`ConvertitoreStato`** *(Pure Fabrication, package-private)*: costruisce lo `StatoPartitaDto` da `Partita`. Contiene `convertiFase` (`FaseTurno` → `StatoPartitaDto.Fase`), `convertiCarta` (dati puri senza ANSI), `convertiGiocatori` + `descriviStato`, `convertiAccumulo`, `abilitaDisponibile`, `convertiRichiesta` + `messaggioPer(TipoRichiesta)`.
- **`DescrittoreEventi`** *(Pure Fabrication, package-private)*: `descrivi(EventoPartita) : String`, con `switch` esaustivi sui 21 record della `sealed interface EventoPartita` e su `OriginePesca` (senza formattazione ANSI). Per un evento nuovo il ramo va scritto qui.
- **`StatoPartitaDto`** *(DTO immutabile)*:
  - È un `record` ed è l'**unico DTO** del progetto. Componenti: `fase` (`Fase`), `nomeGiocatoreAttivo` (`String`), `mano` (`List<String>`, copia immutabile), `cartaInCima` (`String`), `cartaAppenaPescata` (`String`, solo in `POST_PESCA`), `richiestaInput` (`Richiesta`, solo in `ATTESA_INPUT`), `giocatori` (`List<Giocatore>`), `sensoOrario` (`boolean`), `classifica` (`List<String>`, solo in `TERMINATA`), `accumulo` (Step 5), `abilitaDisponibile` (Step 6: nome dell'abilità che il giocatore di turno può usare ora, oppure `null`). Il metodo `nomeVincitore()` restituisce il primo della classifica.
  - Tipi interni (prima erano i file `FaseTurnoDto`, `RichiestaInputDto`, `GiocatoreDto`):
    - `StatoPartitaDto.Fase` *(enum)*: copia di `FaseTurno` per la UI, che non può importare il model;
    - `StatoPartitaDto.Richiesta` *(record)*: `messaggio` (scritto dal controller), `opzioni`;
    - `StatoPartitaDto.Giocatore` *(record)*: `nome`, `numeroCarte`, `stato` (già tradotto: "in gioco", "congelato", "terminato al posto n. X", "eliminato"), `diTurno`, e dallo Step 6 `legend` (nome, `null` senza Legend) e `ricaricaAbilita` (0 = pronta).

### 3.3 Package `unolegends.model` — Entità Core

- **`Carta`** *(classe concreta e `final`)*:
  - Campi: `colore`, `valore`, `effetto`.
  - Costruttori: `Carta(Colore, ValoreCarta, IEffetto)` e `Carta(Colore, ValoreCarta)`, che usa `EffettoNullo` (carte numeriche).
  - `toTestoBase()` produce `"<valore> <colore minuscolo>"` (es. `"7 rosso"`), puro dato di dominio privo di codici ANSI (la formattazione ANSI vive in `StileAnsiCli` dentro `unolegends.ui`).
  - **Perché una sola classe:** prima c'erano la classe astratta `Carta` e le sottoclassi `CartaNumero` e `CartaSpeciale`, identiche tranne per il fatto che `CartaNumero` usava sempre `EffettoNullo`. Il comportamento di una carta dipende solo dal suo `IEffetto` (Strategy + Null Object), quindi l'ereditarietà non aggiungeva nulla. Con una sola classe le carte numeriche con effetto della No Mercy (0 e 7) non richiedono classi nuove, e sparisce l'unico `instanceof` del codice.
- **`Colore`** *(enum)*:
  - Valori puri di dominio (senza codici ANSI): `ROSSO("Rosso")`, `VERDE("Verde")`, `BLU("Blu")`, `GIALLO("Giallo")`, `NERO("Nero")`.
- **`ValoreCarta`** *(enum)*:
  - Numeriche: `ZERO("0")` .. `NOVE("9")`.
  - Azione: `PIU_DUE("+2")`, `BLOCCA_TURNO("blocca turno")`, `CAMBIA_GIRO("cambia giro")`.
  - Nere speciali: `CAMBIA_COLORE("cambia colore")`, `PIU_QUATTRO("+4")` (in No Mercy il +4 esiste anche colorato).
  - No Mercy (Step 4): azioni colorate `SCARTA_TUTTO`, `SALTA_TUTTI`; jolly `CAMBIO_GIRO_PIU_QUATTRO("+4 cambio giro")`, `PIU_SEI("+6")`, `PIU_DIECI("+10")`, `ROULETTE("roulette colore")`.
  - Utility statica: `fromInt(int)` (0..9).
- **`Giocatore`** *(GRASP Information Expert)*:
  - Campi: `nome` (`String`), `mano` (`List<Carta>`), `stato` (`StatoGiocatore`, iniziale `IN_GIOCO`); dallo Step 6 `legend` (`null` senza Legend), `passiva` (una sola `IPassiva`: quella del Legend, `IPassiva.NESSUNA` senza Legend, oppure `PassivaColoreLibero` per il turno di Arcobaleno), `abilitaAttiva` (`AbilitaAttiva`, `null` senza Legend), `turniCongelati`.
  - Legend (Step 6): `getPassiva()`, `isBersagliabile()` (no se congelato o Ghost), `isImmuneAlBlocca()`, `isCongelato()`, `partecipaAiTurni()` (in gioco e non congelato); `consumaTurnoCongelato`, `iniziaTurno` (scala la ricarica), `terminaTurno` (rimette la passiva del Legend) sono package-private e li usa `Partita`; `congela` e `sostituisciPassivaPerIlTurno` sono `public` perché li usano gli effetti del package `model.effetti` (Congela, Arcobaleno).
  - Stato: `getStato()`, `isInGioco()`; `segnaComeTerminato()` e `segnaComeEliminato()` sono package-private, usati solo da `Partita`; `svuotaMano()` e `riceviCarte()` sono `public` per la rotazione delle mani (carta 0) e Gifted card; `scambiaManoCon(altro)` (`public`) scambia due mani intere ed è usato dalla carta 7 e da Scambia mazzo (Information Expert: riguarda solo i due giocatori, quindi non passa da `Partita`).
  - Metodi: `getNome()`, `getMano()` (restituisce `Collections.unmodifiableList(mano)`), `getCartaInPosizione(int)` (ritorna `null` se indice fuori range), `rimuoviCarta(Carta)` (rimuove proprio quella carta, per identità; usato quando la giocata si completa dopo una risposta), `aggiungiCarta(Carta)`.
- **`Mazzo`** *(GRASP Information Expert)*:
  - Campo: `carte` (`Deque<Carta>` implementata con `ArrayDeque`).
  - `prelevaCarta()` esegue `carte.pollFirst()` (ritorna `null` se vuoto).
  - `isVuoto()`, `getNumeroCarte()`, `mischia()` (copia in `ArrayList`, `Collections.shuffle`, reinserisce nella `Deque`).
  - `rimescolaDaScarti(PilaDegliScarti)`: estrae tutte le carte dagli scarti tranne quella in cima, le aggiunge al mazzo e chiama `mischia()`.
  - `aggiungiCarteERimescola(Collection<Carta>)`: rimette in circolo le carte di un giocatore eliminato.
  - `aggiungiInFondo(Carta)` (Step 6): rimette una carta in fondo, senza rimescolare (Doppia pesca).
- **`StatoGiocatore`** *(enum, Step 3)*: `IN_GIOCO`, `TERMINATO` (ha finito le carte e ha un posto in classifica), `ELIMINATO`. Si chiama `IN_GIOCO` e non `ATTIVO` perché "giocatore attivo" indica già il giocatore di turno.
- **`PilaDegliScarti`** *(GRASP Information Expert)*:
  - Campo: `scarti` (`List<Carta>`).
  - `getCartaInCima()` restituisce l'ultimo elemento della lista: la pila non è mai vuota (la prima carta la mette `PartitaFactory`, il rimescolamento lascia la cima).
  - `aggiungiCarta(Carta)` aggiunge in coda.
  - `estraiCartePerRimescolamento()`: se `scarti.size() <= 1` ritorna lista vuota; altrimenti rimuove la carta in cima, copia le restanti carte da rimescolare, svuota `scarti` e reinserisce la sola carta in cima.

### 3.4 Package `unolegends.model.effetti` e `unolegends.model.legend` — Effetti, Legend e Interazione

Dal 2026-12-02 gli effetti (`IEffetto`, `EffettoConBersaglio` e tutte le classi `Effetto*` in `PascalCase`) stanno nel sottopackage `unolegends.model.effetti`, mentre `Legend`, `AbilitaAttiva`, `IPassiva` e le classi `Passiva*` stanno in `unolegends.model.legend`. `RichiestaInput`, `TipoRichiesta`, `AzioneInAttesa` ed `EventoPartita` restano in `unolegends.model`. Poiché in Java un sottopackage è un package distinto, i metodi di `Partita` (e di `Giocatore`, `EventoPartita`, `AbilitaAttiva`) usati dagli effetti e dalle passive sono `public`; per convenzione li chiamano solo il model, gli effetti e le passive, mai il controller (motivazioni in `docs/refactoring/refactoring_package.md` e `docs/refactoring_slide/step7_incapsulamento_contesto_effetti.md`).

- **`IEffetto`** *(interfaccia Strategy / Command per gli effetti delle carte)*:
  - `void attivaEffetto(Partita partita)` (astratto).
  - Metodi `default` per supportare effetti con input opzionale (ricevono `Partita` perché alcune richieste, come la scelta di un giocatore bersaglio, dipendono dallo stato del gioco):
    - `getRichiestaInput(Partita partita)` → default `null`.
    - `validaRispostaInput(String risposta, Partita partita)` → default `risposta == null` se non richiede input, altrimenti `risposta != null`.
    - `attivaEffetto(Partita partita, String risposta)` → default verifica che non serva input e chiama `attivaEffetto(partita)`.
- **`EffettoNullo`** *(Null Object)*: `attivaEffetto` vuoto. Usato da tutte le carte numeriche (`new Carta(colore, valore)`).
- **`EffettoBloccaTurno`**: chiama `partita.bloccaProssimo()` (che controlla `isImmuneAlBlocca()` prima di `segnalaSaltoTurno()`).
- **`EffettoCambioGiro`**: chiama `partita.cambioGiro()`.
- **`EffettoPescataCarte`**:
  - Campi: `numeroCarteDaPescare` (`int`: 2, 4, 6 o 10) e `origine` (`OriginePesca`).
  - `attivaEffetto(Partita)`: dallo Step 5 chiama solo `partita.applicaPenalitaPesca(numeroCarteDaPescare, origine)`. L'effetto **non sa se lo stacking è attivo**: senza stacking `Partita` fa pescare subito il successivo e gli fa saltare il turno (come prima), con lo stacking aggiunge all'accumulo.
  - `getValorePenalita()` restituisce `numeroCarteDaPescare` (Step 5).
- **`EffettoCambiaColore`**:
  - `attivaEffetto(Partita)` (senza risposta) lancia `IllegalStateException`.
  - `getRichiestaInput(Partita)` ritorna `RichiestaInput(TipoRichiesta.SCELTA_COLORE, ["Rosso", "Verde", "Blu", "Giallo"])`.
  - `validaRispostaInput(String, Partita)` controlla se la stringa (case-insensitive, trimmed) corrisponde a uno dei 4 colori (escluso `NERO`).
  - `attivaEffetto(Partita, String)` converte la stringa in `Colore` e chiama `partita.applicaColoreScelto(colore)`.
- **Effetti No Mercy (Step 4)** — tutto il lavoro sta nell'effetto, che riceve `Partita` (scelta 4.B):
  - **`EffettoScambiaMano`** (carta 7): richiesta `SCELTA_GIOCATORE` fra gli avversari in gioco, poi scambio delle mani con `Giocatore.scambiaManoCon`. Se la 7 è l'ultima carta non chiede nulla e non scambia (ha vinto).
  - **`EffettoPassaMani`** (carta 0): ogni giocatore in gioco passa la mano al successivo nel senso di gioco (`Partita.getGiocatoriPartecipantiNelSensoDiGioco()`). Se lo 0 è l'ultima carta non fa nulla.
  - **`EffettoScartaColore`** (Scarta tutto): toglie dalla mano di chi gioca tutte le carte del colore attivo e le mette negli scarti **sotto** la carta in cima (`Partita.scartaSottoLaCima`), senza attivarne gli effetti.
  - **`EffettoTurnoExtra`** (Salta tutti): `Partita.concediTurnoExtra()`; il giocatore rigioca un turno completo.
  - **`EffettoRoulette`** (jolly roulette): riusa `EffettoCambiaColore` per scegliere il colore, poi `Partita.applicaPescaFinoA(vittima, carta -> colore uguale, ROULETTE)` e `segnalaSaltoTurno()`. Un jolly nero non conta come carta del colore scelto.
  - `IEffetto.getValorePenalita()` (default `0`, Step 5): valore di pesca usato dallo stacking. Vale il numero di carte per le carte di pesca, 0 per tutte le altre (roulette compresa, che non si accumula).
  - `IEffetto.isAmmessoComeCartaIniziale()` (default `true`): i quattro effetti 7, 0, Scarta tutto e Salta tutti restituiscono `false`, così `PartitaFactory` non li scopre come prima carta.
- **`EffettoComposito`** *(GoF Composite)*:
  - Campo: `List<IEffetto> effetti`.
  - Usato per la carta `+4`, che compone `[EffettoCambiaColore, EffettoPescataCarte(4)]`, e per i jolly No Mercy: `+4 cambio giro` = `[EffettoCambiaColore, EffettoCambioGiro, EffettoPescataCarte(4)]`, `+6`/`+10` = `[EffettoCambiaColore, EffettoPescataCarte(6/10)]`.
  - `isAmmessoComeCartaIniziale()` è vero solo se lo è per tutti i sotto-effetti.
  - `getValorePenalita()` è la somma dei valori dei sotto-effetti (Step 5): +4 cambio giro vale 4, +6 vale 6.
  - `getRichiestaInput(Partita)` restituisce la prima richiesta non nulla tra i sotto-effetti.
  - `validaRispostaInput(String, Partita)` delega la validazione al primo sotto-effetto con richiesta di input.
  - `attivaEffetto(Partita, String)` esegue tutti i sotto-effetti in ordine: passa `risposta` al primo sotto-effetto che richiede input, e chiama `attivaEffetto(partita)` senza argomenti su tutti gli altri.
- **`RichiestaInput`**: oggetto valore immutabile del dominio con `tipo` (`TipoRichiesta`) e `opzioni` (`List<String>`). Non contiene testo per l'utente.
- **`TipoRichiesta`** *(enum)*: `SCELTA_COLORE`, `SCELTA_GIOCATORE` (carta 7 dallo Step 4, abilità attive dallo Step 6), `SCELTA_CARTA` (Step 6, Doppia pesca).
- **`AzioneInAttesa`** *(record package-private, GoF Command)*: `(IEffetto effetto, Consumer<String> completamento)`. L'effetto sa cosa chiedere e validare; il completamento è ciò che `Partita` esegue quando arriva una risposta valida.
- **`FaseTurno`** *(enum)*: `NORMALE`, `POST_PESCA`, `ATTESA_INPUT`, `ATTESA_UNO`, `RISPOSTA_STACKING` (Step 5), `TERMINATA`. Espone `consenteGiocata()` (*Information Expert*: `NORMALE`, `POST_PESCA`, `RISPOSTA_STACKING`). Vedi sezione 4.
- **`Accumulo`** *(record immutabile, Step 5)*: `(int totale, int valoreUltimaCarta, int numeroCarte, OriginePesca originePrimaCarta)`. Accumulo dello stacking; `Partita` lo sostituisce con `aggiungi(valore)` a ogni risposta. `getOriginePenalita()` restituisce l'origine della carta se l'accumulo è una carta sola, altrimenti `ACCUMULO` (servirà a La Roccia, immune solo al +2 singolo).
- **`EventoPartita`** *(`sealed interface`)*: gerarchia chiusa di 21 record coesi (senza campi `null` e senza `TipoEvento`): `PescaVolontaria`, `PescaForzata`, `TurnoSaltato`, `SensoInvertito`, `ColoreScelto`, `UnoDichiarato`, `GiocatoreTerminato`, `GiocatoreEliminato`, `ManiScambiate`, `ManiPassate`, `CarteScartate`, `TurnoExtra`, `AccumuloAumentato`, `PenalitaAccettata`, `AbilitaUsata`, `PescaRidotta`, `BloccoEvitato`, `GiocatoreCongelato`, `TurnoCongelato`, `CarteRegalate`, `CartaScelta`; si creano con factory statiche (package-private, salvo quelle usate dagli effetti di `model.effetti`, che sono `public`).
- **`OriginePesca`** *(enum)*: causa di una pesca forzata (`PIU_DUE`, `PIU_QUATTRO`, `PENALITA_UNO`, `PIU_SEI`, `PIU_DIECI`, `ROULETTE`, `ACCUMULO` per un accumulo di due o più carte, `CASTIGATORE`). Permette alle regole e alle passive dei Legend di distinguere le pescate (La Roccia guarda `PIU_DUE`).
- **`ContestoPesca`** *(record immutabile)*: `(Giocatore bersaglio, int numeroCarte, OriginePesca origine)`, passato a `RegoleDiGioco.calcolaCartePescaForzata(...)`.

### 3.5 Package `unolegends.model` — Factory e Contenitore Regole

- **`MazzoFactory`** *(Factory polimorfica)*: interfaccia con `Mazzo creaMazzo()`.
- **`StandardMazzoFactory`** *(Concrete Factory)*:
  - Non è un Singleton (scelta del 2026-12-10, motivata in [`docs/refactoring/refactoring_singleton.md`](docs/refactoring/refactoring_singleton.md)): la factory è senza stato e l'unica istanza la crea l'enum `ModalitaDiGioco` (`new StandardMazzoFactory()`).
  - `creaMazzo()` costruisce **108 carte** e chiama `mazzo.mischia()`:
    - Per ciascuno dei 4 colori (`ROSSO`, `GIALLO`, `VERDE`, `BLU`):
      - 1 copia di `0` (`Carta` senza effetto)
      - 2 copie per ogni numero da `1` a `9` (`Carta` senza effetto) → 19 carte numeriche per colore
      - 2 copie di `PIU_DUE` (`Carta` con `EffettoPescataCarte(2, PIU_DUE)`)
      - 2 copie di `BLOCCA_TURNO` (`Carta` con `EffettoBloccaTurno`)
      - 2 copie di `CAMBIA_GIRO` (`Carta` con `EffettoCambioGiro`) → 6 carte azione per colore
    - Totale carte colorate: `4 × 25 = 100`.
    - Carte nere (`Colore.NERO`):
      - 4 copie di `CAMBIA_COLORE` (`EffettoCambiaColore`)
      - 4 copie di `PIU_QUATTRO` (`EffettoComposito([EffettoCambiaColore, EffettoPescataCarte(4, PIU_QUATTRO)])`)
    - Totale complessivo: **108 carte**.
- **`NoMercyMazzoFactory`** *(Concrete Factory, Step 4)*: **168 carte**, creata come la Standard dall'enum `ModalitaDiGioco`; composizione scritta in un unico punto con costanti con nome, con la stessa struttura della Standard (un ciclo `for` per gruppo di carte, una `new Carta(...)` a ogni giro).
    - Per ciascuno dei 4 colori: 2 copie di ogni numero 0–9 (lo 0 con `EffettoPassaMani`, il 7 con `EffettoScambiaMano`, gli altri senza effetto) → 80 numeriche;
      3 blocca turno, 3 cambia giro, 3 `+2`, 2 `+4` colorati, 3 scarta tutto, 2 salta tutti → 64 azioni colorate.
    - Jolly: 8 `+4 cambio giro`, 8 roulette colore, 4 `+6`, 4 `+10` → 24.
- **`ModalitaDiGioco`** *(enum di soli dati, Step 3)*: per ogni modalità la `MazzoFactory` da usare e le `OpzionePartita` obbligatorie (`getOpzioniObbligatorie()`, `isConfigurabile(opzione)`). Contiene `NORMALE` (`StandardMazzoFactory`) e `NO_MERCY` (`NoMercyMazzoFactory`, Step 4), che ha `STACKING` come opzione obbligatoria (Step 5). Sostituisce l'enum `TipoMazzo`, che non era usato.
- **`OpzionePartita`** *(enum di soli dati, Step 3)*: regole opzionali scelte dal menu. `ENDLESS`, `STACKING` (Step 5: configurabile nella partita normale, obbligatoria in No Mercy) e `LEGEND` (Step 6, configurabile in entrambe le modalità: la legge `ConfigurazionePartita`, che chiede un Legend a testa).
- **`ConfigurazionePartita`** *(record, Step 3)*: `(modalita, nomiGiocatori, opzioni, legend)`. Il costruttore toglie gli spazi dai nomi (normalizzando nomi vuoti/spazi in `nomePredefinito(numero)` `"GiocatoreN"`), aggiunge le opzioni obbligatorie della modalità e valida con `validaNormalizzati` (2–6 giocatori, nomi non duplicati, Endless con almeno 3 giocatori, Legend coerenti). La validazione è il metodo statico `verifica(modalita, nomi, opzioni, legend) : ErroreConfigurazione` (`null` = valida; enum, nessun testo nel model); il costruttore lo richiama e, se i dati non sono validi, lancia una normale `IllegalArgumentException`.
- **`PartitaFactory`** *(GRASP Creator / GoF Factory)*:
  - Costante `CARTE_PER_GIOCATORE = 7`.
  - `creaPartita(ConfigurazionePartita)`: mazzo da `config.modalita().getMazzoFactory()`, regole da `RegoleFactory.creaPer(config)`, giocatori con i nomi e Legend scelti.
  - `scopriPrimaCarta(mazzo)`: se l'effetto della prima carta non è ammesso a inizio partita (`isAmmessoComeCartaIniziale()`), la rimette nel mazzo, rimescola e ne scopre un'altra.
  - `creaPartita(MazzoFactory, List<String> nomiGiocatori, List<Legend> legend, RegoleDiGioco)`: crea il mazzo, distribuisce 7 carte a ciascun giocatore, pesca la `primaCarta` per inizializzare `PilaDegliScarti` e istanzia `Partita` (il giocatore iniziale lo decide `Partita`).
- **`RegoleFactory`** *(GRASP Pure Fabrication / Simple Factory)*:
  - Unica classe di `unolegends.model` che importa `unolegends.model.rules.impl.*`: espone `creaPer(ConfigurazionePartita)`, `standard(Set<OpzionePartita>)` e `noMercy(Set<OpzionePartita>)` (`SOGLIA_ELIMINAZIONE_NO_MERCY = 25`), isolando il Context `RegoleDiGioco` dalle implementazioni concrete.
- **`RegoleDiGioco`** *(Protected Variations / Context di Strategy)*:
  - Contiene 7 strategie, tutte iniettate dal costruttore:
    1. `IStrategiaCondizioneVittoria`
    2. `IStrategiaCondizioneSconfitta`
    3. `IStrategiaCompatibilitaCarte`
    4. `IStrategiaPesca` (pesca **volontaria**)
    5. `IStrategiaPenalitaUno`
    6. `IStrategiaFinePartita` (Step 3)
    7. `IStrategiaAccumuloPenalita` (Step 5, stacking)
  - Metodi esposti:
    - `isGiocabile(Giocatore giocatore, Carta candidata, Carta inCima, Partita partita)` → se c'è un accumulo dello stacking delega a `strategiaAccumulo.puoRispondere(candidata, accumulo)`, altrimenti a `strategiaCompatibilitaCarte.puoGiocare(candidata, inCima, partita.getColoreAttuale())`. Il giocatore servirà alle passive che modificano la compatibilità.
    - `isAccumuloAttivo()` (Step 5) → se le carte di pesca si accumulano.
    - `isVincitore(Giocatore, Partita)` → delega a `strategiaVittoria` (ha finito le carte: in Endless vuol dire "prende il prossimo posto in classifica").
    - `isPartitaTerminata(Partita)` → delega a `strategiaFinePartita`.
    - `isEliminato(Giocatore, Partita)` → delega a `strategiaSconfitta`.
    - `pescaVolontaria(Giocatore, Partita)` → delega alla strategia di pesca volontaria.
    - `isPenalitaAnnullata(ContestoPesca)` → true se una passiva (`IPassiva.annullaPenalitaPesca`) annulla completamente la penalità (0 carte e nessun salto turno, es. La Roccia sul `+2` singolo).
    - `calcolaCartePescaForzata(ContestoPesca)` → numero di carte che il bersaglio deve pescare davvero (0 se annullata, altrimenti applica gli sconti di `IPassiva.modificaPescaForzata` senza scendere sotto 0).
    - `mancatoUno(Giocatore giocatore, boolean unoDichiarato, Partita partita)` → se `mano.size() == 1 && !unoDichiarato`, applica `strategiaPenalitaUno` e ritorna `true`; altrimenti `false`.
    - Non c'è un Builder: `RegoleFactory.standard(opzioni)` è più leggibile; allo Step 5 (7 strategie) il team ha confermato di restarne senza, e allo Step 6 le strategie sono rimaste 7 (le passive sono del giocatore, non della partita).
    - Passive (Step 6): `isGiocabile` fa "regola base OR `IPassiva.consenteGiocata`" (non durante lo stacking); `isPenalitaAnnullata` e `calcolaCartePescaForzata` separano immunità completa e sconto numerico; `getCarteTraCuiScegliereInPesca(giocatore)` vale più di 1 solo se `IStrategiaPesca.ammettePescaConScelta()` (pesca singola) e una passiva lo chiede.

### 3.6 Package `unolegends.model.rules` e `unolegends.model.rules.impl`

| Interfaccia | Implementazione Standard | Logica Implementata |
|---|---|---|
| `IStrategiaCompatibilitaCarte` | `StrategiaCompatibilitaCarte` | Ritorna `false` se `cartaGiocata == null`; `true` se `cartaInCima == null` o `cartaGiocata.getColore() == Colore.NERO`; altrimenti confronta `cartaGiocata.getColore() == coloreDaConfrontare` (dove `coloreDaConfrontare = coloreAttivo != null ? coloreAttivo : cartaInCima.getColore()`) oppure `cartaGiocata.getValoreCarta() == cartaInCima.getValoreCarta()`. |
| `IStrategiaCondizioneVittoria` | `StrategiaVittoriaStandard` | `giocatore != null && giocatore.getMano().isEmpty()`. |
| `IStrategiaCondizioneSconfitta` | `StrategiaSconfittaStandard` | Ritorna sempre `false` (nessuna eliminazione nelle regole standard). |
| `IStrategiaPesca` (pesca volontaria) | `StrategiaPescaSingola` | Chiama `partita.pescaSingola(giocatore)` e ritorna `List.of(carta)` (o `List.of()` se mazzo e scarti sono vuoti). |
| `IStrategiaPenalitaUno` | `StrategiaPenalitaMancatoUno` | Chiama `partita.applicaPescaForzata(giocatore, numeroCarte, OriginePesca.PENALITA_UNO)` (default `2` carte). |
| `IStrategiaFinePartita` | `StrategiaFinePartitaStandard` | `terminati >= 1 \|\| inGioco <= 1`: finisce appena uno finisce le carte. |
| `IStrategiaFinePartita` | `StrategiaFinePartitaEndless` | `inGioco <= 1`: si continua finché resta un solo giocatore. |
| `IStrategiaPesca` (No Mercy) | `StrategiaPescaFinoAGiocabile` | Pesca una carta alla volta finché `partita.isCartaGiocabile(...)`, o finché mazzo e scarti sono esauriti, o finché `partita.isDaEliminare(...)`. |
| `IStrategiaCondizioneSconfitta` (No Mercy) | `StrategiaSconfittaNoMercy(25)` | `mano.size() >= 25`: Mercy rule. |
| `IStrategiaAccumuloPenalita` | `StrategiaNessunAccumulo` | `isAccumuloAttivo()` = `false`: ogni carta di pesca si applica subito. |
| `IStrategiaAccumuloPenalita` (opzione Stacking) | `StrategiaAccumuloValoreCrescente` | `isAccumuloAttivo()` = `true`; `puoRispondere` = `valorePenalita > 0 && valorePenalita >= accumulo.valoreUltimaCarta()`. Il colore non conta. Una sola strategia per entrambe le modalità: con il mazzo normale dà "+2 ← +2/+4, +4 ← +4". |


### 3.7 Legend (Step 6)

Resoconto completo e scelte: [`docs/iterazioni/step6_sesta_iter.md`](docs/iterazioni/step6_sesta_iter.md).

- **`Legend`** *(enum di soli dati)*: `ROCCIA`, `MERCANTE`, `FANTASMA`, `DALTONICO`, `FREEZER`, `ACROBATA`. Ogni valore collega una passiva (`IPassiva`), l'effetto dell'abilità attiva (`IEffetto`) e il cooldown. Nomi e descrizioni li scrive il controller.
- **`IPassiva`** *(interfaccia con metodi `default`)*: gli hook `annullaPenalitaPesca`, `modificaPescaForzata`, `consenteGiocata`, `isBersagliabile`, `isImmuneAlBlocca`, `getCarteTraCuiScegliereInPesca`. Il default non cambia nulla; ogni passiva ridefinisce solo il suo: `PassivaRoccia`, `PassivaSalesman`, `PassivaGhost`, `PassivaDaltonico`, `PassivaPelleDiGhiaccio`, `PassivaDoppiaPesca`, più la temporanea `PassivaColoreLibero` (Arcobaleno).
- **`AbilitaAttiva`**: `IEffetto` + cooldown + `turniDiRicarica` del singolo giocatore. Pronta a inizio partita; dopo l'uso riparte dal cooldown e scende all'inizio di ogni turno giocato dal possessore.
- **`EffettoConBersaglio`** *(Template Method)*: base degli effetti che scelgono un avversario fra `Partita.getBersagliSelezionabili()` (in gioco, non congelati, non Ghost). Sottoclassi: `EffettoScambiaMano` (carta 7), `EffettoRubaMano` (Scambia mazzo, con bersaglio che ha più di una carta; classe separata dalla carta 7 perché le regole cambiano per motivi diversi), `EffettoPescaBersaglio` (Castigatore), `EffettoRegalaCarte` (Gifted card, serve avere almeno 4 carte), `EffettoCongela` (Congela).
- Altri effetti: `EffettoArcobaleno` (dà `PassivaColoreLibero` per il turno), `EffettoTurnoExtra` riusato per Double card, `EffettoSceltaCartaPescata` (richiesta della Doppia pesca).
- `IEffetto.isAttivabile(Partita)` (default `true`): prerequisiti di un'abilità (un bersaglio, almeno 4 carte).

| Legend | Passiva | Attiva | Cooldown |
|---|---|---|---|
| La Roccia | immune al +2 singolo (non pesca e non salta) | Il Castigatore: un giocatore a scelta pesca 4 | 4 |
| Il Mercante | Salesman: una carta in meno a ogni penalità (non roulette) | Gifted card: 2 carte a caso a un giocatore a scelta | 3 |
| Il Fantasma | Ghost: non bersagliabile | Scambia mazzo (bersaglio con più di una carta) | 5 |
| Il Daltonico | rosso sul verde e verde sul rosso | Arcobaleno: qualsiasi carta per il resto del turno | 4 |
| Il Freezer | Pelle di ghiaccio: immune alla carta Blocca | Congela: il bersaglio salta 1 turno | 5 |
| L'Acrobata | Doppia pesca: pesca 2, ne tiene 1 (solo Standard) | Double card: un turno in più | 4 |

---

## 4. Stato Interno di `Partita` e Macchina a Fasi del Turno

`Partita` (in `unolegends.model.Partita`) è il **GRASP Coordinator / radice del dominio**. Dallo Step 2 lo stato del turno è descritto da **un solo campo `fase`** (`FaseTurno`) invece che da più variabili sparse. Campi:

| Campo | Tipo | Significato e ciclo di vita |
|---|---|---|
| `giocatori` | `List<Giocatore>` | Lista ordinata dei giocatori partecipanti (copia difensiva), da 2 a 6. Restano tutti nella lista anche quando escono: lo dice il loro `StatoGiocatore`. |
| `mazzo` | `Mazzo` | Mazzo da cui pescare le carte. |
| `pilaDegliScarti` | `PilaDegliScarti` | Pila delle carte giocate; l'ultima è la carta in cima. |
| `regole` | `RegoleDiGioco` | Profilo di strategie di gioco attivo. |
| `registro` | `RegistroEventi` | Registro degli eventi accaduti dall'ultima lettura (svuotato da `prelevaEventi()`), condiviso con `OrdineDiGioco`. Creato nel costruttore. |
| `ordine` | `OrdineDiGioco` | Indice del giocatore di turno, senso di gioco, salto in sospeso e turni extra; calcola chi viene dopo. Creato nel costruttore (dal 2026-11-30, prima erano campi di `Partita`). |
| `fase` | `FaseTurno` | Fase corrente del turno (vedi tabella sotto). |
| `azioneInAttesa` | `AzioneInAttesa` | Valorizzata solo in `ATTESA_INPUT`: effetto da completare e completamento da eseguire. |
| `cartaAppenaPescata` | `Carta` | Ultima carta pescata volontariamente; esposta solo in `POST_PESCA`. |
| `classifica` | `Classifica` | Terminati ed eliminati in ordine d'uscita e classifica finale, stilata quando la fase diventa `TERMINATA`: terminati, poi chi era in gioco (meno carte = meglio), poi eliminati dal più recente. Il vincitore è il primo. |
| `giocoIniziato` | `boolean` | Rende `iniziaGioco()` idempotente (evita la doppia applicazione dell'effetto iniziale). |
| `accumulo` | `Accumulo` | Accumulo dello stacking in corso (Step 5), `null` se non c'è. Lo apre o lo fa crescere `applicaPenalitaPesca`, lo azzera `accettaPenalita`. |
| `coloreAttuale` | `Colore` | Colore attivo per la compatibilità delle carte. Inizializzato al colore della prima carta; aggiornato sulle giocate colorate o tramite `applicaColoreScelto(Colore)` (`public` perché lo chiamano gli effetti di `model.effetti`) sulle carte nere. |

Rimossi nello Step 2: `cartaPescataDaGiocare`, `effettoInizialeInAttesa`, `giocatoreInAttesaDichiarazioneUno` (il giocatore in attesa di UNO è sempre quello attivo, perché il turno non è ancora avanzato).

### Fasi del turno e comandi permessi

Ogni comando pubblico dichiara le fasi in cui è **permesso** (lista di ammissione): una fase nuova viene rifiutata da tutti i comandi finché non la si abilita.

| Fase | Comandi accettati | Si entra con | Si esce con |
|---|---|---|---|
| `NORMALE` | `giocaCarta`, `pescaCarta` | fine del turno precedente senza accumulo | giocata, pesca |
| `POST_PESCA` | `giocaCarta` (qualsiasi carta della mano), `passaTurno` | `pescaCarta` | giocata, `passaTurno` |
| `ATTESA_INPUT` | `rispondiInput` | carta iniziale o carta giocata che richiede input | risposta valida → il completamento decide la fase |
| `ATTESA_UNO` | `completaDichiarazioneUno` | giocata dopo la quale resta in mano una sola carta **che il giocatore aveva già** (`deveDichiarareUno`: vale anche per Scarta tutto, non dopo uno scambio o una rotazione di mani) | dichiarazione (con o senza penalità) |
| `RISPOSTA_STACKING` | `giocaCarta` (solo carte di pesca di valore ≥ ultima carta dell'accumulo, colore libero), `accettaPenalita` | `chiudiTurno()` con un accumulo in corso (Step 5) | risposta (l'accumulo passa al successivo) o accettazione (pesca il totale e il turno passa) |
| `TERMINATA` | nessuno | `IStrategiaFinePartita` dice che la partita è finita (uno finisce le carte, o in Endless ne resta uno solo) | — |

**Mercy rule (Step 4).** `verificaEliminazioni()` elimina chi ha raggiunto la soglia; è chiamata in punti sicuri, cioè dopo che effetto o pesca sono stati applicati per intero (`completaGiocata`, `pescaCarta`, `completaDichiarazioneUno`, `iniziaGioco`). Se l'eliminato è il giocatore che doveva saltare il turno, il salto si annulla; se è il giocatore di turno, il turno passa. `chiudiTurno()` non fa nulla a partita terminata. `accettaPenalita()` è un altro punto sicuro (Step 5).

**Stacking (Step 5).** `chiudiTurno()` è l'unico punto che decide la fase del nuovo turno: `RISPOSTA_STACKING` se c'è un accumulo, altrimenti `NORMALE`. Così l'accumulo passa al successivo qualunque sia il motivo per cui il turno si chiude. Anche `iniziaGioco()` chiude con `chiudiTurno()`, quindi una carta iniziale di pesca apre l'accumulo e il primo giocatore risponde. Con 2 giocatori il +4 cambio giro fa tornare l'accumulo a chi l'ha giocato, perché il salto lo chiede il cambio giro (decisione del team, diversa dalla regola ufficiale).

**Legend (Step 6).** `usaAbilita()` è permesso solo in `NORMALE` (`isAbilitaUsabile()`), passa da `mettiInAttesa` come una carta e alla fine torna in `NORMALE`: nessuna abilità consuma il turno. Dopo l'abilità c'è un punto sicuro per la Mercy rule. `chiudiTurno()` rimette la passiva del Legend al giocatore che chiude e scala la ricarica di chi inizia. Il congelato è "come se non ci fosse": `OrdineDiGioco.trovaProssimoIndice(da, criterio)` usa `isInGioco` per l'avanzamento vero, che in `avanzaDiUno()` consuma il turno del congelato, e `partecipaAiTurni` per `getProssimoGiocatore()`, la carta 0 e il cambio giro a 2. La carta Blocca passa da `bloccaProssimo()`, che controlla Pelle di ghiaccio. Se le passive annullano del tutto una penalità (La Roccia sul +2 singolo) non si salta il turno, e dopo `accettaPenalita()` il turno continua in `NORMALE`.

Quando un giocatore finisce le carte, `completaGiocata` chiama `registraTerminato` (stato `TERMINATO`, evento `GIOCATORE_TERMINATO`, `verificaFinePartita`). Se la partita non è finita (Endless) il turno passa al prossimo **in gioco** con `chiudiTurno()`.

---

## 5. Flussi Dati e Dinamiche Passo-Passo

### Flusso 1 — Avvio della Partita e Gestione della Prima Carta

```text
UnoLegendsCli.main
  └─> new SetupCli(input).configura()       // modalità, opzioni, numero e nomi
  └─> ImpostazioniPartita.verificaImpostazioni(modalita, opzioni, nomi)   // null = valide
  └─> ImpostazioniPartita.avviaPartita(modalita, opzioni, nomi)          // -> UnoLegendsGame
        ├─> new ConfigurazionePartita(modalita, nomi, opzioni)
        ├─> PartitaFactory.creaPartita(config)
        │     ├─> config.modalita().getMazzoFactory().creaMazzo() -> 108 carte mescolate
        │     ├─> RegoleFactory.creaPer(config) -> RegoleFactory.standard(config.opzioni())
        │     ├─> distribuisciCarteAiGiocatori(mazzo, nomi) -> 7 carte a ciascuno
        │     ├─> primaCarta = mazzo.prelevaCarta()
        │     ├─> pilaDegliScarti = new PilaDegliScarti([primaCarta])
        │     └─> new Partita(...) -> coloreAttuale = primaCarta.getColore();
        │                             indiceGiocatoreAttivo = giocatori.size() - 1
        └─> partita.iniziaGioco()
```

- **Caso A — La prima carta NON richiede input** (carta numerica, `+2`, `Blocca Turno`, `Cambia Giro`):
  1. `iniziaGioco()` applica `primaCarta.getEffetto().attivaEffetto(this)`.
  2. (Esempio con 2 giocatori.) Se la prima carta era un `+2`, `getProssimoGiocatore()` (partendo da `1` in senso orario) è `Giocatore1`: pesca 2 carte (evento `PESCA_FORZATA`) e viene segnalato il salto (`OrdineDiGioco.segnalaSalto()`).
  3. Chiama `chiudiTurno()`, che fa avanzare `OrdineDiGioco.avanza()`:
     - per carta numerica: avanza da `1` a `0` → inizia `Giocatore1`;
     - per `+2` o `Blocca Turno`: avanza a `0`, registra `TURNO_SALTATO` e avanza a `1` → inizia `Giocatore2`;
     - per `Cambia Giro`: `sensoOrario` è già `false` (evento `SENSO_INVERTITO`) e avanza in senso antiorario.
- **Caso B — La prima carta richiede input** (`Cambia Colore` o `+4`):
  1. `iniziaGioco()` imposta `indiceGiocatoreAttivo = 0` e chiama `mettiInAttesa(effetto, completamento)`: la fase diventa `ATTESA_INPUT`.
  2. Il completamento è `risposta -> { effetto.attivaEffetto(this, risposta); chiudiTurno(); }`.
  3. Al primo giro la CLI vede `ATTESA_INPUT`, chiede il colore a `Giocatore1` e chiama `controller.rispondiInput(risposta)`: è lo **stesso** meccanismo delle carte giocate nel turno (Flusso 4).

---

### Flusso 2 — Ciclo Principale della CLI e Snapshot dello Stato

A ogni iterazione del ciclo in `PartitaCli.gioca()`:
1. Stampa i messaggi di `controller.prelevaMessaggi()` (eventi accaduti dall'ultimo comando).
2. Legge `StatoPartitaDto stato = controller.richiediStato()`.
3. Fa uno `switch` esaustivo su `stato.fase()`:
   - `TERMINATA` → `mostraClassifica`: stampa vincitore e classifica ed esce;
   - `ATTESA_INPUT` → `rispondiARichiesta` (messaggio e opzioni con `InputConsole.scegliDaElenco`, poi `rispondiInput`);
   - `RISPOSTA_STACKING` → `turnoRispostaStacking`: mostra l'accumulo e la soglia, `0) rispondi con una carta`, `1) accetta la penalita`, `2) esci`;
   - `ATTESA_UNO` → `attendiDichiarazioneUno` e `completaDichiarazioneUno`;
   - `POST_PESCA` → `turnoDopoPesca`: mostra stato e carta pescata, accetta un indice oppure `'p'`;
   - `NORMALE` → `turnoNormale`: mostra stato e il menu `0) gioca carta`, `1) pesca carta`, `2) esci`.

La CLI non deduce più la fase combinando flag: la legge dal model.

---

### Flusso 3 — Giocare una Carta (`giocaCarta`)

`Partita.giocaCarta(int indiceCarta)`:
1. **Fase**: se non è `NORMALE` né `POST_PESCA` → `false`.
2. **Indice**: `cartaSelezionata = giocatoreAttivo.getCartaInPosizione(indiceCarta)`; se `null` → `false`.
3. **Compatibilità**: `regole.isGiocabile(giocatoreAttivo, cartaSelezionata, cartaInCima, this)`; se `false` → `false` (mano intatta).
4. **Input**: se `effetto.richiedeInput(this)` → `mettiInAttesa(effetto, risposta -> completaGiocata(carta, risposta))`, fase `ATTESA_INPUT`, ritorna `true`. **La carta resta in mano** fino alla risposta.
5. Altrimenti `completaGiocata(carta, null)` e ritorna `true`.

`completaGiocata(Carta, String risposta)` (privato, comune ai due casi):
1. Calcola `avevaDueCarte`, toglie la carta (`rimuoviCarta`) e la mette negli scarti.
2. Se la carta non è `NERO`, aggiorna `coloreAttuale`; azzera `cartaAppenaPescata`.
3. Applica `effetto.attivaEffetto(this, risposta)`.
4. **Carte finite**: se `regole.isVincitore(...)` → `registraTerminato` (stato `TERMINATO`, evento, controllo `isPartitaTerminata`). Se la partita è finita la fase è `TERMINATA`; altrimenti (Endless) `chiudiTurno()`.
5. **Finestra UNO**: se `avevaDueCarte` e ora ha una carta → fase `ATTESA_UNO` (il turno non avanza).
6. Altrimenti `chiudiTurno()`: fase `NORMALE` e `OrdineDiGioco.avanza()`.

---

### Flusso 4 — Input Unificato (`Cambia Colore`, `+4`, carta iniziale)

1. `giocaCarta` (o `iniziaGioco`) crea un'`AzioneInAttesa` e porta la fase in `ATTESA_INPUT`.
2. `richiediStato()` espone `partita.getRichiestaInputInAttesa()`: il controller converte `TipoRichiesta.SCELTA_COLORE` nella frase "Scegli il colore da assegnare alla carta:".
3. La CLI stampa le opzioni numerate e chiama `controller.rispondiInput(risposta)`.
4. `Partita.rispondiInput(risposta)`:
   - fuori da `ATTESA_INPUT` → `false`;
   - `azione.effetto().validaRispostaInput(risposta, this)` falsa → `false` (la richiesta resta aperta, la CLI richiede);
   - altrimenti azzera l'azione, riporta la fase a `NORMALE` ed esegue `azione.completamento().accept(risposta)`, che decide la fase successiva.
5. Per **`+4`**, `EffettoComposito.attivaEffetto(partita, risposta)` esegue:
   1. `EffettoCambiaColore` → `applicaColoreScelto(colore)` (evento `ColoreScelto`);
   2. `EffettoPescataCarte(4, PIU_QUATTRO)` → `applicaPenalitaPesca(4, PIU_QUATTRO)` (`applicaPescaForzata` + `segnalaSaltoTurno()` senza stacking, oppure `Accumulo`).

---

### Flusso 5 — Dichiarazione UNO e Penalità

1. Dopo la giocata la fase è `ATTESA_UNO`.
2. `PartitaCli.attendiDichiarazioneUno()` apre una finestra di **5 secondi** (`SECONDI_PER_UNO`) con `InputConsole.leggiRigaEntro`, che controlla `reader.ready()` ogni 50 ms: `"uno"` entro il tempo → `true`, altrimenti `false`.
3. `partita.completaDichiarazioneUno(unoDichiarato)`:
   - fuori da `ATTESA_UNO` → `false`;
   - se dichiarato registra `UNO_DICHIARATO`;
   - `regole.mancatoUno(giocatoreAttivo, unoDichiarato, this)`: se non dichiarato `StrategiaPenalitaMancatoUno` chiama `applicaPescaForzata(giocatore, 2, PENALITA_UNO)`, che registra `PESCA_FORZATA`;
   - `chiudiTurno()`.
4. La CLI non stampa più un messaggio di penalità proprio: arriva dagli eventi.

---

### Flusso 6 — Pesca Volontaria, Passa Turno e Rimescolamento Automatico

1. **Pesca volontaria (`partita.pescaCarta()`)**:
   - Permessa solo in `NORMALE`.
   - `regole.pescaVolontaria(giocatore, this)`; con le regole standard `StrategiaPescaSingola` chiama `pescaSingola(giocatore)`, che se il mazzo è vuoto rimescola gli scarti (la carta in cima resta) e riprova.
   - Registra `PESCA_VOLONTARIA` con il numero di carte pescate, imposta `cartaAppenaPescata` e porta la fase in `POST_PESCA`.
   - Ritorna `true` anche se mazzo e scarti erano vuoti (l'evento lo segnala con quantità 0).
2. **Passa turno (`partita.passaTurno()`)**: permesso solo in `POST_PESCA`; chiama `chiudiTurno()`.
3. In `POST_PESCA` si può giocare **qualsiasi** carta compatibile della mano, non solo quella pescata.

---

### Flusso 7 — Pesca Forzata, Eventi e Avanzamento / Salto / Inversione del Turno

1. **Pesca forzata (`partita.applicaPescaForzata(Giocatore, int, OriginePesca)`)**:
   - Unico punto d'ingresso per tutte le pesche forzate: carte di pesca (tramite `applicaPenalitaPesca`), accettazione dell'accumulo (`accettaPenalita`) e `StrategiaPenalitaMancatoUno`.
   - Costruisce un `ContestoPesca` e chiede a `regole.calcolaCartePescaForzata(contesto)` quante carte pescare davvero.
   - Chiama `pescaSingola(bersaglio)` quel numero di volte, fermandosi se mazzo e scarti sono esauriti.
   - Registra **un** evento `PESCA_FORZATA` con le carte effettivamente pescate e l'origine.
2. **Avanzamento turno**:
   - Lo gestisce `OrdineDiGioco` (dal 2026-11-30; dettagli in `docs/refactoring/refactoring_partita.md`). L'unico metodo che calcola "chi viene dopo" è il privato `trovaProssimoIndice(daIndice, criterio)`: avanza di ±1 (modulo `n`) nel senso di gioco fino al primo giocatore che soddisfa il criterio (`isInGioco` per l'avanzamento vero, `partecipaAiTurni` per `getProssimo()` e la carta 0).
   - `avanza()`: se il giocatore di turno ha un turno extra (ed è in gioco) rigioca lui (evento `TURNO_EXTRA`); altrimenti `avanzaDiUno()` e, se c'è un salto in sospeso, registra `TURNO_SALTATO` e avanza una **seconda volta**. `avanzaDiUno()` consuma i turni dei congelati (evento `TURNO_CONGELATO`).
   - `Partita.cambioGiro()` delega a `invertiSenso()`, che registra `SENSO_INVERTITO` e con **2 partecipanti** segnala anche il salto (regola ufficiale, in entrambe le modalità).
   - Penalità delle carte di pesca (Step 5): `applicaPenalitaPesca(n, origine)` (`public`, per gli effetti) chiede `regole.isAccumuloAttivo()`. Se no, `applicaPescaForzata(getProssimoGiocatore(), n, origine)` + `segnalaSaltoTurno()`; se sì, `accumulo = Accumulo.apri(...)` oppure `accumulo.aggiungi(n)` ed evento `ACCUMULO_AUMENTATO`, senza pescare né saltare.
   - Pesche forzate "a ripetizione": `applicaPescaFinoA(bersaglio, condizione, origine)` (roulette), unico punto come `applicaPescaForzata`; non passa da `calcolaCartePescaForzata` (niente sconti Salesman).
3. **Lettura degli eventi**: `Partita.prelevaEventi()` restituisce una copia del registro e lo svuota; `UnoLegendsGame.prelevaMessaggi()` traduce ogni evento in frase.

---

## 6. Tabella Riassuntiva dei Design Pattern (GoF & GRASP)

| Pattern | Tipo | Classi nel Codice | Ruolo Effettivo |
|---|---|---|---|
| **Facade / Controller** | GoF / GRASP | `UnoLegendsGame` | Espone API semplificate alla UI e disaccoppia `ui` da `model`. |
| **DTO (Data Transfer Object)** | Architetturale | `StatoPartitaDto` (con i tipi interni `Fase`, `Richiesta`, `Giocatore`, `Accumulo`) | Trasporta dati immutabili privi di dipendenze dal dominio verso la UI. |
| **Coordinator** | GRASP | `Partita` | Coordina turni, stato partita, delega a regole, effetti ed expert. |
| **Information Expert** | GRASP | `Giocatore`, `Mazzo`, `PilaDegliScarti`, `FaseTurno`, `EffettoCambiaColore` | Ogni classe gestisce i dati di cui è esperta (mano, deck, scarti, fasi valide, validazione colore). |
| **Creator / Simple Factory** | GRASP / GoF | `PartitaFactory`, `RegoleFactory` | Centralizza la costruzione di `Partita` e delle strategie concrete (`unolegends.model.rules.impl`), isolando `RegoleDiGioco`. |
| **Factory polimorfica** | GoF | `MazzoFactory`, `StandardMazzoFactory`, `NoMercyMazzoFactory` | Astrae la creazione del `Mazzo` configurato per la modalità scelta. |
| ~~Singleton~~ (scartato) | GoF | — | Valutato per `StandardMazzoFactory` / `NoMercyMazzoFactory` e tolto il 2026-12-10: le factory sono senza stato e l'enum `ModalitaDiGioco` ne crea già un'istanza sola (vedi [`docs/refactoring/refactoring_singleton.md`](docs/refactoring/refactoring_singleton.md)). |
| **Strategy / Protected Variations** | GoF / GRASP | `RegoleDiGioco`, `IStrategia*`, `IEffetto` | Rende intercambiabili compatibilità carte, pesca, vittoria, sconfitta, penalità UNO, fine partita (normale/Endless), stacking (Step 5) ed effetti delle carte. |
| **Composite** | GoF | `EffettoComposito` | Compone più `IEffetto` in sequenza trattandoli come un unico `IEffetto` (`+4`, `+4 cambio giro`, `+6`, `+10`). |
| **Null Object** | Design Pattern | `EffettoNullo` | Evita controlli `if (effetto != null)` sulle carte numeriche e permette di avere una sola classe `Carta`. |
| **Command** | GoF | `AzioneInAttesa` | Incapsula un'azione sospesa (effetto + completamento) da eseguire quando arriva la risposta del giocatore. |
| **Pure Fabrication / Indirection** | GRASP | `EventoPartita` (sealed), `ConvertitoreStato`, `DescrittoreEventi`, `StileAnsiCli` | Disaccoppia eventi, conversione DTO, testi e formattazione ANSI dal dominio. |
| **Strategy + Polymorphism (passive)** | GoF / GRASP | `IPassiva` e le sue implementazioni (Step 6) | Le passive dei Legend sono hook polimorfici: regole e `Partita` li interrogano senza sapere quale passiva hanno davanti. |
| **Template Method** | GoF | `EffettoConBersaglio` (Step 6) | Scelta del bersaglio scritta una volta; le sottoclassi ridefiniscono solo cosa fare al bersaglio. |

---

## 7. Peculiarità Note e Stato Reale di Implementazione (Utile per Analisi e Refactor)

Per comprendere con precisione ciò che il codice fa *effettivamente* oggi rispetto a eventuali documenti di analisi/diagrammi:

1. **Numero di carte iniziali**: `PartitaFactory.CARTE_PER_GIOCATORE` distribuisce **7 carte** per giocatore.
2. **Eliminazione (Mercy rule)**: dallo Step 4 `Partita.verificaEliminazioni()` chiama `eliminaGiocatore(...)` per chi raggiunge le 25 carte in No Mercy (anche al termine della Doppia Pesca dell'Acrobata); nella partita normale `StrategiaSconfittaStandard` non elimina mai.
3. **Dopo la pesca si gioca qualsiasi carta**: in `POST_PESCA` `Partita.giocaCarta` accetta ogni carta compatibile della mano, non solo `cartaAppenaPescata` (regola scelta per il progetto).
4. **Cambia Giro con 2 giocatori in gioco**: dallo Step 4 vale come un blocco (regola ufficiale, decisione del team), in entrambe le modalità e anche in Endless quando restano in due. Con 3 o più giocatori inverte il senso.
5. **Attese di input unificate (Step 2)**: carta iniziale nera e carta nera giocata nel turno passano entrambe da `AzioneInAttesa` + `rispondiInput(String)`. La dichiarazione UNO resta un comando separato (`completaDichiarazioneUno`) perché ha il timer di 5 secondi ed è un'interazione diversa da "scegli fra opzioni".
6. **Legend (Step 6)**: opzione `Legend` del menu, in entrambe le modalità. Sei Legend con passiva e attiva fisse; cooldown iniziali da bilanciare. Lo stacking c'è dallo Step 5: sempre attivo in No Mercy, opzione nella partita normale.
