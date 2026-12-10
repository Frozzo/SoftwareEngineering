# Step 7 — Incapsulamento di `Partita` tramite `ContestoEffetto` *(⏭️ Saltato per scelta progettuale)*

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`audit_architetturale.md`](audit_architetturale.md) (`[B3]`) · **Riferimento storico:** [`../refactoring/refactoring_package.md`](../refactoring/refactoring_package.md) (*Alternativa A vs B*) · **Step precedente:** [`step6_eventi_coesi_polimorfici.md`](step6_eventi_coesi_polimorfici.md) · **Step successivo:** [`step8_uml_documentazione_e_note_esame.md`](step8_uml_documentazione_e_note_esame.md)

> [!NOTE]
> **Decisione presa prima di procedere con lo Step 8:** questo step è stato **intenzionalmente saltato** per evitare di introdurre una nuova interfaccia (`ContestoEffetto`) e una classe interna di adattamento (`VistaContestoEffetto`) in `Partita` che si limiterebbero a delegare metodi già eseguiti da `Partita` stessa, evitando complessità strutturale ritenuta superflua per la dimensione del progetto. Resta quindi confermata l'**Alternativa A** già documentata in [`../refactoring/refactoring_package.md`](../refactoring/refactoring_package.md): gli effetti restano nel sottopackage `unolegends.model.effetti` e la separazione di chiamata verso i mutatori di `Partita` è mantenuta per convenzione architetturale (`controller` invoca solo le operazioni di sistema e le query). Il piano tecnico sottostante resta conservato come riferimento nel caso si decidesse di applicarlo in un'iterazione futura.

---

## 1. Problema attuale e riferimenti alle dispense

### Cosa viola oggi il codice
Quando gli effetti sono stati estratti in `unolegends.model.effetti`, per superare il confine di package Java sono stati dichiarati `public` su `Partita` una decina di mutatori interni di stato:
- `applicaColoreScelto(Colore)`
- `segnalaSaltoTurno()`
- `bloccaProssimo()`
- `cambioGiro()`
- `concediTurnoExtra()`
- `scartaSottoLaCima(List<Carta>)`
- `applicaPenalitaPesca(int, OriginePesca)`
- `applicaPescaForzata(Giocatore, int, OriginePesca)`
- `applicaPescaFinoA(Giocatore, Predicate<Carta>, OriginePesca)`
- `rimettiInFondoAlMazzo(Carta)`
- `registraEvento(EventoPartita)`

Di conseguenza `UnoLegendsGame`, `ConvertitoreStato` o qualunque altra classe esterna che abbia un riferimento a `Partita` vede nell'interfaccia pubblica di `Partita` sia le **operazioni di sistema lecite** (`giocaCarta`, `pescaCarta`, `passaTurno`, `accettaPenalita`, `usaAbilita`, `rispondiInput`, `completaDichiarazioneUno`), sia i **meccanismi interni degli effetti**, potendo alterare lo stato del turno aggirando i controlli di `FaseTurno`.

### Fonti della docente violate
- **Encapsulation & Information Hiding** (`10-OOP vs Procedural programming.pdf`, `16-Chap16.pdf`, `18-Chap18-19.pdf`): restringere la visibilità dei metodi che alterano gli invarianti interni di un oggetto; esporre ai client solo le operazioni di contratto previste dal loro ruolo.
- **Program to an Interface & Low Coupling** (`22-DesignPatterns.pdf`, `17-Chap17-part2.pdf`): gli effetti non hanno bisogno dell'intera classe `Partita` (né di `giocaCarta`, `passaTurno`, `iniziaGioco`, `completaDichiarazioneUno`), ma solo del ristretto contratto di operazioni messe a disposizione agli effetti.

---

## 2. Scelte progettuali e alternative valutate

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **7.A Interfaccia `ContestoEffetto` implementata da una vista privata dentro `Partita`** (*Alternativa B di `refactoring_package.md`*) | Creare `public interface ContestoEffetto` (in `unolegends.model` o `unolegends.model.effetti`); `IEffetto` riceve `ContestoEffetto` anziché `Partita`; `Partita` possiede un campo `private final ContestoEffetto contestoEffetto` (istanza di classe interna privata) che delega ai metodi ora tornati **`private` o package-private** su `Partita` | **Garanzia statica del compilatore:** su `Partita` restano `public` *solo* le operazioni di sistema e le query per il controller/strategie; a loro volta gli effetti su `ContestoEffetto` non possono chiamare per sbaglio `giocaCarta()`, `chiudiTurno()` o `iniziaGioco()`! Mantiene intatta la divisione in sottopackage | Aggiorna il tipo del parametro da `Partita` a `ContestoEffetto` in `IEffetto` e nelle 18 classi di `model.effetti` (modifica meccanica e sicura) | ✅ **Scelta** |
| 7.B Riportare tutti i 18 effetti dentro `unolegends.model` con metodi package-private | Eliminare `unolegends.model.effetti` | Nessuna interfaccia nuova | Riporta `unolegends.model` a oltre 45 classi annullando la modularizzazione fatta in `refactoring_package.md` | ❌ Scartata |

---

## 3. Contratto esatto di `ContestoEffetto` e visibilità risultante in `Partita`

### 3.1 Nuova interfaccia `unolegends.model.effetti.ContestoEffetto` (o `unolegends.model.ContestoEffetto`)

