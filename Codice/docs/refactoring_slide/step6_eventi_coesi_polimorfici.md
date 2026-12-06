# Step 6 — Alta coesione degli eventi di dominio: `sealed interface EventoPartita`

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`../audit_architetturale.md`](../audit_architetturale.md) (`[M6]`) · **Step precedente:** [`step5_validazione_setup_unica.md`](step5_validazione_setup_unica.md) · **Step successivo:** [`step7_incapsulamento_contesto_effetti.md`](step7_incapsulamento_contesto_effetti.md)

Questo step risolve l'incongruenza di **Gravità MEDIA `[M6]`**: trasforma `EventoPartita` da un unico record generico a 7 campi (in cui 4–6 campi valgono `null` o `0` in ogni istanza) accompagnato dall'enum `TipoEvento` in una gerarchia chiusa e coesa basata su `sealed interface EventoPartita` e piccoli `record` dedicati, come peraltro già prefigurato dal commento originale in `EventoPartita.java` (righe 19–20).

---

## 1. Problema attuale e riferimenti alle dispense

### Cosa viola oggi il codice
`EventoPartita` è definito come:
```java
public record EventoPartita(TipoEvento tipo, String nomeGiocatore, int quantita,
                            OriginePesca origine, Colore colore, String altroGiocatore, Legend legend)
```
1. **Bassa coesione dei dati (*Low Data Cohesion*):** un evento `SENSO_INVERTITO` si porta dietro 6 campi inutilizzati (`null, 0, null, null, null, null`); `COLORE_SCELTO` ha `quantita = 0`, `origine = null`, `altroGiocatore = null`, `legend = null`; `quantita` cambia significato semantico a seconda di `tipo` (carte pescate, posizione in classifica per `GIOCATORE_TERMINATO`, carte scartate, carte rimesse nel mazzo).
2. **Type-code + `switch` procedurale su 21 casi:** `DescrittoreEventi.descrivi` fa `switch (evento.tipo())` e accede ai campi nullable fidandosi per convenzione che per quel `TipoEvento` il campo `evento.colore()` o `evento.legend()` non sia `null` (nessuna garanzia statica del compilatore contro `NullPointerException`).
3. **Modifiche sparse (*Shotgun Surgery*):** aggiungere un 22° evento costringe a toccare `TipoEvento.java`, `EventoPartita.java` e `DescrittoreEventi.java`.

### Fonti della docente violate
- **High Cohesion / Data Cohesion** (`17-Chap17-part2.pdf`): una classe/struttura dati ha alta coesione quando tutti i suoi attributi appartengono logicamente a ogni sua istanza e cooperano a una singola responsabilità ben definita.
- **Replace Conditional with Polymorphism & GRASP Polymorphism** (`19-Chap20.pdf`, `20-Chap23-24-25.pdf`): sostituire codici di tipo espliciti (`TipoEvento`) con tipi specifici dotati dei soli dati pertinenti.

---

## 2. Scelte progettuali e alternative valutate

### Scelta 6.A — Dove vive la formattazione testuale e come strutturare i tipi di evento

Attenzione a non violare **Model-View Separation** mentre si risolve `[M6]`!
Se mettessimo un metodo `String descrivi()` direttamente dentro i record di `EventoPartita` (nel package `unolegends.model`), riporteremmo la generazione delle frasi per l'utente dentro il Domain Layer, violando la regola fondamentale del progetto e di `14-Chap12-13-14.pdf`.

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **6.A1 `sealed interface EventoPartita` con `record` annidati + pattern matching esaustivo in `DescrittoreEventi`** | `EventoPartita` diventa una `public sealed interface` contenente 21 `record` annidati di 1 riga ciascuno (ognuno con i **soli** campi che gli servono, mai `null`), mantenendo le comodissime factory statiche (`EventoPartita.coloreScelto(...)`) così **nessuna chiamata in `Partita` o negli effetti cambia!** `TipoEvento.java` viene eliminato; `DescrittoreEventi` fa `switch (evento)` con pattern matching esaustivo sui record | Zero campi `null`; ogni campo ha il suo vero nome (`posizione` invece di `quantita`, `congelato` invece di `altroGiocatore`); il compilatore garantisce l'assenza di `NullPointerException` e l'esaustività; un solo file nel model senza creare 21 file `.java` minuscoli; il testo resta nel controller (`Pure Fabrication`) | Richiede pattern matching for `switch` (standard da Java 21 LTS; vedi nota sotto se si compila con JDK 17) | ✅ **Scelta** |
| 6.A2 Metodo polimorfico `descrivi()` dentro `EventoPartita` | Ogni record implementa `String descrivi()` nel model | Elimina `DescrittoreEventi` | **Viola Model-View Separation**: il model tornerebbe a produrre frasi in italiano per l'utente | ❌ Scartata |
| 6.A3 21 file `.java` top-level separati | Un file per ogni record di evento | Nessun annidamento | Gonfia il package di 21 file da 5 righe ciascuno rendendo meno leggibile il dominio | ❌ Scartata |

