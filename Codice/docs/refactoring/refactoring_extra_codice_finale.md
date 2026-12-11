# Refactoring Extra — Codice Finale: `GestorePesca` e Pattern GoF `State` (`StatoPartita`)

**Contesto:** Prosecuzione mirata del [refactoring di `Partita`](refactoring_partita.md) e degli step di [allineamento alle dispense](../allineamento_slide/ROADMAP_SLIDE.md).  
**Invariante:** il comportamento del gioco, l'API pubblica di `Partita` verso controller/effetti/strategie e il disaccoppiamento UI/Model restano **invariati**.

---

## 1. Il problema di partenza e i riferimenti alle dispense

Nonostante la prima estrazione di `OrdineDiGioco`, `Classifica` e `RegistroEventi` ([`refactoring_partita.md`](refactoring_partita.md)), **`Partita.java` aveva ancora 620 righe e 13 campi d'istanza**. In particolare presentava quattro problemi strutturali ben descritti nelle dispense del corso:

1. **Bassa coesione / tendenza al *Blob object*** (`17-Chap17.pdf`, `17-Chap17-part2.pdf`, `19-Chap20.pdf` — *code smells*: *class with lots of code*, *class with many instance variables*):
   * `Partita` gestiva ancora direttamente ~120 righe di meccanica di **pesca, rimescolamento dagli scarti, sconti/immunità passive e `Accumulo`**.
2. **Controlli condizionali ripetuti sullo stato** (`19-Chap20.pdf` — *Replace Conditional with Polymorphism*; `25-OtherDesignPatterns.pdf` — **GoF State**):
   * Tutti e 7 i comandi del turno (`giocaCarta`, `rispondiInput`, `pescaCarta`, `passaTurno`, `completaDichiarazioneUno`, `accettaPenalita`, `isAbilitaUsabile`/`usaAbilita`) si aprivano con `if (fase != ...) return false;`.
3. **Campi `null` validi solo in singole fasi** (*Low Data Cohesion*, `17-Chap17-part2.pdf`):
   * `azioneInAttesa` esisteva solo in `ATTESA_INPUT` (`null` in tutte le altre 5 fasi);
   * `cartaAppenaPescata` esisteva solo in `POST_PESCA` (`null` in tutte le altre 5 fasi).
4. **Ambiguità terminologiche della macchina a stati:**
   * L'enum si chiamava `FaseTurno`, ma includeva `TERMINATA` (che è lo stato finale della *Partita*, non di un singolo turno).
   * La fase principale si chiamava `NORMALE`, poco esplicativo e omonimo di `ModalitaDiGioco.NORMALE` (partita Standard).

### Alternativa scartata: un unico `GestoreTurno`
Prima di procedere è stata valutata l'estrazione di un unico `GestoreTurno` delegato da `Partita`. È stata **scartata** sulla base delle controindicazioni di **Pure Fabrication** in `20-Chap23-24-25.pdf`:
> Abusare della *behavioral decomposition* creando classi "Gestore" prive di dati propri sposta semplicemente il *Blob object* da `Partita` al nuovo gestore (che avrebbe comunque bisogno di quasi tutti i campi di `Partita`), peggiorando l'accoppiamento.

Si è quindi scelto di estrarre **due sole responsabilità con dati propri e confini netti**: `GestorePesca` (pesca + `Mazzo` + `Accumulo`) e il pattern GoF **`State`** (`unolegends.model.stati`).

---

## 2. Parte 1 — Estrazione di `GestorePesca` (Extract Class / Pure Fabrication)

**File:** [`unolegends/model/GestorePesca.java`](../../src/main/java/unolegends/model/GestorePesca.java) *(170 righe, package-private)*

