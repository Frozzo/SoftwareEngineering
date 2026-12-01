# Refactoring del controller (2026-11-30)

Questo refactoring non è uno step della roadmap: è una pulizia del design fatta tra lo Step 6
(Legend) e lo Step 7 (rifinitura). **Il comportamento del gioco non cambia.** Cambiano solo due
frasi di gioco, apposta (vedi la parte 2).

Le modifiche sono tre:

1. i testi fissi (nomi e descrizioni) di Legend, opzioni e modalità passano dal controller agli enum del model;
2. il campo `spiegazioneUso` del Legend viene tolto, perché duplicava la descrizione dell'abilità;
3. `UnoLegendsGame` viene diviso: un controller per caso d'uso, più due classi di supporto.

## Il problema di partenza

`UnoLegendsGame` aveva 602 righe e **16 `switch`**, e faceva quattro lavori diversi:

| Lavoro | Metodi |
|---|---|
| Setup della partita (metodi `static`) | `getModalitaDisponibili`, `verificaImpostazioni`, `avviaPartita`, ... |
| Conversione model → DTO | `richiediStato`, `convertiFase`, `convertiCarta`, `convertiGiocatori`, ... |
| Frasi degli eventi | `descriviEvento`, `descriviOrigine`, `spiegazioneUso` |
| Inoltro dei comandi | `giocaCarta`, `pescaCarta`, `usaAbilita`, ... |

Inoltre era una classe metà statica (il setup) e metà legata a una partita in corso, e c'erano **6
`switch` di fila sullo stesso enum `Legend`**: `nomeLegend`, `nomePassiva`, `descrizionePassiva`,
`nomeAbilita`, `descrizioneAbilita`, `spiegazioneUso`. Per aggiungere un Legend bisognava toccare sei punti.

## Parte 1: i testi fissi negli enum

### La regola, riformulata

Prima la regola era "**il model non produce testo**". Era più rigida del necessario, e il model non la
rispettava già: `Colore` ha il nome ("Rosso") e `ValoreCarta` l'etichetta ("+2").

La regola nuova è "**il model non compone frasi**":

- **nel model** possono stare i **nomi e le descrizioni fisse delle entità**. "Il Fantasma" è un dato del
  Legend, come il nome di un `Giocatore`, e non cambia;
- **nel controller** restano le **frasi, i messaggi e la formattazione**: "Mario pesca 4 carte per un +4.",
  "Scegli il giocatore bersaglio:", i messaggi d'errore.

Il motivo della distinzione è che la frase è il *racconto* di una certa interfaccia: un'altra interfaccia
potrebbe voler mostrare un'icona e un numero. Il model deve dire **cosa** è successo, non **come**
raccontarlo. Un nome, invece, è uguale per tutte le interfacce.

### Cosa è stato spostato

| Enum | Campi nuovi (passati al costruttore) | `switch` tolti dal controller |
|---|---|---|
| `ModalitaDiGioco` | `nome` | `nomeModalita` |
| `OpzionePartita` | `nome`, `descrizione` | `nomeOpzione`, `descrizioneOpzione` |
| `Legend` | `nome`, `nomePassiva`, `descrizionePassiva`, `nomeAbilita`, `descrizioneAbilita` | `nomeLegend`, `nomePassiva`, `descrizionePassiva`, `nomeAbilita`, `descrizioneAbilita` |

In tutto spariscono 8 `switch`; il nono, `spiegazioneUso`, è trattato nella parte 2.

### Perché non si perde la sicurezza degli `switch`

Uno switch expression esaustivo obbliga il compilatore a segnalare un valore nuovo dell'enum senza testo.
Il costruttore dell'enum dà la **stessa garanzia**: se aggiungete un Legend senza passare la descrizione,
il codice non compila. In più tutto ciò che riguarda un Legend sta in un unico blocco.

### Alternative scartate

- **`toString()`**: per convenzione serve al debug (debugger, log, concatenazione implicita). Se lo usa
  anche la UI, chi lo modifica per fare debug cambia il menu senza accorgersene. In più un Legend ha più
  testi, mentre `toString()` ne restituisce uno solo. Meglio getter con un nome esplicito (`getNome()`,
  `getDescrizionePassiva()`).
- **`EnumMap` o file `.properties`**: se manca una voce ve ne accorgete solo durante la partita, quando
  compare un `null`.
- **Record di testi nel controller** (`TestiLegend`): riduceva 6 `switch` a 1, ma lasciava i nomi lontani
  dall'entità che descrivono.

## Parte 2: tolto `spiegazioneUso`

