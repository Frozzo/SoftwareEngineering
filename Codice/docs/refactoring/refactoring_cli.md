# Refactoring della CLI (2026-12-01)

Come il [refactoring del controller](refactoring_controller.md), questo non è uno step della roadmap: è una
pulizia del design fatta prima dello Step 7 (rifinitura). Chiude il punto aperto "Riduzione della CLI" di quel
resoconto.

**Il comportamento del gioco non cambia.** La CLI fa le stesse domande con le stesse frasi. Cambiano due
piccoli dettagli dell'interazione, apposta (vedi "Cambiamenti visibili").

Le modifiche, in breve:

1. `UnoLegendsCli` viene diviso in quattro classi: una per caso d'uso, una per l'input, una per l'avvio;
2. da metodi `static` a oggetti: il `BufferedReader` non viene più passato a 13 metodi;
3. tolte tre duplicazioni (elenco numerato, "digita l'indice e gioca la carta", numero di giocatori);
4. tolto `formattaOpzione`, che sceglieva il colore confrontando il testo e ripeteva i codici ANSI di `Colore`;
5. piccole pulizie: la costante `SECONDI_PER_UNO` e uno `switch` al posto della catena di `if` nei menu dei turni.

## Il problema di partenza

`UnoLegendsCli` aveva 474 righe e 20 metodi, tutti `static`. Faceva cinque lavori diversi:

| Lavoro | Metodi | Cambia quando... |
|---|---|---|
| Avvio e ciclo della partita | `main` | cambia il flusso generale |
| Menu di setup | `configuraPartita`, `scegliModalita`, `scegliOpzioni`, `scegliGiocatori`, `scegliLegend` | arrivano opzioni o Legend nuovi |
| Turni | `turnoNormale`, `turnoRispostaStacking`, `turnoDopoPesca`, `giocaCarta`, `gestisciRichiestaInput`, `attendiDichiarazioneUno` | arriva una fase o un comando nuovo |
| Stampa dello stato | `mostraStato`, `descriviLegend`, `mostraClassifica` | cambia ciò che si mostra durante la partita |
| Lettura dell'input | `leggiRiga`, `chiediSiNo`, `parseIndice`, `richiediInput`, `formattaOpzione` | quasi mai |

Il criterio per decidere se dividere è lo stesso usato per `Partita`: **non la lunghezza, ma quanti motivi diversi
ci sono per cambiare la classe**. `Partita` ne ha uno solo (come si svolge un turno) e infatti non è stata divisa
ancora. La CLI ne aveva almeno tre: il setup, i turni e la lettura dell'input.

C'erano poi quattro problemi più concreti:

- **Lo stesso codice in tre posti.** "Stampa un elenco numerato, leggi un indice, ripeti se non è valido" era
  scritto in `scegliModalita`, in `scegliLegend` e in `richiediInput`. Per numerare da 1 invece che da 0 andava
  cambiato tre volte.
- **Un blocco copiato due volte.** "Digita l'indice della carta da giocare" più la lettura e la giocata era identico
  in `turnoNormale` e in `turnoRispostaStacking`.
- **Il `BufferedReader` passato come parametro a 13 metodi.** Era una conseguenza dei metodi `static`: senza un
  oggetto non c'era un posto dove tenerlo.
- **`formattaOpzione` decideva sul testo.** Confrontava la risposta con `"Rosso"`, `"Verde"`... per scegliere un
  codice ANSI, e i codici erano una copia di quelli dell'enum `Colore`. Se il nome di un colore cambiava, la CLI
  smetteva di colorare senza nessun errore di compilazione.

Infine c'era un'asimmetria: il controller è diviso per caso d'uso (`ImpostazioniPartita` / `UnoLegendsGame`), la
GUI pure (`PannelloSetup` / `PannelloTavolo`). La CLI era l'unico punto in cui i due casi d'uso stavano nello stesso
file.

## La nuova struttura

```
UnoLegendsCli (public)   main: menu iniziale, poi passa la mano
 ├─> SetupCli            caso d'uso "Configura partita"  ──> ImpostazioniPartita
 │      └─ configura() restituisce UnoLegendsGame
 ├─> PartitaCli          caso d'uso "Gioca turno"        ──> UnoLegendsGame, StatoPartitaDto
 └─> InputConsole        lettura dell'input, usata da entrambe
```

