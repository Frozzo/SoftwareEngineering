# Rimozione del Singleton dalle factory del mazzo (2026-12-10)

**Classi toccate:** `StandardMazzoFactory`, `NoMercyMazzoFactory`, `ModalitaDiGioco`.
**Documenti collegati:** [`../allineamento_slide/step3_package_dominio_e_factory.md`](../allineamento_slide/step3_package_dominio_e_factory.md) (scelta 3.C, che questo documento rivede), [`audit_architetturale.md`](../allineamento_slide/audit_architetturale.md) (`[M7]`).

## 1. Cosa è cambiato

Le due factory concrete del mazzo non sono più Singleton:

- tolti il campo `private static ... instance`, il costruttore `protected` e il metodo `public static synchronized getInstance()`;
- l'enum `ModalitaDiGioco` crea lui le factory: `NORMALE("Standard", new StandardMazzoFactory(), Set.of())` e `NO_MERCY("No Mercy", new NoMercyMazzoFactory(), Set.of(OpzionePartita.STACKING))`.

Il pattern **Factory polimorfica** resta com'era: l'interfaccia `MazzoFactory`, le due implementazioni e la chiamata polimorfica `mazzoFactory.creaMazzo()` in `PartitaFactory`. Si toglie solo il Singleton, che stava sopra le factory.

## 2. Perché lo abbiamo tolto

Nello Step 3 delle slide (scelta 3.C) il Singleton era stato riportato alla forma canonica delle dispense (lazy, `synchronized`, costruttore `protected`) per farlo coincidere con le slide. Analizzandolo meglio, abbiamo visto che **nel nostro progetto non risolve nessun problema**: un pattern si giustifica con il problema che risolve, non con la sua presenza nelle slide.

### Il problema che il Singleton risolve

In Larman (caso di studio POS, `ServicesFactory`) Factory e Singleton si combinano per un problema di **visibilità**: molte classi devono raggiungere **la stessa** istanza della factory senza passarsela come parametro. Il Singleton offre un'istanza unica e un punto di accesso globale (`getInstance()`).

### Da noi quel problema è già risolto dall'enum

| Garanzia del Singleton | Chi la dà già nel nostro codice |
|---|---|
| **Una sola istanza** | Ogni costante di `ModalitaDiGioco` viene creata una sola volta dalla JVM, quando la classe viene inizializzata; la factory che contiene è quindi unica. |
| **Accesso globale** | Chiunque arriva alla factory con `modalita.getMazzoFactory()`; l'unico cliente reale è `PartitaFactory`, che la riceve dalla configurazione. |
| **Stato condiviso coerente** | Non serve: le factory **non hanno stato** (nessun campo d'istanza). `creaMazzo()` costruisce ogni volta una lista nuova; anche due istanze si comporterebbero in modo identico. |

Il Singleton quindi **ripeteva garanzie già presenti**, e in più aggiungeva:

- uno **stato globale** (campo `static` modificabile) e un metodo `synchronized`, senza che il programma usi più thread;
- un'**inizializzazione lazy inutile**: l'enum chiama `getInstance()` di entrambe le factory appena viene caricato (cioè all'apertura del menu, con `ModalitaDiGioco.values()`), quindi l'istanza non veniva mai rimandata;
- un'**unicità non garantita**: in Java `protected` comprende la visibilità di package, perciò qualunque classe di `unolegends.model` poteva comunque scrivere `new StandardMazzoFactory()`.

Aggiungeva complessità senza nessun beneficio: per questo lo abbiamo tolto (KISS; un pattern applicato dove non serve è *overengineering*).

## 3. Alternative valutate

| Opzione | Descrizione | Verdetto |
|---|---|---|
| **A. Tenere il Singleton canonico delle slide** (lazy, `synchronized`, `protected`) | Nessuna modifica | ❌ Scartata: i tre difetti del punto 2 restano, e all'orale la domanda "a cosa serve, se l'enum crea già un'istanza sola?" non ha una risposta convincente. |
| **B. Singleton eager con costruttore `private`** (`private static final INSTANCE = new ...`) | Corregge il problema dell'unicità e toglie `synchronized` | ❌ Scartata: è implementato meglio, ma resta ridondante con l'enum. |
| **C. Factory come `enum` con una costante `INSTANCE`** (Singleton di *Effective Java*) | Unicità garantita dal linguaggio | ❌ Scartata: stessa ridondanza, con in più una sintassi meno immediata da leggere. |
| **D. Togliere il Singleton e creare le factory nell'enum** | `new StandardMazzoFactory()` nelle costanti di `ModalitaDiGioco` | ✅ **Scelta**: codice più semplice, stesse garanzie, nessuno stato globale. |

## 4. Risposte pronte per l'esame

**"Perché le factory non sono Singleton?"**
> Le abbiamo valutate come Singleton, sul modello di `ServicesFactory` di Larman. Lì il Singleton serve a dare visibilità globale a un'unica istanza. Da noi questa responsabilità ce l'ha già l'enum `ModalitaDiGioco`: ogni modalità contiene la sua factory, creata una sola volta dalla JVM e raggiungibile con `getMazzoFactory()`. La factory è senza stato, quindi il Singleton avrebbe solo ripetuto una garanzia già presente, aggiungendo uno stato globale. Lo abbiamo scartato di proposito.

**"Allora qualcuno può creare due `StandardMazzoFactory`?"**
> Sì, ed è innocuo: la factory non ha stato, quindi due istanze producono mazzi equivalenti. L'unicità serve quando un'istanza custodisce uno stato o una risorsa condivisa, e non è il nostro caso.

**"Un enum con costruttore e campi è corretto?"**
> Sì: in Java un enum è una classe con un insieme chiuso di istanze, create una volta sola. `ModalitaDiGioco` è una "tabella" modalità → (nome, factory del mazzo, opzioni obbligatorie): ogni modalità conosce i propri dati (Information Expert) e nessuno deve fare `switch` sulla modalità per trovare il mazzo.

## 5. Verifica

- `javac` su tutto `src/main/java`: compila senza errori.
- Nessun'altra classe chiamava `getInstance()`: l'unico punto da cambiare era `ModalitaDiGioco`.