`spiegazioneUso` serviva solo al messaggio dell'evento `ABILITA_USATA`, ed era pieno per due Legend soltanto.
Il testo ripeteva la descrizione dell'abilità cambiando solo la persona: "puoi" (nel menu, rivolto a
chi sceglie) diventava "può" (nella partita, rivolto a tutti).

Ora c'è una **sola descrizione, scritta in forma impersonale**, che va bene in entrambi i contesti. Il
messaggio dell'evento la usa sempre.

| Abilità | Prima (`descrizioneAbilita`) | Dopo |
|---|---|---|
| Il Castigatore | un giocatore a scelta pesca 4 carte | *(invariata)* |
| Gifted card | dai 2 carte a caso della tua mano a un giocatore a scelta; serve avere almeno 4 carte | regala 2 carte a caso della propria mano a un giocatore a scelta; servono almeno 4 carte |
| Scambia mazzo | scambi la tua mano con un giocatore a scelta che ha piu di una carta | scambia la propria mano con un giocatore a scelta che ha piu di una carta |
| Arcobaleno | in questo turno puoi giocare qualsiasi carta, anche se non e compatibile | per questo turno si puo giocare qualsiasi carta, anche se non e compatibile |
| Congela | un giocatore a scelta salta il suo prossimo turno e intanto e come se non ci fosse | *(invariata)* |
| Double card | dopo questo turno ne giochi subito un altro | dopo questo turno se ne gioca subito un altro |

**Cambiamento visibile in partita.** Prima le abilità con bersaglio non avevano spiegazione nel messaggio.
Ora ce l'hanno anche loro:

> G2 (Il Fantasma) usa l'abilita Scambia mazzo: scambia la propria mano con un giocatore a scelta che ha piu di una carta.

Dopo questo messaggio arriva l'evento con il risultato ("G2 scambia la mano con G0."), quindi c'è una piccola
ripetizione. È stata accettata: in un gioco hotseat aiuta chi si è appena seduto a capire cosa sta
succedendo. Evitarla avrebbe richiesto un dato in più nell'evento, cioè nel model.

## Parte 3: un controller per caso d'uso

GRASP ammette un controller **per caso d'uso**, non per forza uno per tutto il sistema. Nel gioco i casi
d'uso sono due, ben distinti: "Configura partita" e "Gioca turno". Ognuno ha ora la sua classe, e due
classi di supporto si prendono i lavori che non sono "ricevere un comando".

```
UI (CLI, GUI)
 ├─> ImpostazioniPartita   (pubblica)  Controller "Configura partita": metodi statici, solo stringhe
 │        └─ avviaPartita(...) ──────────> crea e restituisce ↓
 └─> UnoLegendsGame        (pubblica)  Controller/Facade "Gioca turno": inoltra i comandi a Partita
          ├─ richiediStato()  ─> ConvertitoreStato  (package-private)  Partita → StatoPartitaDto
          └─ prelevaMessaggi() ─> DescrittoreEventi (package-private)  EventoPartita → frase
```

| Classe | Ruolo | Contenuto | Righe | `switch` |
|---|---|---|---|---|
| `ImpostazioniPartita` | GRASP Controller del setup | tutti i vecchi metodi statici, la ricerca per nome, `messaggioPer(ErroreConfigurazione)` | 206 | 1 |
| `UnoLegendsGame` | GRASP Controller / Facade della partita | 8 comandi, `richiediStato()`, `prelevaMessaggi()` | 127 | 0 |
| `ConvertitoreStato` | Pure Fabrication | `converti()`, `convertiFase`, `convertiCarta`, `convertiCartaInCima`, `convertiGiocatori`, `descriviStato`, `convertiAccumulo`, `abilitaDisponibile`, `convertiRichiesta`, `messaggioPer(TipoRichiesta)` | 169 | 3 |
| `DescrittoreEventi` | Pure Fabrication | `descrivi(EventoPartita)`, `descriviOrigine`, `descriviNumeroCarte` | 86 | 2 |

**Scelte di dettaglio:**

- **`UnoLegendsGame` ha il costruttore package-private.** Una partita si crea solo da
  `ImpostazioniPartita.avviaPartita`, quindi passa sempre dalla verifica delle impostazioni.
- **Le due classi di supporto sono package-private.** La UI non le vede: continua a parlare solo con i due
  controller e a ricevere `StatoPartitaDto` e stringhe.
- **`ConvertitoreStato` è un oggetto, `DescrittoreEventi` ha solo metodi statici.** Il primo legge sempre la
  stessa `Partita` (la riceve nel costruttore). Il secondo traduce un evento alla volta e non ha bisogno di
  stato.