### Responsabilità e dati incapsulati
Seguendo **Extract Class** (`19-Chap20.pdf`) e **GRASP Pure Fabrication / Creator** (`17-Chap17.pdf`, `20-Chap23-24-25.pdf`), `Partita` crea e possiede `GestorePesca` nel costruttore, spostandovi:
* **Campi rimossi da `Partita`:** `Mazzo` e `Accumulo`.
* **Collaboratori condivisi:** `PilaDegliScarti`, `RegoleDiGioco`, `RegistroEventi`.
* **Operazioni coese:**
  * `pescaSingola(Giocatore)`: preleva dal mazzo e, se vuoto, rimescola automaticamente dalla `PilaDegliScarti`;
  * `pescaCarte(Giocatore, int)`: pesca fino a `N` carte fermandosi se mazzo e scarti sono esauriti;
  * `pescaFinoA(...)` / `applicaPescaFinoA(...)`: pesca condizionata (No Mercy / Roulette) fino a condizione d'arresto o soglia di eliminazione;
  * `applicaPescaForzata(...)` / `applicaPenalita(...)` / `consumaAccumulo(...)`: gestione completa di penalità, passive di sconto/immunità (`PescaRidotta` + `PescaForzata`) e ciclo di vita di `Accumulo` (con guardia `Objects.requireNonNull(accumulo, ...)` in `consumaAccumulo`);
  * `rimettiInFondo(Carta)` e `reinserisciERimescola(Collection<Carta>)`.

### Scelte di accoppiamento
* **Nessun riferimento circolare:** `GestorePesca` non memorizza un campo `Partita`; riceve `Partita` solo come parametro (*parameter visibility*, `18-Chap18-19.pdf`) nei soli due metodi `pescaFinoA` / `applicaPescaFinoA` che interrogano `regole.isEliminato(giocatore, partita)`.
* **Legge di Demetra preservata:** `GestorePesca` resta **package-private** in `unolegends.model`. Effetti (`model.effetti`), strategie (`model.rules`) e stati (`model.stati`) continuano a parlare soltanto con `Partita`, che espone deleghe di una riga verso `gestorePesca`.

---

## 3. Parte 2 — Pattern GoF `State` + `Flyweight` (`unolegends.model.stati`)

In `step2_seconda_iter.md` il pattern **State** era stato esplicitamente rimandato al momento in cui gli `if` sulla fase fossero cresciuti con stacking e Legend. Con 6 fasi e 8 comandi, il caso è diventato esattamente sovrapponibile agli esempi canonici di `25-OtherDesignPatterns.pdf` (*TCPConnection* e *Simple Music System*).

### Architettura del sottopackage (gerarchia piatta a 1 solo livello)

```text
Partita (Context / Coordinatore)
   │ delega comandi e query di stato
   ▼
StatoPartita (abstract class — GoF State)
   ├── StatoInizioTurno      (Flyweight)  <-> FasePartita.INIZIO_TURNO
   ├── StatoPostPesca        (con stato)  <-> FasePartita.POST_PESCA
   ├── StatoRispostaStacking (Flyweight)  <-> FasePartita.RISPOSTA_STACKING
   ├── StatoAttesaInput      (con stato)  <-> FasePartita.ATTESA_INPUT
   ├── StatoAttesaUno        (Flyweight)  <-> FasePartita.ATTESA_UNO
   └── StatoTerminata        (Flyweight)  <-> FasePartita.TERMINATA
```

> **Scelta del sottopackage `unolegends.model.stati`:** mantiene `unolegends.model` pulito seguendo la stessa convenzione di `model.effetti` e `model.legend`. Poiché in Java un sottopackage è un package distinto, i metodi di servizio su `Partita` usati dagli stati (`cambiaStato`, `mettiInAttesa`, `chiudiTurno`, `verificaEliminazioni`, `registraTerminato`, `impostaColoreDaCarta`, `pescaCarte`, `consumaAccumulo`, `getRegole`) sono `public` per convenzione di dominio (stessa **Alternativa A** già motivata in [`refactoring_package.md`](refactoring_package.md)). I client esterni (`controller`, `ui`) continuano a non interagire mai con gli oggetti `StatoPartita` (`25-OtherDesignPatterns.pdf`: *"Clients do not interact directly with State objects"*).

---

### Perché `public abstract class StatoPartita` è utile (4 ruoli concreti)

[`StatoPartita.java`](../../src/main/java/unolegends/model/stati/StatoPartita.java) *(132 righe)* svolge quattro compiti precisi:

1. **Contratto unico polimorfico per `Partita`:**
   dichiara tutti i possibili comandi (`giocaCarta`, `rispondiInput`, `pescaCarta`, `passaTurno`, `completaDichiarazioneUno`, `accettaPenalita`, `isAbilitaUsabile`, `usaAbilita`) e le query di stato (`getCartaAppenaPescata`, `getRichiestaInput`). Così `Partita` scrive una sola riga per comando (`return stato.pescaCarta(this);`) senza alcun `if` o `instanceof`.
2. **Perché i metodi di default ritornano `false` / `null`:**
   invece di rendere tutti i metodi `abstract` (costringendo ogni sottoclasse a implementare 8 metodi vuoti), `StatoPartita` fornisce il comportamento di default **"comando rifiutato" (`return false`)** e **"dato non presente in questo stato" (`return null`)**.
   * Questo **sostituisce la guardia `if (fase != ...)`**: un comando è rifiutato in tutti gli stati per default e viene abilitato **solo** dove ha senso.
   * Riduce drasticamente il boilerplate: `StatoTerminata` ha **0 `@Override`** (15 righe totali), `StatoAttesaUno` ne ha **1**, `StatoRispostaStacking` **2**, `StatoPostPesca` **3**.
   * È identico all'esempio del *Music System* in `25-OtherDesignPatterns.pdf`, dove i pulsanti non pertinenti nello stato `STOPPED` non producono effetto.
3. **Incapsula l'etichetta `FasePartita` per il controller (`private final FasePartita fase` + `final getFase()`):**
   ogni stato concreto passa il proprio enum a `super(FasePartita.XXX)` nel costruttore. Così:
   * spariscono **6 `@Override getFase()`** ripetitivi;
   * `ConvertitoreStato` continua a leggere `partita.getFase()` (`FasePartita`) per costruire `StatoPartitaDto`, restando completamente disaccoppiato dalle classi di `model.stati`.
4. **Centralizza la giocata condivisa (`protected final giocaCartaDallaMano(...)` + `completaGiocata` + `deveDichiarareUno`):**
   giocare una carta dalla mano segue la **stessa identica sequenza** in tre stati distinti (`StatoInizioTurno`, `StatoPostPesca`, `StatoRispostaStacking`): validazione carta, gestione eventuale input, spostamento sugli scarti, aggiornamento colore, attivazione effetto, controllo Mercy rule, controllo vittoria, controllo finestra UNO, chiusura turno.
   * Metterla come helper `protected final` nella classe base evita sia di duplicare ~60 righe in 3 classi (*Duplicated Code*, `19-Chap20.pdf`), sia di introdurre una classe astratta intermedia extra (`StatoConGiocata`), mantenendo la **gerarchia piatta a 1 solo livello** esattamente come nel diagramma GoF.

*(La classe è `abstract` perché non ha senso istanziare uno "stato generico" di partita: esistono soltanto i 6 stati concreti.)*

---

### Perché gli stati concreti usano `@Override`
Nel pattern GoF **State**, `Partita` tiene un riferimento tipizzato alla superclasse (`private StatoPartita stato`) e chiama `stato.<comando>(this)` affidandosi al **dynamic dispatch (polimorfismo)**.
* Ogni `@Override` in uno stato concreto dichiara esplicitamente: *"nel mio stato questo comando è ammesso, quindi sostituisco il `return false` ereditato con il comportamento reale di dominio"* (comprese le sue validazioni interne, es. `isAbilitaUsabile` in `StatoInizioTurno` o `validaRispostaInput` in `StatoAttesaInput`).
* Se un metodo non fosse sovrascritto da `StatoPartita`, `Partita` non potrebbe invocarlo polimorficamente e dovrebbe tornare a usare `if (stato instanceof ...)`, annullando lo scopo del pattern.
* I metodi di supporto interni a un singolo stato (es. `pescaConScelta`, `concludiPescaVolontaria`, `completaAbilita` in `StatoInizioTurno`) sono `private static` e infatti **non** hanno `@Override`.

---

### Perché sono esattamente 6 stati distinti (matrice dei comandi)
Anche se quasi ogni stato attende un'azione dell'utente, in una macchina a stati due stati sono distinti **se e solo se cambia l'insieme dei comandi leciti o il loro comportamento**:

| Stato concreto | Tipo | Dati propri | `giocaCarta` | `pescaCarta` | `passaTurno` | `usaAbilita` | `accettaPenalita` | `rispondiInput` | `completaUno` |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **`StatoInizioTurno`** | Flyweight | — | ✅ | ✅ | ❌ | ✅ | ❌ | ❌ | ❌ |
| **`StatoPostPesca`** | Con stato | `cartaAppenaPescata` | ✅ | ❌ | ✅ | ❌ | ❌ | ❌ | ❌ |
| **`StatoRispostaStacking`** | Flyweight | — | ✅ *(pesca ≥)* | ❌ | ❌ | ❌ | ✅ | ❌ | ❌ |
| **`StatoAttesaInput`** | Con stato | `effetto`, `completamento` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ *(opzioni)* | ❌ |
| **`StatoAttesaUno`** | Flyweight | — | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ *(timer 5s)* |
| **`StatoTerminata`** | Flyweight | — | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ |

Nessuna riga è uguale a un'altra:
* **`StatoPostPesca` ≠ `StatoInizioTurno`:** dopo la pesca non si può ripescare né usare l'abilità, ma si può passare.
* **`StatoRispostaStacking` ≠ `StatoInizioTurno`:** sotto accumulo non si può pescare, passare né usare l'abilità; si può solo rilanciare o accettare l'intero accumulo.
* **`StatoAttesaUno` ≠ `StatoAttesaInput`:** il primo è una finestra temporizzata di 5 secondi con esito booleano (gestita diversamente sia in CLI sia in GUI), il secondo è una scelta discreta tra opzioni generate da un `IEffetto` senza scadenza.
* **Condivisione Flyweight (`25-OtherDesignPatterns.pdf`):** i 4 stati senza campi d'istanza espongono un'unica istanza condivisa `INSTANCE` (*"if State objects have no instance variables, different Contexts can share the same State instances — States are intended as Flyweights"*). I 2 stati con dati (`StatoPostPesca`, `StatoAttesaInput`) vengono istanziati al bisogno (*"creating State objects as needed"*), eliminando del tutto i campi `null` da `Partita`.

### Classi ridondanti eliminate
* **`AzioneInAttesa.java` eliminata:** prima serviva a tenere insieme `(effetto, completamento)` in un unico campo nullable su `Partita`. Ora quel ruolo è svolto direttamente da `StatoAttesaInput`, che detiene i due campi `final`.
* **`StatoConGiocata.java` evitata/eliminata:** assorbita dal metodo `protected final giocaCartaDallaMano(...)` in `StatoPartita`.

---

## 4. Parte 3 — Allineamento terminologico (`FasePartita`, `INIZIO_TURNO`, `TERMINATA`)

