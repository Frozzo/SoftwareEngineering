# Refactoring di Partita (2026-11-30)

Come il [refactoring del controller](refactoring_controller.md), anche questo è una pulizia del design
fatta tra lo Step 6 e lo Step 7. Non è uno step della roadmap. **Il comportamento del gioco non cambia**:
lo dimostra il confronto descritto in fondo.

## Il problema di partenza

`Partita` aveva circa **1060 righe**. Di queste circa 455 erano commenti, molti dei quali raccontavano la
storia del codice ("prima esisteva…", "fino allo Step 5 si chiamava…"). Dentro c'erano sette
responsabilità diverse:

| Responsabilità | Cosa conteneva | Legata alla fase del turno? |
|---|---|---|
| Ordine di gioco | indice attivo, senso, salto, turni extra, "chi viene dopo", congelati | no |
| Classifica | terminati, eliminati, classifica finale | no |
| Registro eventi | lista degli eventi, registra/preleva | no |
| Pesca | pesca singola, forzata, "a ripetizione" | in parte |
| Comandi e fasi | `giocaCarta`, `rispondiInput`, `pescaCarta`, `chiudiTurno`, Mercy rule, UNO | **sì** |
| Stacking | accumulo, `applicaPenalitaPesca`, `accettaPenalita` | **sì** |
| Abilità dei Legend | `isAbilitaUsabile`, `usaAbilita`, `completaAbilita` | **sì** |

Le prime tre non hanno niente a che fare con la fase del turno: sono blocchi coesi che si possono
spostare senza toccare la logica dei comandi.

## Le scelte fatte

### 1. Tre classi estratte, la pesca rimandata

| Classe nuova | Ruolo GRASP | Attributi | Metodi principali |
|---|---|---|---|
| `OrdineDiGioco` | Information Expert sull'ordine dei turni | `giocatori`, `indiceAttivo`, `sensoOrario`, `saltaProssimo`, `turniExtra`, `registro` | `avanza()`, `getProssimo()`, `getPartecipantiNelSenso()`, `invertiSenso()`, `segnalaSalto()`, `annullaSalto()`, `concediTurnoExtra()`, `iniziaDalPrimo()` |
| `Classifica` | Information Expert sull'ordine d'arrivo | `terminati`, `eliminati`, `finale` | `registraTerminato(g) : int`, `registraEliminato(g)`, `stila(giocatori)`, `getVincitore()` |
| `RegistroEventi` | Pure Fabrication | `eventi` | `registra(evento)`, `preleva()` |

**Perché queste tre.** Hanno dati propri e regole proprie, e `Partita` le usa senza bisogno di sapere come
funzionano dentro. Per esempio `OrdineDiGioco` contiene tutta la logica di "a chi tocca":
1. prima i turni extra;
2. poi il salto;
3. poi i congelati, il cui turno viene consumato;
4. il tutto nel senso di gioco corrente.

`Partita` ora dice soltanto `ordine.avanza()`.

**Perché non la pesca (`GestorePesca`).** Effetti e strategie chiamano i metodi di pesca su `Partita`, quindi lì
sarebbero rimaste comunque deleghe di una riga, e il guadagno sarebbe stato piccolo. In più
`applicaPescaFinoA` deve sapere se il bersaglio va eliminato, cosa che richiede `Partita`. Si rivaluterà se
`Partita` crescerà ancora.

**Perché non stacking e abilità.** Cambiano la `fase` e chiamano `chiudiTurno()` e `mettiInAttesa()`. Per
estrarli servirebbe un'interfaccia verso `Partita` più complicata del codice da spostare: sono il lavoro del
coordinatore e restano lì.

### 2. Chi crea le classi nuove: `Partita`, nel costruttore

Si applica il pattern **Creator**: B crea A se B *contiene* A e ha i dati per inizializzarlo. `Partita`
contiene le tre classi (nascono e muoiono con la partita, in UML è una composizione) e riceve la lista dei
giocatori che serve a `OrdineDiGioco`.

```
new Partita(giocatori, mazzo, scarti, regole)       firma invariata
  ├─ registro   = new RegistroEventi()               creato per primo: lo usa anche l'ordine
  ├─ ordine     = new OrdineDiGioco(giocatori, registro)
  └─ classifica = new Classifica()
```

**Alternativa scartata: farle creare a `PartitaFactory` e passarle al costruttore.**
- Il costruttore sarebbe passato da 4 a 7 parametri.
- La factory avrebbe dovuto conoscere il cablaggio interno (`OrdineDiGioco` e `Partita` condividono il
  registro).