Collocandola direttamente in `unolegends.model` (o in `unolegends.model.effetti`), contiene esclusivamente i 14 metodi effettivamente usati dalle classi `Effetto*`:

```java
public interface ContestoEffetto {
    // Query di contesto necessarie agli effetti
    Giocatore getGiocatoreAttivo();
    List<Giocatore> getBersagliSelezionabili();
    List<Giocatore> getGiocatoriPartecipantiNelSensoDiGioco();

    // Mutatori legittimi invocabili dagli effetti
    void applicaColoreScelto(Colore coloreScelto);
    void segnalaSaltoTurno();
    void bloccaProssimo();
    void cambioGiro();
    void concediTurnoExtra();
    void scartaSottoLaCima(List<Carta> carte);
    void applicaPenalitaPesca(int numeroCarte, OriginePesca origine);
    List<Carta> applicaPescaForzata(Giocatore bersaglio, int numeroCarte, OriginePesca origine);
    List<Carta> applicaPescaFinoA(Giocatore bersaglio, Predicate<Carta> condizioneDiArresto, OriginePesca origine);
    void rimettiInFondoAlMazzo(Carta carta);
    void registraEvento(EventoPartita evento);
}
```

### 3.2 Riduzione della superficie `public` di `Partita`

Grazie a `ContestoEffetto`, in `Partita.java` tutti i seguenti metodi perdono il modificatore `public` e tornano **`private`** (o **package-private** se usati da `StrategiaPenalitaMancatoUno` — nota: `StrategiaPenalitaMancatoUno` chiama `applicaPescaForzata`: se `applicaPescaForzata` serve a `model.rules.impl`, può ricevere `ContestoEffetto` o restare l'unico metodo controllato, oppure `IStrategiaPenalitaUno.applica` riceve `ContestoEffetto`! Ancora più pulito: passando `ContestoEffetto` o delegando a `Partita.applicaPenalitaMancatoUno`, **nemmeno `applicaPescaForzata` resta `public` su `Partita`**!):

| Metodo in `Partita` | Visibilità prima | Visibilità dopo Step 7 |
|---|---|---|
| `applicaColoreScelto`, `segnalaSaltoTurno`, `bloccaProssimo`, `cambioGiro`, `concediTurnoExtra`, `scartaSottoLaCima`, `applicaPenalitaPesca`, `applicaPescaFinoA`, `rimettiInFondoAlMazzo`, `registraEvento`, `getGiocatoriPartecipantiNelSensoDiGioco` | `public` | **`private`** |
| `applicaPescaForzata` | `public` | **`private`** (aggiornando `IStrategiaPenalitaUno` a ricevere `ContestoEffetto`, oppure package-private) |
| Operazioni di sistema (`iniziaGioco`, `giocaCarta`, `pescaCarta`, `passaTurno`, `completaDichiarazioneUno`, `accettaPenalita`, `usaAbilita`, `rispondiInput`) | `public` | **`public`** (contratto verso il Controller) |
| Query di stato per `ConvertitoreStato` e `IStrategia*` (`getFase`, `getGiocatoreAttivo`, `getColoreAttuale`, `prelevaEventi`, `pescaSingola`, `pescaFinoA`, ecc.) | `public` | **`public`** |

### 3.3 Aggiornamento di `IEffetto` e delle implementazioni in `unolegends.model.effetti`
- In `IEffetto`: sostituire il parametro `Partita partita` con `ContestoEffetto contesto` in `attivaEffetto`, `attivaEffetto(ContestoEffetto, String)`, `getRichiestaInput`, `validaRispostaInput`, `richiedeInput`, `isAttivabile`.
- Nelle 18 classi di `unolegends.model.effetti`: sostituire `import unolegends.model.Partita;` con `ContestoEffetto` (nessuna logica interna cambia: tutti i metodi chiamati sono già in `ContestoEffetto`).
- In `Partita`: passare `contestoEffetto` (anziché `this`) nelle 6 chiamate verso `effetto.*`.

### 3.4 Controllo hook GUI (`unolegends.ui.gui`)
- `PannelloTavolo` interagisce esclusivamente con `UnoLegendsGame` e `StatoPartitaDto` (mai con `Partita`, `IEffetto` o `ContestoEffetto`), quindi non richiede alcuna modifica.
- Tutti i comandi lanciati dalla GUI (`giocaCarta`, `pescaCarta`, `passaTurno`, `accettaPenalita`, `usaAbilita`, `rispondiInput`, `completaDichiarazioneUno`) continuano a funzionare in modo trasparente.

---

## 4. Verifica prima del commit

1. **Verifica di incapsulamento:** controllare che nessun file in `unolegends.model.effetti` importi più `Partita` e che in `Partita.java` nessun mutatore di effetto sia `public`.
2. **Compilazione pulita:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   ```
3. **Test completo (simulazione partite + CLI):** eseguire simulazioni automatiche e una partita CLI verificando tutte le carte azione, No Mercy (`0`, `7`, `Scarta tutto`, `Salta tutti`, `Roulette`) e le 6 abilità attive dei Legend.
4. **Smoke test GUI (`UnoLegendsGui`):** avviare `java -cp out unolegends.ui.gui.UnoLegendsGui` e verificare almeno un effetto con scelta bersaglio/colore (es. `+4`, `7`, oppure un'abilità attiva Legend) e la chiusura della partita con il podio finale e i coriandoli.
5. **Messaggio di commit suggerito:**
   `refactor: introduci ContestoEffetto e restringi visibilita mutatori interni di Partita`