| Classe | Visibilità | Ruolo | Contenuto | Righe |
|---|---|---|---|---|
| `UnoLegendsCli` | public | punto di avvio | `main`: menu iniziale, crea `InputConsole`, poi `SetupCli` e `PartitaCli` | 48 |
| `SetupCli` | package-private | View del caso d'uso Configura partita (gemello di `PannelloSetup`) | `configura()`, `scegliModalita`, `scegliOpzioni`, `scegliGiocatori`, `scegliLegend` | 107 |
| `PartitaCli` | package-private | View del caso d'uso Gioca turno (gemello di `PannelloTavolo`) | `gioca()` con lo `switch` sulla fase, un metodo per fase, `mostraStato`, `mostraClassifica` | 233 |
| `InputConsole` | package-private | Pure Fabrication: lettura dell'input | `leggiRiga`, `leggiScelta`, `chiediSiNo`, `chiediNumero`, `scegliDaElenco`, `leggiRigaEntro`, `comeIndice` | 125 |

La regola fondamentale non cambia: **nessuna classe della CLI importa `unolegends.model`**. `SetupCli` usa solo
`ImpostazioniPartita`; `PartitaCli` usa solo `UnoLegendsGame` e `StatoPartitaDto`.

## Le modifiche, una per una

### 1. Una classe per caso d'uso: `SetupCli` e `PartitaCli`

**Cosa.** I metodi del menu di setup vanno in `SetupCli`, quelli della partita in `PartitaCli`. `UnoLegendsCli`
resta solo il punto di avvio:

```java
UnoLegendsGame controller = new SetupCli(input).configura();
new PartitaCli(controller, input).gioca();
```

**Perché.**
- **Un solo motivo per cambiare** per ogni classe (Single Responsibility). Un'opzione nuova tocca solo `SetupCli`,
  una fase nuova solo `PartitaCli`.
- **Lo stesso schema in tutti e tre gli strati.** Chi conosce il controller o la GUI trova la CLI organizzata allo
  stesso modo: setup → restituisce il controller della partita → partita.
- **`PartitaCli` riceve il controller nel costruttore.** Non può esistere una `PartitaCli` senza una partita già
  configurata, esattamente come `UnoLegendsGame` si ottiene solo da `ImpostazioniPartita.avviaPartita`.

La stampa dello stato (`mostraStato`, `descriviLegend`, `mostraClassifica`) resta in `PartitaCli`: si usa solo
durante la partita e cambia per lo stesso motivo dei turni (cosa mostrare mentre si gioca). Vedi le alternative
scartate.

### 2. `InputConsole`: da metodi statici a un oggetto che contiene il `reader`

**Cosa.** Tutta la lettura da tastiera passa da un oggetto `InputConsole`, creato una volta in `main` e condiviso
da `SetupCli` e `PartitaCli`. Le tre classi diventano oggetti con dei campi (`input`, `controller`) invece di
raccolte di metodi `static`.

**Perché.**
- **Sparisce il parametro `BufferedReader reader` da 13 firme.** Il dato che serve a tutti i metodi diventa un
  campo dell'oggetto.
- **Una sola classe conosce il `BufferedReader`** (information hiding). Le altre chiedono "un numero fra 2 e 6" o
  "una scelta da questo elenco" e ricevono una risposta già controllata. Se un giorno l'input arrivasse da un'altra
  fonte, cambierebbe solo `InputConsole`.
- **Niente stato globale.** L'alternativa più veloce era mettere il `reader` in un campo `static`, ma uno stato
  globale modificabile è uno degli errori riconosciuti: chiunque nel package potrebbe sostituirlo o usarlo.

`InputConsole` è una **Pure Fabrication**: "leggere dalla console" non è un concetto del gioco, è una classe
inventata per tenere alta la coesione delle altre. Infatti non sa nulla di UNO.

### 3. `scegliDaElenco`: tre copie diventano una

**Cosa.** Il ciclo "titolo, opzioni numerate da 0, leggi l'indice, ripeti se non è valido" ora è un solo metodo:

```java
int scegliDaElenco(String titolo, List<String> opzioni)
```

Lo usano la scelta della modalità, la scelta del Legend di ogni giocatore e la risposta a qualunque richiesta di
input della partita (colore, bersaglio, carta da tenere).