1. **`FaseTurno` → `FasePartita` e `StatoTurno` → `StatoPartita`:**
   poiché il `Context` è `Partita` e la macchina a stati include `TERMINATA` (fine dell'intera partita), il nome `Partita` elimina l'incongruenza semantica di avere una fase "partita terminata" dentro un enum chiamato `FaseTurno`.
2. **Perché `TERMINATA` resta uno stato (e non un booleano separato):**
   `StatoTerminata` è lo **stato finale assorbente** della macchina a stati UML. Sostituirlo con un `boolean terminata` su `Partita` reintrodurrebbe sia gli `if (terminata) return false;` in ogni metodo sia stati teoricamente inconsistenti (es. `terminata == true` con stato `StatoAttesaInput`).
3. **`NORMALE` → `INIZIO_TURNO`:**
   sostituisce il nome generico `NORMALE` (omonimo di `ModalitaDiGioco.NORMALE`) con un nome che indica chiaramente il punto del turno in contrapposizione a `POST_PESCA` e `RISPOSTA_STACKING`. Aggiornato coerentemente in `FasePartita`, `StatoPartitaDto.Fase`, `ConvertitoreStato`, `PartitaCli` e `PannelloTavolo`.

---

## 5. Impatto sul codice (Prima vs Dopo)

| Metrica / Classe | Prima | Dopo |
| :--- | :---: | :---: |
| **`Partita.java` — righe totali** | **620** | **250** (*-60%*) |
| **`Partita.java` — campi d'istanza** | **13** | **9** |
| **Campi `null` dipendenti dalla fase in `Partita`** | 2 (`azioneInAttesa`, `cartaAppenaPescata`) | **0** |
| **Controlli `if (fase != ...)` nei comandi di `Partita`** | 7 | **0** |
| **`GestorePesca.java`** | *(dentro `Partita`)* | 170 righe (package-private) |
| **`unolegends.model.stati`** | *(assente)* | 7 file: `StatoPartita` (132) + 6 stati (15–107 righe ciascuno) |
| **Modifiche a `model.effetti`, `model.legend`, `model.rules`** | — | **0 file toccati** |

```text
UnoLegendsGame (Controller / Facade)
       │ comandi + query
       ▼
    Partita (250 righe — Context & Coordinatore)
       ├──► StatoPartita    (GoF State + Flyweight: 6 stati in model.stati)
       ├──► GestorePesca    (Extract Class / Pure Fabrication: Mazzo + Accumulo + passive pesca)
       ├──► OrdineDiGioco   (Information Expert: turni, senso, salti, congelati)
       ├──► Classifica      (Information Expert: terminati, eliminati, graduatoria)
       ├──► RegistroEventi  (Pure Fabrication: coda pull di EventoPartita)
       └──► RegoleDiGioco   (Strategy / Protected Variations: compatibilità, pesca, fine, stacking)
```

---

## 6. Verifiche eseguite

* **Compilazione pulita (JDK 21.0.11, `-encoding UTF-8`):** 0 errori su tutto `src/main/java` (CLI + GUI Swing).
* **Test di non-regressione automatici:**
  * Verifica puntuale delle guardie di stato (rifiuto di tutti i comandi illeciti in `INIZIO_TURNO`, `POST_PESCA`, `ATTESA_INPUT`, `TERMINATA`).
  * Verifica dedicata della *Doppia pesca* de *L'Acrobata* (`INIZIO_TURNO` → `ATTESA_INPUT` → `POST_PESCA` con `cartaAppenaPescata` valorizzata → `passaTurno` con azzeramento).
  * **200 partite simulate** (Standard e No Mercy, 2–6 giocatori, Endless, Stacking, Mercy Rule e tutti e 6 i Legend): **200/200 terminate correttamente** senza eccezioni, tutte e **6/6 le fasi** attraversate, **34.599 messaggi** prodotti (tutti non vuoti) e **3.610 abilità** attivate.

---

## 7. Sintesi rapida per l'orale (riferimenti diretti alle dispense)

* **"Come avete snellito `Partita`?"** → Abbiamo applicato **Extract Class** (`19-Chap20.pdf`) estraendo `GestorePesca` (**Pure Fabrication**, `20-Chap23-24-25.pdf`) per la gestione di mazzo/pesche/accumulo e il pattern **GoF State + Flyweight** (`25-OtherDesignPatterns.pdf`) nel sottopackage `unolegends.model.stati`, riducendo `Partita` da 620 a 250 righe (-60%).
* **"Perché non un unico `GestoreTurno`?"** → Perché avrebbe spostato il *Blob object* in un'altra classe priva di dati propri, ricadendo nella controindicazione di *Pure Fabrication* (eccessiva *behavioral decomposition*, `20-Chap23-24-25.pdf`).
* **"Perché `StatoPartita` è `abstract` con metodi che tornano `false`/`null` e `giocaCartaDallaMano` `protected`?"** → I default `false`/`null` incapsulano il rifiuto automatico dei comandi non leciti (come nel *Music System* di `25-OtherDesignPatterns.pdf`); ogni stato concreto fa `@Override` solo dei comandi abilitati (polimorfismo); `giocaCartaDallaMano` evita di duplicare la stessa logica di giocata nei 3 stati che la consentono, mantenendo la gerarchia piatta a un solo livello.
* **"Perché `StatoTerminata` è uno stato della `Partita`?"** → È lo stato finale assorbente della macchina a stati del `Context` `Partita`: rifiuta automaticamente ogni comando (0 `@Override`) ed evita flag booleani separati che potrebbero creare stati inconsistenti.
