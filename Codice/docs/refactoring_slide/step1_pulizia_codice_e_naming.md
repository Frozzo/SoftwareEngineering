# Step 1 — Pulizia del codice morto e uniformazione delle Naming Convention

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`../audit_architetturale.md`](../audit_architetturale.md) (`[B1]`, `[B2]`) · **Step successivo:** [`step2_separazione_ansi_model_view.md`](step2_separazione_ansi_model_view.md)

Questo primo step prepara la base di codice per tutti i refactoring successivi senza alterare alcuna regola di business: elimina metodi, costanti enum, overload e commenti obsoleti non più referenziati (`[B1]`) e uniforma i nomi delle classi e interfacce degli effetti che ancora usavano `snake_case` o capitalizzazione incoerente (`[B2]`).

---

## 1. Riferimenti alle dispense del corso

- **`19-Chap20.pdf` (*Refactoring and Clean Code*):** il codice deve restare compatto, leggibile e privo di elementi obsoleti, rami irraggiungibili, commenti fuorvianti o overload lasciati da iterazioni passate.
- **`19-Chap20.pdf`, `20-Chap23-24-25.pdf`, `24-Chap26.pdf` (*Java Naming Conventions*):**
  - tutte le classi e le interfacce Java seguono rigorosamente `PascalCase` senza underscore (`UpperCamelCase`);
  - nel progetto le interfacce di strategia/estensione usano il prefisso `I` seguito da lettera maiuscola (`IPassiva`, `IStrategiaPesca`, ecc.), da cui `Ieffetto` $\rightarrow$ `IEffetto`.

---

## 2. Scelte progettuali e alternative valutate

### Scelta 1.A — Convenzione di naming delle classi concrete di strategia/effetto (`[B2]`)

Nelle dispense (`20-Chap23-24-25.pdf`, `24-Chap26.pdf`) le classi concrete portano spesso il nome della superclasse/pattern come **suffisso** (`PercentDiscountPricingStrategy`, `GoSquare`), mentre l'intero progetto UnoLegends usa fin dallo Step 1 la convenzione a **prefisso italiano** (`Effetto*`, `Strategia*`, `Passiva*`).

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **1.A1 Uniformare a `PascalCase` mantenendo il prefisso italiano** | Rinominare `Ieffetto` $\rightarrow$ `IEffetto` e i 5 `Effetto_*` in `EffettoNullo`, `EffettoBloccaTurno`, `EffettoCambiaColore`, `EffettoCambioGiro`, `EffettoPescataCarte` | Coerenza totale al 100% tra tutte le 18 classi di `model.effetti`, le 7 `Passiva*` e le 11 `Strategia*`; diff contenuto e leggibile in italiano | Mantiene il prefisso (`Effetto*`) invece del suffisso inglese (`*Effect`) | ✅ **Scelta** |
| 1.A2 Rinominare tutte le 36 classi di effetti, passive e strategie a suffisso | Es. `NulloEffetto`, `SingolaStrategiaPesca`, `RocciaPassiva` | Aderenza letterale all'ordine lessicale inglese delle slide | In italiano suona innaturale ("RocciaPassiva", "ValoreCrescenteStrategiaAccumulo") e stravolge metà repository senza beneficio architetturale | ❌ Scartata |

> **Nota per l'orale:** in lingua inglese l'aggettivo precede il sostantivo (*PercentDiscount Strategy*), mentre in italiano il sostantivo precede la specificazione (*Strategia PescaSingola*, *Effetto ScambiaMano*). L'importante è la **coerenza uniforme in `PascalCase`** in tutto il progetto, che questo step ristabilisce eliminando gli ultimi 6 nomi disallineati della prima iterazione.

### Scelta 1.B — Quali overload di comodità rimuovere (`[B1]`)

| Elemento | Chiamato in `src/main/java`? | Azione | Motivazione |
|---|---|---|---|
| `Giocatore.estraiCarta(int)` | No (sostituito da `getCartaInPosizione` + `rimuoviCarta`) | **Rimuovere** | Metodo orfano dallo Step 2 |
| `OriginePesca.VOLONTARIA` + `case VOLONTARIA` in `DescrittoreEventi` | No (`pescaVolontaria` ha un evento dedicato, non usa `OriginePesca`) | **Rimuovere** | Tiene in vita un ramo morto nello `switch` di `DescrittoreEventi` |
| `OrdineDiGioco.getGiocatori()` | No (`Partita` possiede già la lista immutabile `giocatori`) | **Rimuovere** | Getter package-private mai invocato |
| `ConfigurazionePartita.haOpzione(...)` e `numeroGiocatori()` | No | **Rimuovere** | Metodi mai usati da `PartitaFactory` né dal controller |
| Costruttore e `verifica(...)` a 3 argomenti in `ConfigurazionePartita` | No | **Rimuovere** | Dallo Step 6 il controller passa sempre 4 argomenti (`List.of()` senza Legend) |
| `verificaImpostazioni(...)` e `avviaPartita(...)` a 3 argomenti in `ImpostazioniPartita` | No (né da CLI né da GUI) | **Rimuovere** | Residui dello Step 3 pre-Legend |
| `RegoleDiGioco.standard()` (senza argomenti) | No | **Rimuovere** | Basta `standard(Set.of())` |
| `PartitaFactory.creaPartita(MazzoFactory, List<String>, RegoleDiGioco)` (3 argomenti) | No in `src/main/java` | **Rimuovere** | Chi scrive un programma di prova esterno può passare `List.of()` al metodo a 4 argomenti |
| `MazzoFactory`: `public abstract interface`, `public abstract Mazzo creaMazzo()`, commento `//@deprecated` | Modificatori ridondanti e `@deprecated` autoreferenziale errato | **Ripulire** | In un'`interface` Java metodi e tipo sono implicitamente `public abstract` |