**Perché.**
- **DRY**: il formato dell'elenco e la gestione dell'errore sono una sola conoscenza, quindi stanno in un solo posto.
- **Restituisce l'indice e non la stringa**, perché alla scelta dei Legend serve l'indice per togliere dall'elenco
  il Legend appena preso (`liberi.remove(indice)`). Chi vuole la stringa fa `opzioni.get(indice)`.
- Con un elenco vuoto lancia `IllegalArgumentException`: sarebbe un errore di programmazione, non un caso da mostrare
  all'utente (stessa regola del resto del progetto).

Per la stessa ragione il ciclo "chiedi il numero di giocatori finché non è valido" è diventato
`chiediNumero(domanda, minimo, massimo)`.

### 4. `chiediEGiocaCarta`: tolto il blocco copiato

**Cosa.** Le tre righe "Digita l'indice della carta da giocare", lettura e giocata, identiche nel turno normale e
nella risposta allo stacking, sono ora un metodo privato di `PartitaCli`.

**Perché.** Stessa ragione del punto 3: se cambia il modo di scegliere una carta, si cambia in un posto.

### 5. Tolto `formattaOpzione`

**Cosa.** Dopo una scelta la CLI stampava "Hai scelto: Rosso" con il nome colorato. Per farlo `formattaOpzione`
confrontava il testo con i nomi dei colori e usava i propri codici ANSI. Ora stampa "Hai scelto: Rosso" senza colore.

**Perché.**
- **Prendeva una decisione confrontando un testo.** `"Rosso".equalsIgnoreCase(opzione)` funziona finché il nome del
  colore resta quello. Se in `Colore` diventa "rosso" o "Red", la CLI smette di colorare in silenzio.
- **Duplicava i codici ANSI** che esistono già in `Colore` (5 codici più il reset).
- **Non serviva.** Subito dopo arriva il messaggio dell'evento `COLORE_SCELTO` ("Anna sceglie il colore Rosso."),
  che il controller colora già con `Colore.formatta`. Il colore restava quindi visibile.

Una soluzione "corretta" con il colore anche in "Hai scelto" avrebbe richiesto un dato in più nel DTO per ogni
opzione. Non valeva la pena per un'informazione che compare comunque una riga dopo.

### 6. Piccole pulizie

- **`SECONDI_PER_UNO = 5`.** Il 5 era scritto due volte (nel testo "entro 5 secondi" e nel ciclo). Ora è una costante
  con un nome: non può più succedere di cambiare l'attesa e lasciare il testo vecchio.
- **L'attesa a tempo è passata in `InputConsole.leggiRigaEntro(secondi)`.** `PartitaCli` decide solo che cosa
  aspettarsi ("uno"), mentre `InputConsole` sa come si aspetta una riga senza bloccarsi (`ready()` invece di
  `readLine()`).
- **`switch` sulla scelta nei menu dei turni**, al posto di una catena di `if ("0".equals(scelta))`. Le voci del menu
  si leggono in colonna e la voce "3) usa l'abilità" è gestita in un solo `case`.
- **`parseIndice` è diventato `InputConsole.comeIndice`**, l'unico metodo statico rimasto: è una funzione pura
  (testo → indice) e la usa anche `PartitaCli` per l'indice digitato dopo una pesca.

## Cambiamenti visibili

1. **"Hai scelto: ..." non è più colorato.** Il colore resta nel messaggio dell'evento della riga successiva
   (punto 5).
2. **Indice non valido in una richiesta di input.** Prima, se si digitava un indice inesistente mentre si sceglieva
   un colore o un bersaglio, la CLI stampava "Hai scelto: nessuna opzione valida", mandava al controller una risposta
   vuota, che veniva rifiutata ("Risposta non valida. Riprova."), e la domanda ricompariva al giro successivo del
   ciclo. Ora la domanda si ripete subito ("Scelta non valida."), come già succedeva nel menu di setup.
   Il messaggio "Risposta non valida. Riprova." resta per il caso in cui sia il model a rifiutare la risposta.

## Alternative scartate