- **Gli `switch` rimasti** (6 in tutto) traducono un enum in una frase o nell'enum del DTO. Restano switch
  expression esaustive, così il compilatore segnala ogni valore nuovo.

### Alternative scartate

- **Un unico Facade con le deleghe statiche** (`UnoLegendsGame.getModalitaDisponibili()` che chiama
  `ImpostazioniPartita`): la UI non sarebbe cambiata, ma `UnoLegendsGame` sarebbe rimasto metà statico e
  metà no, e le righe di delega sarebbero solo raddoppiate.
- **Un'unica classe `Testi`** con tutte le frasi (eventi, richieste, errori, stato): metteva insieme testi
  che cambiano per motivi diversi. Ora le frasi stanno con chi le usa: gli errori nel setup, le richieste e
  lo stato nella conversione, gli eventi nel descrittore.

## Come è cambiato il controller, in numeri

| | Prima | Dopo |
|---|---|---|
| File del package `controller` (escluso il DTO) | 1 | 4 |
| Righe di `UnoLegendsGame` | 602 | 127 |
| Righe totali del controller (escluso il DTO) | 602 | 588 |
| `switch` nel controller | 16 | 6 |
| `switch` sullo stesso enum `Legend` | 6 | 0 |
| Punti da toccare per aggiungere un Legend (testi) | 6 metodi del controller | 1 riga di `Legend` |

Le righe totali restano circa le stesse: il codice è stato **diviso per responsabilità**, non tolto. Il
guadagno è che ogni file ha un solo motivo per cambiare:
- un'opzione nuova → `OpzionePartita` (testi) e `ImpostazioniPartita` (solo se cambia il menu);
- un dato nuovo da mostrare → `ConvertitoreStato`;
- un evento nuovo → `DescrittoreEventi`;
- un comando nuovo → `UnoLegendsGame`.

## Effetti sul resto del codice

- **CLI e GUI**: cambiano solo le chiamate al setup (`UnoLegendsGame.xxx(...)` → `ImpostazioniPartita.xxx(...)`):
  10 nella CLI e 12 nella GUI (`PannelloSetup`), più l'`import`. Nessun'altra modifica. La riduzione della CLI è
  stata rimandata.
- **Model**: cambiano solo i tre enum (campi e getter nuovi). `Partita`, le regole e gli effetti non sono stati
  toccati.
- **Documentazione**: aggiornati `CLAUDE.md` e il README tecnico (sezione 3.2 e Flusso 1). I resoconti degli step
  (`step2`…`step6`) e il diagramma `GiocaTurno_Step2_SequenceDiagram.puml` sono storici e restano come
  erano.

## Verifiche

- Compilazione completa con `javac`.
- Un programma esterno (come previsto, senza JUnit) ha controllato:
  - i testi del menu (modalità, opzioni, descrizioni dei 6 Legend);
  - un messaggio d'errore della configurazione;
  - **100 partite simulate** passando solo dall'API pubblica dei controller, con modalità, opzioni (sempre con
    Legend) e numero di giocatori casuali.

  Risultato: 100 partite terminate su 100, tutte le fasi del turno attraversate, 15.163 messaggi tutti non vuoti,
  1.647 abilità usate, nessuna eccezione.

## Punti aperti (non fatti)

- **La GUI riconosce lo stato di un giocatore dal testo.** `PannelloTavolo` confronta `stato()` con "eliminato" e
  "terminato…". Funziona, ma cambiare quelle frasi in `ConvertitoreStato.descriviStato` rompe la GUI senza errori
  di compilazione. Si risolverebbe con un campo enum nel DTO, per esempio `StatoPartitaDto.Giocatore.Stato`.
- **Codici ANSI in `Colore`.** Sono formattazione per la sola CLI, e la CLI li duplica in `formattaOpzione`.
  Secondo la regola nuova andrebbero spostati nella CLI. *(2026-12-01: la duplicazione in `formattaOpzione` è stata
  tolta, vedi `refactoring_cli.md`; i codici restano in `Colore`.)*
- **Costruttore di `Legend` con 8 parametri.** È più leggibile raggruppandoli in due record annidati
  (`SchedaPassiva`, `SchedaAbilita`), così i testi della passiva non possono finire per sbaglio nell'abilità.
- **Riduzione della CLI.** Si tratta di un metodo unico per le scelte da elenco numerato, un menu di azioni per i
  turni e la divisione in setup e input. È stata discussa ma rimandata. *(Fatta il 2026-12-01, tranne il menu di
  azioni generico: vedi `refactoring_cli.md`.)*