> **Nota di compatibilità JDK:** se il JDK installato è **Java 21+** (attuale LTS), `switch (evento) { case EventoPartita.ColoreScelto e -> ... }` è standard ed esaustivo senza `default`. Se invece compilate con **JDK 17**, in `EventoPartita` si può aggiungere un'interfaccia Visitor minimale tipizzata (`<R> R accetta(Visitatore<R> v)`) implementata in una riga da ciascun record e da `DescrittoreEventi`: stesso identico controllo statico di esaustività del compilatore anche su Java 17! Al momento dell'implementazione dello Step 6 useremo la sintassi esatta supportata dal vostro `javac`.

---

## 3. Dettaglio delle modifiche file per file

### 3.1 `unolegends.model.EventoPartita` (da `record` a `sealed interface`)

Ogni evento possiede **esclusivamente** i propri attributi con nomi parlanti e non accetta `null`:

```java
public sealed interface EventoPartita {

    record PescaVolontaria(String nomeGiocatore, int cartePescate) implements EventoPartita {}
    record PescaForzata(String nomeGiocatore, int cartePescate, OriginePesca origine) implements EventoPartita {}
    record TurnoSaltato(String nomeGiocatore) implements EventoPartita {}
    record SensoInvertito() implements EventoPartita {}
    record ColoreScelto(String nomeGiocatore, Colore colore) implements EventoPartita {}
    record UnoDichiarato(String nomeGiocatore) implements EventoPartita {}
    record GiocatoreTerminato(String nomeGiocatore, int posizione) implements EventoPartita {}
    record GiocatoreEliminato(String nomeGiocatore) implements EventoPartita {}
    record ManiScambiate(String nomeGiocatore, String altroGiocatore) implements EventoPartita {}
    record ManiPassate(String nomeGiocatore) implements EventoPartita {}
    record CarteScartate(String nomeGiocatore, int carteScartate, Colore colore) implements EventoPartita {}
    record TurnoExtra(String nomeGiocatore) implements EventoPartita {}
    record AccumuloAumentato(int totaleCarte) implements EventoPartita {}
    record PenalitaAccettata(String nomeGiocatore) implements EventoPartita {}
    record AbilitaUsata(String nomeGiocatore, Legend legend) implements EventoPartita {}
    record PescaRidotta(String nomeGiocatore, Legend legend, int carteEvitate) implements EventoPartita {}
    record BloccoEvitato(String nomeGiocatore, Legend legend) implements EventoPartita {}
    record GiocatoreCongelato(String nomeGiocatore, String bersaglioCongelato) implements EventoPartita {}
    record TurnoCongelato(String nomeGiocatore) implements EventoPartita {}
    record CarteRegalate(String nomeGiocatore, String destinatario, int carteRegalate) implements EventoPartita {}
    record CartaScelta(String nomeGiocatore, int carteRimesseNelMazzo) implements EventoPartita {}

    // Metodi factory statici invariati (es. pescaVolontaria, pescaForzata, coloreScelto, ...)
}
```
*(Notare anche la pulizia su `PenalitaAccettata`: prima riceveva un parametro `int totale` che `DescrittoreEventi` non leggeva mai!)*

### 3.2 Rimozione di `unolegends.model.TipoEvento`
- Eliminare completamente il file `src/main/java/unolegends/model/TipoEvento.java`.

### 3.3 `unolegends.controller.DescrittoreEventi`
- Sostituire `switch (evento.tipo())` con il matching tipizzato sui 21 record di `EventoPartita`: ogni ramo legge soltanto i campi garantiti presenti su quel tipo specifico (`e.posizione()`, `e.colore()`, `e.bersaglioCongelato()`, `e.legend()`).

### 3.4 Controllo hook GUI (`unolegends.ui.gui`)
- `UnoLegendsGui` e `PannelloTavolo` non conoscono `EventoPartita` né `TipoEvento`: leggono solo `List<String>` da `controller.prelevaMessaggi()` per popolare il pannello laterale `CRONACA`, le pillole animate `Avviso` (`disegnaAvvisi`) e il riepilogo della schermata di copertura hotseat (`notizieDalCambio`).
- `DescrittoreEventi` deve continuare a generare esattamente le stesse frasi in italiano, quindi la GUI non richiede alcuna modifica di codice e visualizza cronaca e avvisi in modo identico.

---

## 4. Verifica prima del commit

1. **Controllo assenza `TipoEvento`:** verificare che `TipoEvento.java` sia stato rimosso e non esistano più `null` passati ai costruttori di `EventoPartita`.
2. **Compilazione pulita:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   ```
3. **Smoke test CLI:** giocare una partita con Legend e No Mercy verificando in console che i messaggi di cronaca stampati da `controller.prelevaMessaggi()` siano identici al carattere rispetto a prima.
4. **Smoke test GUI (`UnoLegendsGui`):** avviare `java -cp out unolegends.ui.gui.UnoLegendsGui`, giocare alcuni turni con carte speciali/Legend e verificare che il pannello `CRONACA`, gli avvisi in sovrimpressione e la schermata `"Nel frattempo:"` (con copertura attiva) mostrino tutte le frasi degli eventi correttamente.
5. **Messaggio di commit suggerito:**
   `refactor: sostituisci TipoEvento e record unico con sealed interface EventoPartita`