- Passare i collaboratori dall'esterno serve quando li si vuole **sostituire**, come le strategie in
  `RegoleDiGioco`. Qui c'è un solo modo di gestire l'ordine dei turni: non ci sono interfacce né varianti.

**Conseguenza:** `PartitaFactory`, il controller, gli effetti e le strategie **non sono cambiati**, e le tre
classi sono package-private.

### 3. La lista dei giocatori è immutabile e condivisa

`Partita` crea la lista una volta con `List.copyOf` e la passa a `OrdineDiGioco`: tutti e due tengono un
riferimento alla stessa lista.

Non c'è rischio di disallineamento perché **la lista non cambia mai** dopo la creazione:
- chi finisce le carte o viene eliminato resta nella lista e cambia solo il suo `StatoGiocatore`;
- gli scambi di mano modificano i `Giocatore`, non la lista.

**Alternativa scartata:** far tenere la lista solo a `OrdineDiGioco` e farla chiedere a `Partita` ogni volta
(bersagli, Mercy rule, classifica). Avrebbe aggiunto deleghe senza proteggere da nessun errore reale.

### 4. Chi registra gli eventi: chi si accorge che sono successi

- **`OrdineDiGioco` registra i suoi eventi**: turno extra, turno saltato, turno congelato e senso invertito.
  Nascono **dentro** `avanza()`, e in numero variabile: un solo avanzamento può produrre "turno saltato" più
  un "turno congelato" per ogni congelato incontrato. Restituirli a `Partita` avrebbe complicato l'API.
- **`Classifica` non registra eventi**: restituisce la posizione e l'evento lo scrive `Partita`.
  ```java
  int posizione = classifica.registraTerminato(g);
  registraEvento(EventoPartita.giocatoreTerminato(g, posizione));
  ```
  Qui l'evento è il risultato diretto di una chiamata fatta da `Partita`. Per l'eliminazione, poi, è
  comunque `Partita` ad agire: rimette le carte nel mazzo e controlla la fine della partita. Così
  `Classifica` resta un expert puro, senza dipendenze.

### 5. Gli effetti continuano a parlare solo con `Partita`

Gli effetti chiamano `segnalaSaltoTurno()`, `cambioGiro()`, `getProssimoGiocatore()`, `concediTurnoExtra()`,
ecc. Questi metodi sono rimasti su `Partita` come **deleghe di una riga** verso `OrdineDiGioco`.

**Alternativa scartata:** far chiamare agli effetti `partita.getOrdine().segnalaSalto()`. Violerebbe la
**Legge di Demetra** ("parla solo con i vicini"): ogni effetto dipenderebbe dalla struttura interna di
`Partita` e circa 15 file sarebbero cambiati. Con le deleghe `Partita` resta l'unico punto di contatto per
effetti e strategie, e la sua struttura interna resta libera di cambiare.

### 6. Commenti: solo dove la logica non si capisce dal nome

Prima i Javadoc erano su quasi tutti i metodi e mescolavano tre cose: il *cosa* (spesso già detto dal nome),
il *perché* e la *storia*. La regola nuova, scritta anche in `CLAUDE.md`:

- **restano** i Javadoc sulle classi (ruolo GRASP e perché esistono) e sui metodi con logica non ovvia:
  ordine dei controlli (`completaGiocata`, `avanza`), casi limite (`verificaEliminazioni`,
  `accettaPenalita`), decisioni prese (`bloccaProssimo`, `applicaPescaFinoA`, `deveDichiarareUno`), punti
  unici (`chiudiTurno`, `applicaPescaForzata`, `trovaProssimoIndice`);