---

## 3. Dettaglio delle modifiche file per file

### 3.1 Pulizia codice morto (`[B1]`)

1. **`unolegends.model.Giocatore`**
   - Eliminare il metodo `public Carta estraiCarta(int indice)` (righe 107–112).
2. **`unolegends.model.OriginePesca` e `unolegends.controller.DescrittoreEventi`**
   - In `OriginePesca`: rimuovere la costante `VOLONTARIA` e aggiornare il Javadoc di classe (che descrive solo le origini di **pesca forzata**).
   - In `DescrittoreEventi.descriviOrigine(OriginePesca)`: rimuovere `case VOLONTARIA -> "";`. Lo `switch` resta esaustivo sulle 8 cause reali di pesca forzata.
3. **`unolegends.model.OrdineDiGioco`**
   - Eliminare il getter inutilizzato `List<Giocatore> getGiocatori()`.
4. **`unolegends.model.ConfigurazionePartita`**
   - Rimuovere il costruttore secondario a 3 parametri `(ModalitaDiGioco, List<String>, Set<OpzionePartita>)`.
   - Rimuovere `verifica(ModalitaDiGioco, List<String>, Set<OpzionePartita>)` a 3 parametri.
   - Rimuovere `haOpzione(OpzionePartita)` e `numeroGiocatori()`.
5. **`unolegends.controller.ImpostazioniPartita`**
   - Rimuovere gli overload a 3 parametri `verificaImpostazioni(String, Set<String>, List<String>)` e `avviaPartita(String, Set<String>, List<String>)`, lasciando un'unica firma a 4 parametri per ciascuna operazione.
6. **`unolegends.model.PartitaFactory` e `unolegends.model.RegoleDiGioco`**
   - Rimuovere `PartitaFactory.creaPartita(MazzoFactory, List<String>, RegoleDiGioco)` a 3 parametri (resta quello completo a 4 parametri).
   - Rimuovere `RegoleDiGioco.standard()` senza parametri.
7. **`unolegends.model.MazzoFactory`**
   - Sostituire `public abstract interface MazzoFactory` con `public interface MazzoFactory`.
   - Sostituire `public abstract Mazzo creaMazzo();` con `Mazzo creaMazzo();` e rimuovere la riga `//@deprecated Usare {@link #creaMazzo()}...`.

### 3.2 Rinominazioni `PascalCase` nel sottopackage `unolegends.model.effetti` (`[B2]`)

| Vecchio file / tipo | Nuovo file / tipo | Classi chiamanti da aggiornare (`import` e riferimenti) |
|---|---|---|
| `Ieffetto.java` | `IEffetto.java` | Tutte le classi in `unolegends.model.effetti`, `Carta`, `AzioneInAttesa`, `Partita`, `PartitaFactory`, `AbilitaAttiva`, `Legend` |
| `Effetto_Nullo.java` | `EffettoNullo.java` | `Carta` |
| `Effetto_Blocca_Turno.java` | `EffettoBloccaTurno.java` | `StandardMazzoFactory`, `NoMercyMazzoFactory` |
| `Effetto_Cambia_colore.java` | `EffettoCambiaColore.java` | `StandardMazzoFactory`, `NoMercyMazzoFactory` |
| `Effetto_cambio_giro.java` | `EffettoCambioGiro.java` | `StandardMazzoFactory`, `NoMercyMazzoFactory` |
| `Effetto_pescata_carte.java` | `EffettoPescataCarte.java` | `StandardMazzoFactory`, `NoMercyMazzoFactory` |

### 3.3 Controllo hook GUI (`unolegends.ui.gui`)

Nessun file GUI va modificato in questo step, ma prima del commit verificare i punti di aggancio:
- `PannelloSetup` chiama già `ImpostazioniPartita.verificaImpostazioni` (righe 284–285) e `ImpostazioniPartita.avviaPartita` (righe 295–296) nella versione completa a **4 parametri** (con `legendScelti()`): l'eliminazione degli overload a 3 parametri non rompe nulla.
- Nessuna classe di `unolegends.ui.gui` importa tipi di `unolegends.model.*`, né usa `estraiCarta`, `OriginePesca.VOLONTARIA` o gli altri membri rimossi.

---

## 4. Verifica prima del commit

1. **Controllo assenza vecchi nomi:** verificare che nessuna classe contenga più `Ieffetto` o `Effetto_` tramite ricerca testuale su `src/main/java`.
2. **Compilazione pulita:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   ```
3. **Smoke test CLI:** avviare `java -cp out unolegends.ui.UnoLegendsCli`, configurare una partita Standard e una No Mercy con Legend e giocare alcuni turni verificando pesca, +2, cambio colore e abilità.
4. **Smoke test GUI:** avviare `java -cp out unolegends.ui.gui.UnoLegendsGui` e verificare che `PannelloSetup` e `PannelloTavolo` si aprano, avviino la partita e mostrino carte e cronaca senza errori.
5. **Messaggio di commit suggerito:**
   `refactor: rimuovi codice morto e uniforma naming effetti in PascalCase`
