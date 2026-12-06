# Step 4 — Deduplicazione di fasi e pesca, `verificaEliminazioni` nella Doppia Pesca e coesione delle Passive

**Roadmap:** [`ROADMAP_SLIDE.md`](ROADMAP_SLIDE.md) · **Audit:** [`../audit_architetturale.md`](../audit_architetturale.md) (`[M1]`, `[M2]`, `[M3]`, `[M5]`) · **Step precedente:** [`step3_package_dominio_e_factory.md`](step3_package_dominio_e_factory.md) · **Step successivo:** [`step5_validazione_setup_unica.md`](step5_validazione_setup_unica.md)

Questo step raggruppa le quattro incongruenze di **Gravità MEDIA** che riguardano la meccanica del turno nel dominio (`Partita`, `FaseTurno`, `StrategiaPescaFinoAGiocabile`, `IPassiva`, `ConvertitoreStato`):
- **`[M1]`** regola sulle fasi che ammettono `giocaCarta` duplicata tra `Partita` e `ConvertitoreStato`, più mancato riuso di `isCartaGiocabile` e `getGiocatoreAttivo()`;
- **`[M2]`** ciclo `while (true)` di pesca condizionata duplicato tra `Partita.applicaPescaFinoA` e `StrategiaPescaFinoAGiocabile.pesca`;
- **`[M3]`** omissione di `verificaEliminazioni()` nel flusso di pesca con scelta (`pescaConScelta`, passiva dell'Acrobata);
- **`[M5]`** doppio calcolo consecutivo di `regole.calcolaCartePescaForzata(...)` e accoppiamento implicito tra sconto numerico di carte (`carte == 0`) e immunità al salto del turno.

---

## 1. Riferimenti alle dispense del corso

- **Information Expert & Duplicated Code** (`17-Chap17.pdf`, `17-Chap17-part2.pdf`): *"assign the responsibility causing duplicated code to a single element and remove the duplications"*. Se una condizione dipende solo da `FaseTurno`, l'esperto dell'informazione è `FaseTurno` stesso.
- **Evitare l'estrazione di figli da aggregati** (`24-Chap26.pdf`): non scrivere `partita.getGiocatori().get(partita.getIndiceGiocatoreAttivo())` quando l'aggregato `Partita` espone già `partita.getGiocatoreAttivo()`.
- **Extract Method** (`19-Chap20.pdf`): fattorizzare i cicli identici in un unico metodo riutilizzabile.
- **Protected Variations & Contratti delle operazioni** (`18-Chap18-19.pdf`, `20-Chap23-24-25.pdf`): ogni percorso di pesca deve garantire la postcondizione della *Mercy rule* (`verificaEliminazioni()`), anche quando si combinano liberamente strategie di pesca e strategie di sconfitta.
- **High Cohesion & Polymorphism** (`17-Chap17-part2.pdf`, `20-Chap23-24-25.pdf`): non mescolare in un unico valore di ritorno (`int == 0`) due concetti di dominio distinti (*quante carte pescare* vs *se la penalità e il relativo salto del turno sono annullati*).

---

## 2. Analisi e soluzione per ciascun punto

### 2.1 `[M1]` — `FaseTurno.consenteGiocata()` e riuso dei metodi di `Partita`

Oggi l'espressione booleana:
```java
fase == FaseTurno.NORMALE || fase == FaseTurno.POST_PESCA || fase == FaseTurno.RISPOSTA_STACKING
```
è scritta due volte: in `Partita.giocaCarta` (negata) e in `ConvertitoreStato.convertiMano`. Se si aggiungesse una fase nuova, dimenticarla in `ConvertitoreStato` disallineerebbe l'indicatore `giocabile` del DTO dal comportamento reale di `Partita`.

**Modifiche:**
1. **`unolegends.model.FaseTurno`:** aggiungere il metodo *Information Expert*:
   ```java
   /** true se in questa fase il giocatore di turno può giocare una carta dalla mano. */
   public boolean consenteGiocata() {
       return this == NORMALE || this == POST_PESCA || this == RISPOSTA_STACKING;
   }
   ```
2. **`unolegends.model.Partita.giocaCarta(int)`:**
   - sostituire il controllo sulle 3 fasi con `if (!fase.consenteGiocata()) { return false; }`;
   - sostituire `if (!regole.isGiocabile(giocatoreAttivo, cartaSelezionata, pilaDegliScarti.getCartaInCima(), this))` con il metodo già esistente `if (!isCartaGiocabile(giocatoreAttivo, cartaSelezionata))`.
3. **`unolegends.controller.ConvertitoreStato`:**
   - in `convertiMano()`: usare `boolean siPuoGiocare = partita.getFase().consenteGiocata();` e `Giocatore attivo = partita.getGiocatoreAttivo();`;
   - in `abilitaDisponibile()`: sostituire `partita.getGiocatori().get(partita.getIndiceGiocatoreAttivo()).getLegend().getNomeAbilita()` con `partita.getGiocatoreAttivo().getLegend().getNomeAbilita()` (e valutare se `Partita.getIndiceGiocatoreAttivo()` resta usato altrove: se non lo chiama più nessuno, rimuoverlo!).

---

### 2.2 `[M2]` — Fattorizzazione del ciclo di pesca condizionata `pescaFinoA`

Oggi `Partita.applicaPescaFinoA` (usato da `EffettoRoulette`) e `StrategiaPescaFinoAGiocabile.pesca` (usato dalla pesca volontaria No Mercy) contengono esattamente le stesse 12 righe `while (true)` con `pescaSingola`, controllo `carta == null`, aggiunta alla lista e uscita su `condizione || partita.isDaEliminare(giocatore)`. Differiscono solo perché `applicaPescaFinoA` registra a fine ciclo `EventoPartita.pescaForzata(...)` mentre la pesca volontaria registra `EventoPartita.pescaVolontaria(...)` in `Partita.pescaCarta()`.

**Modifiche:**
1. **`unolegends.model.Partita`:** estrarre il metodo puro di meccanica:
   ```java
   /**
    * Pesca carte una alla volta finché la condizione di arresto diventa vera,
    * il giocatore raggiunge la soglia di eliminazione o le carte finiscono.
    * Non registra eventi: il chiamante registra l'evento appropriato (volontaria o forzata).
    */
   public List<Carta> pescaFinoA(Giocatore giocatore, Predicate<Carta> condizioneDiArresto) {
       List<Carta> cartePescate = new ArrayList<>();
       while (true) {
           Carta carta = pescaSingola(giocatore);
           if (carta == null) {
               break;
           }
           cartePescate.add(carta);
           if (condizioneDiArresto.test(carta) || isDaEliminare(giocatore)) {
               break;
           }
       }
       return cartePescate;
   }
   ```
2. **`Partita.applicaPescaFinoA`:** diventa di 3 righe:
   ```java
   public List<Carta> applicaPescaFinoA(Giocatore bersaglio, Predicate<Carta> condizioneDiArresto,
                                        OriginePesca origine) {
       List<Carta> cartePescate = pescaFinoA(bersaglio, condizioneDiArresto);
       registraEvento(EventoPartita.pescaForzata(bersaglio, cartePescate.size(), origine));
       return cartePescate;
   }
   ```
3. **`unolegends.model.rules.impl.StrategiaPescaFinoAGiocabile.pesca`:** diventa un'unica riga espressiva:
   ```java
   @Override
   public List<Carta> pesca(Giocatore giocatore, Partita partita) {
       return partita.pescaFinoA(giocatore, carta -> partita.isCartaGiocabile(giocatore, carta));
   }
   ```

---

### 2.3 `[M3]` — `verificaEliminazioni()` in `Partita.pescaConScelta`

In `Partita.pescaCarta()`, il ramo standard esegue `verificaEliminazioni()` e, se `!giocatore.isInGioco()`, chiude il turno. Il ramo `pescaConScelta` (passiva Doppia Pesca dell'Acrobata) invece non chiama mai `verificaEliminazioni()`:
- se il mazzo aveva solo 0 o 1 carta (`cartePescate.size() < 2`), il giocatore tiene quella carta e potrebbe aver raggiunto una soglia di sconfitta configurata;
- se pesca 2 carte, durante l'attesa ne ha temporaneamente `N + 2` in mano, ma la regola di gioco prevede che una venga subito rimessa in fondo al mazzo: il controllo di eliminazione va quindi eseguito **al termine della scelta** (dopo aver rimesso nel mazzo la carta scartata, quando la mano effettiva è `N + 1`), esattamente come nel ramo `< 2`.

**Modifiche in `Partita.pescaConScelta`:**
- Estrarre un piccolo helper privato `concludiPescaVolontaria(Giocatore giocatore, Carta ultimaPescata)` usato **sia** da `pescaCarta()` normale **sia** dai due punti di uscita di `pescaConScelta`:
  ```java
  private void concludiPescaVolontaria(Giocatore giocatore, Carta ultimaPescata) {
      verificaEliminazioni();
      if (fase == FaseTurno.TERMINATA) {
          return;
      }
      if (!giocatore.isInGioco()) {
          chiudiTurno();
          return;
      }
      cartaAppenaPescata = ultimaPescata;
      fase = FaseTurno.POST_PESCA;
  }
  ```
  Questo elimina anche la duplicazione della coda di `pescaCarta()` e garantisce che `fase == TERMINATA` (es. penultimo giocatore eliminato) non venga mai sovrascritta da `POST_PESCA`!

---

### 2.4 `[M5]` — Calcolo singolo delle passive di pesca e distinzione tra Immunità e Sconto

#### Problema attuale
1. Sia in `accettaPenalita()` sia in `applicaPenalitaPesca(...)`, `Partita` chiama prima `isPenalitaAnnullata(...)` — che invoca `regole.calcolaCartePescaForzata(...)` — e nella riga immediatamente successiva chiama `applicaPescaForzata(...)` — che ricalcola da capo `regole.calcolaCartePescaForzata(...)`.
2. `isPenalitaAnnullata` deduce l'immunità al salto del turno da `calcolaCartePescaForzata(...) == 0`. Se esistesse una penalità da 1 carta, `PassivaSalesman` (`carte - 1 = 0`) annullerebbe indebitamente anche il salto del turno, mentre concettualmente:
   - **La Roccia** conferisce **immunità completa** alla penalità del `+2` singolo (0 carte pescate **e** nessun salto turno);
   - **Salesman** applica uno **sconto numerico** di 1 carta, ma la penalità resta subita (il turno salta comunque).

#### Alternative valutate

| Opzione | Descrizione | Pro | Contro | Verdetto |
|---|---|---|---|---|
| **4.A Hook esplicito `annullaPenalitaPesca(ContestoPesca)` in `IPassiva`** | `IPassiva` aggiunge `default boolean annullaPenalitaPesca(ContestoPesca contesto) { return false; }`; `PassivaRoccia` ridefinisce `annullaPenalitaPesca` (`origine == PIU_DUE`), mentre `PassivaSalesman` ridefinisce `modificaPescaForzata` (`Math.max(0, carte - 1)`); `RegoleDiGioco.isPenalitaPescaAnnullata(ContestoPesca)` interroga l'hook (e `calcolaCartePescaForzata` restituisce direttamente `0` se annullata, chiamato una volta sola!) | Altissima coesione (*High Cohesion*): ogni passiva esprime esattamente la propria regola senza effetti collaterali impliciti; zero doppie chiamate | Un metodo `default` in più su `IPassiva` (coerente con `isImmuneAlBlocca()`) | ✅ **Scelta** |
| 4.B Restituire un record `EsitoPenalita(int carte, boolean saltaTurno)` | `modificaPescaForzata` trasporta entrambi i valori | Un solo hook | Complica la firma per tutte le passive che vogliono solo scontare un intero | ❌ Scartata |

#### Dettaglio delle modifiche per `[M5]`
1. **`unolegends.model.legend.IPassiva`:**
   - Aggiungere `default boolean annullaPenalitaPesca(ContestoPesca contesto) { return false; }` (simmetrico a `isImmuneAlBlocca()`).
2. **`unolegends.model.legend.PassivaRoccia`:**
   - Sostituire `modificaPescaForzata` con:
     ```java
     @Override
     public boolean annullaPenalitaPesca(ContestoPesca contesto) {
         return contesto.origine() == OriginePesca.PIU_DUE;
     }
     ```
3. **`unolegends.model.RegoleDiGioco`:**
   - Aggiungere `public boolean isPenalitaAnnullata(ContestoPesca contesto)` che verifica `contesto.bersaglio().getPassive().stream().anyMatch(p -> p.annullaPenalitaPesca(contesto))`.
   - In `calcolaCartePescaForzata(ContestoPesca)`: se `isPenalitaAnnullata(contesto)` restituisce subito `0`, altrimenti applica gli sconti `modificaPescaForzata`.
4. **`unolegends.model.Partita`:**
   - Eliminare il metodo privato `isPenalitaAnnullata` che ricalcolava le carte.
   - In `applicaPenalitaPesca` e `accettaPenalita`: creare un solo `ContestoPesca`, chiedere `boolean annullata = regole.isPenalitaAnnullata(contesto);` (e se annullata registrare `pescaRidotta` + `pescaForzata(..., 0, ...)` senza ricalcolare, oppure passare il `ContestoPesca` / numero già calcolato ad `applicaPescaForzata` in modo che `calcolaCartePescaForzata` venga eseguito **una sola volta** per penalità).

---

## 3. Riepilogo file coinvolti

| File | Modifica |
|---|---|
| `FaseTurno.java` | Nuovo metodo `consenteGiocata()` (`[M1]`) |
| `Partita.java` | Uso di `fase.consenteGiocata()` e `isCartaGiocabile`, estrazione `pescaFinoA` e `concludiPescaVolontaria`, eliminazione doppio calcolo in penalità (`[M1]`, `[M2]`, `[M3]`, `[M5]`) |
| `ConvertitoreStato.java` | Uso di `partita.getFase().consenteGiocata()` e `partita.getGiocatoreAttivo()` (`[M1]`) |
| `StrategiaPescaFinoAGiocabile.java` | Delega diretta a `partita.pescaFinoA(...)` (`[M2]`) |
| `IPassiva.java`, `PassivaRoccia.java`, `RegoleDiGioco.java` | Separazione tra `annullaPenalitaPesca` e `modificaPescaForzata` (`[M5]`) |

### Controllo hook GUI (`unolegends.ui.gui`)
- `PannelloTavolo` usa `carta.giocabile()` (righe 502, 801, 819, 826, 909) per illuminare le carte giocabili in mano e oscurare le altre, e legge `stato.fase()` (`NORMALE`, `POST_PESCA`, `RISPOSTA_STACKING`) per mostrare suggerimenti e pulsanti (`Pesca`, `Passa`, `Accetta +N`). Poiché `ConvertitoreStato` mantiene invariata la semantica tramite `partita.getFase().consenteGiocata()`, l'evidenziazione e i pulsanti della GUI restano identici senza dover toccare `PannelloTavolo`.
- **Attenzione a `ConvertitoreStato.descriviStato`:** non alterare le stringhe `"in gioco"`, `"congelato"`, `"eliminato"`, `"terminato al posto n. ..."` che `PannelloTavolo` controlla per icone, opacità e badge di classifica.

---

## 4. Verifica prima del commit

1. **Compilazione pulita:**
   ```powershell
   javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName
   ```
2. **Test mirati (programma esterno o CLI):**
   - **La Roccia vs `+2` singolo** (senza e con Stacking): pesca 0 carte e **non** salta il turno;
   - **La Roccia vs accumulo `+2` + `+2`:** pesca 4 carte e salta il turno;
   - **Il Mercante (Salesman) vs `+2`:** pesca 1 carta e **salta** il turno;
   - **Roulette e pesca volontaria No Mercy:** arresto corretto sulla carta valida o a 25 carte;
   - **Acrobata Doppia Pesca:** scelta carta e transizione corretta a `POST_PESCA`.
3. **Smoke test GUI (`UnoLegendsGui`):** avviare `java -cp out unolegends.ui.gui.UnoLegendsGui` e verificare visivamente:
   - carte giocabili illuminate in oro e carte pescate contrassegnate da `PESCATA` dopo `Pesca una carta`;
   - comportamento di **La Roccia** (dopo aver cliccato `Accetta +2` il suo turno prosegue sul tavolo in `NORMALE` senza passare al giocatore successivo);
   - modale di scelta di **L'Acrobata** e animazione delle carte giocate/pescate.
4. **Messaggio di commit suggerito:**
   `refactor: deduplica fasi e pescaFinoA, allinea Doppia Pesca e separa immunita passive`