- **spariscono** i Javadoc su getter e deleghe ovvie (`getFase`, `isSensoOrario`, `segnalaSaltoTurno`…);
- **spariscono** le note storiche ("prima esisteva `effettoInizialeInAttesa`…", "sostituisce
  `getAvversariInGioco()`…"): quella storia è già nei resoconti degli step.

Ho anche corretto un Javadoc orfano ("Fase corrente del turno") che era finito sopra `getAccumulo` invece che
sopra `getFase`.

### 7. Piccole semplificazioni interne

- `concludiPartita()` è stato unito a `verificaFinePartita()`: ora si riduce a `classifica.stila(...)` più
  l'azzeramento dello stato del turno.
- `eliminaGiocatore` è diventato privato (lo chiama solo `verificaEliminazioni`, che controlla già che il
  giocatore sia in gioco).

## I vantaggi della divisione

1. **Ogni classe ha un solo motivo per cambiare** (Single Responsibility):
   - una regola nuova sul giro (es. "salta due") si scrive in `OrdineDiGioco`;
   - un criterio nuovo di classifica in `Classifica`;
   - una fase o un comando nuovo in `Partita`.

   Prima ognuna di queste modifiche passava dallo stesso file da 1000 righe.
2. **Le regole delicate sono garantite dalla struttura, non da una convenzione.**
   - Prima "non scrivere `(i ± 1) % n` altrove" era solo un avviso in CLAUDE.md. Ora `trovaProssimoIndice`
     è **privato** di `OrdineDiGioco`: nessun altro può riscriverlo.
   - Lo stesso vale per i campi `saltaProssimo` e `turniExtra`: si modificano solo con i metodi pensati per
     farlo.
3. **`Partita` si legge come un coordinatore.**
   - I metodi rimasti parlano di fasi, comandi, stacking e abilità.
   - Dove prima c'era la meccanica degli indici ora c'è un nome che dice cosa succede: `ordine.avanza()`,
     `classifica.stila(giocatori)`.
4. **Coesione alta e accoppiamento basso.**
   - Le tre classi non conoscono `Partita`.
   - `Classifica` non conosce nemmeno gli eventi.
   - Si possono capire (e provare) da sole.
5. **Interfaccia esterna invariata.** `Partita` espone gli stessi metodi di prima. Controller, effetti,
   strategie e factory non se ne sono accorti: il refactoring è rimasto contenuto.
6. **Commenti più utili.** Con meno commenti, quelli rimasti si notano: segnalano dove c'è davvero qualcosa
   da capire.

## In numeri

| | Prima | Dopo |
|---|---|---|
| Righe di `Partita` | 1060 | 730 |
| di cui commenti | circa 455 | 202 |
| di cui codice | circa 530 | 459 |
| Campi di `Partita` | 18 | 13 |
| Classi del turno | 1 | 4 (`Partita` 730, `OrdineDiGioco` 172, `Classifica` 68, `RegistroEventi` 28) |

Il codice totale cresce leggermente, da circa 530 a circa 617 righe nelle quattro classi. Il motivo sono le
deleghe di una riga e le dichiarazioni delle classi nuove: è il prezzo della divisione, ed è piccolo.
Il guadagno vero è nella **leggibilità** di `Partita` (−330 righe) e nella separazione delle
responsabilità, non nel numero totale di righe.

## Verifica

Il criterio era: **stesso comportamento, riga per riga.**

- Un programma esterno (senza JUnit, come previsto) gioca **100 partite deterministiche**, passando solo
  dall'API pubblica dei controller.
  - Modalità, opzioni, numero di giocatori e Legend sono casuali, ma con un seme fisso.
  - Anche il mescolamento del mazzo usa un seme fisso: tutta la casualità del gioco passa da
    `Collections.shuffle`.
- A ogni passo il programma scrive messaggi, fase, giocatore di turno, senso, carta in cima, accumulo,
  abilità disponibile, carte nel mazzo, stato di ogni giocatore e classifica.
- La traccia (41.527 righe) è stata generata con il codice **prima** e **dopo** il refactoring: **i due file
  sono identici**. Le 100 partite terminano tutte e attraversano tutte le fasi, comprese stacking,
  eliminazioni, Endless, abilità e congelamenti.

## Documentazione aggiornata

- `CLAUDE.md`: descrizione di `Partita` con le tre classi nuove, avanzamento del turno, fine partita,
  convenzione sui commenti.
- `Codice/README.md`: tabella degli attributi di `Partita`, flussi di avvio e di gioco, sezione
  sull'avanzamento del turno.
- `docs/domain_class_diagram.puml`: `Partita` aggiornata, tre classi nuove con composizione, campi testo di
  `Legend`, `OpzionePartita` e `ModalitaDiGioco` (dal refactoring del controller).
- `StatoGiocatore`: un riferimento nel Javadoc al vecchio `trovaProssimoIndiceInGioco`.

I resoconti degli step restano storici e non sono stati toccati.

## Punti aperti

- **`GestorePesca`**: da rivalutare se `Partita` crescerà ancora.
- **Tre domande alle passive fatte da `Partita` invece che da `RegoleDiGioco`.** Sono
  `bloccaProssimo` (immunità al Blocca), `getBersagliSelezionabili` (Ghost) e `isPenalitaAnnullata`. Passano
  comunque dagli hook di `IPassiva` e non nominano nessun Legend, ma per coerenza potrebbero diventare metodi
  di `RegoleDiGioco`.
- **Commenti nel resto del model.** La nuova regola è stata applicata a `Partita` e alle classi nuove; le
  altre classi (effetti, regole, `Giocatore`) hanno ancora i Javadoc nello stile di prima.