- **Un menu di azioni generico per i turni** (una mappa "voce → azione" o un oggetto Command per ogni voce). I menu
  sono tre, con voci diverse e una voce che compare solo a volte (l'abilità). Un'astrazione comune avrebbe richiesto
  più codice di quanto ne toglieva. In più, a differenza di `scegliDaElenco`, qui un comando non valido deve tornare
  al ciclo, che ristampa lo stato: è un comportamento diverso da "ripeti la domanda". Si potrà rivalutare se i menu
  diventano di più (*Rule of Three*).
- **Una classe a parte per la stampa dello stato** (`StampaStatoCli`). Sono circa 50 righe usate solo da
  `PartitaCli`, e cambiano per lo stesso motivo dei turni. Separarle avrebbe aggiunto un file senza togliere un
  motivo di cambiamento.
- **Un'interfaccia comune a CLI e GUI** (per esempio `IVista`). Le due interfacce hanno flussi di controllo opposti:
  la CLI guida lei il ciclo e aspetta l'input, la GUI reagisce ai clic. Ciò che hanno in comune (comandi, stato,
  messaggi) lo condividono già tramite il controller, quindi un'interfaccia in più non avrebbe niente da unificare.
- **Lasciare i metodi `static` e mettere il `reader` in un campo `static`.** Era la modifica più piccola, ma
  introduceva uno stato globale modificabile (punto 2).
- **Spostare i codici ANSI da `Colore` alla CLI.** È la soluzione completa del punto aperto sui colori, ma tocca model,
  controller e DTO (le carte e i messaggi arrivano già colorati). Esce dallo scopo di un refactoring della sola CLI e
  resta un punto aperto (vedi sotto).

## Come è cambiata la CLI, in numeri

| | Prima | Dopo |
|---|---|---|
| File della CLI | 1 | 4 |
| Righe del file più grande | 474 | 233 (`PartitaCli`) |
| Righe totali | 474 | 513 |
| Metodi `static` | 20 | 5 (`main`, `comeIndice` e i tre metodi di stampa, che non usano campi) |
| Metodi con il parametro `BufferedReader` | 13 | 0 |
| Copie del ciclo "elenco numerato" | 3 | 1 |
| Copie del blocco "digita l'indice e gioca" | 2 | 1 |
| Codici ANSI scritti nella CLI | 6 | 0 |
| Decisioni prese confrontando il nome di un colore | 5 | 0 |

Le righe totali crescono un po' (Javadoc delle classi nuove, costruttori, campi): il codice è stato **diviso per
responsabilità**, non compresso. Il guadagno è che ora:
- un'opzione o un Legend nuovo nel menu → `SetupCli` (e spesso nemmeno quella, perché le voci le elenca il controller);
- una fase nuova → `PartitaCli` (lo `switch` esaustivo non compila finché non la si gestisce);
- un modo diverso di leggere l'input o di presentare un elenco → `InputConsole`.

## Effetti sul resto del codice

- **Model e controller**: nessuna modifica.
- **GUI**: nessuna modifica.
- **Avvio**: invariato, `java -cp out unolegends.ui.UnoLegendsCli`.
- **Documentazione**: aggiornati `CLAUDE.md`, il README tecnico (sezioni 2, 3.1 e Flussi 1, 2 e 5) e
  `roles_and_patterns.md`. Nei punti aperti di `refactoring_controller.md` è segnato che la riduzione della CLI è
  stata fatta. I resoconti degli step e i diagrammi di sequenza sono storici e restano come erano.

## Verifiche

- Compilazione completa con `javac`.
- **Setup identico.** La versione vecchia (ricompilata da git) e quella nuova hanno ricevuto lo stesso input,
  con errori voluti: modalità inesistente, risposta diversa da s/n, numero di giocatori fuori dai limiti, nome vuoto,
  Legend inesistente. L'output del setup è risultato **identico carattere per carattere**.
- **Partita.** 40 sessioni con input casuale (20 Standard con stacking e Legend, 20 No Mercy con Legend, da 2 a 4
  giocatori), date sia alla versione vecchia sia a quella nuova. In tutte e due le versioni: 20 partite arrivate
  alla classifica, 20 sessioni finite per esaurimento dell'input, **nessuna eccezione**. Le abilità usate, i turni di
  stacking e le finestre UNO sono nello stesso ordine di grandezza (le differenze vengono dal mescolamento casuale
  del mazzo).
- Controllato a mano il cambiamento visibile n. 2: con un indice sbagliato la richiesta di bersaglio viene ripetuta
  subito.

## Punti aperti

- **Codici ANSI in `Colore`.** La CLI non li duplica più, ma restano nel model e arrivano già nei testi del DTO e nei
  messaggi (la GUI li deve togliere con `Tema.senzaAnsi`). La soluzione completa è spostarli nella CLI.
- **La GUI riconosce lo stato di un giocatore dal testo** (invariato, vedi `refactoring_controller.md`).
