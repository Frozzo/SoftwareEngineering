# Refactoring dei package del model (2026-12-02)

## Cosa è cambiato

Il package `unolegends.model` conteneva 57 classi. Le classi di due gruppi sono state spostate in due sottopackage:

| Sottopackage | Classi |
|---|---|
| `unolegends.model.effetti` | `Ieffetto`, `EffettoConBersaglio`, `EffettoComposito` e tutti gli effetti delle carte e delle abilità attive (`Effetto_*`, `Effetto*`) |
| `unolegends.model.legend` | `Legend`, `AbilitaAttiva`, `IPassiva` e le passive `Passiva*` |

In `unolegends.model` restano 29 classi: `Partita` e le sue classi di supporto, le carte, il mazzo, le factory, la configurazione, gli eventi e le richieste di input (`RichiestaInput`, `TipoRichiesta`, `AzioneInAttesa`). La logica non è cambiata: cambiano solo le dichiarazioni `package`, gli `import` e alcuni modificatori di visibilità.

## Conseguenza: metodi resi `public`

In Java un sottopackage è un package **distinto**: `unolegends.model.effetti` non vede i membri package-private di `unolegends.model`. Per questo sono diventati `public` i membri che effetti e passive usano:

- **`Partita`**: `getGiocatoreAttivo`, `getGiocatoriPartecipantiNelSensoDiGioco`, `registraEvento`, `applicaPenalitaPesca`, `rimettiInFondoAlMazzo`, `applicaColoreScelto`, `segnalaSaltoTurno`, `bloccaProssimo`, `concediTurnoExtra`, `scartaSottoLaCima`;
- **`Giocatore`**: `congela`, `svuotaMano`, `riceviCarte`, `aggiungiPassivaTemporanea` (e `scambiaManoCon`, aggiunto dopo: vedi sotto);
- **`EventoPartita`**: le factory `maniScambiate`, `maniPassate`, `carteScartate`, `giocatoreCongelato`, `carteRegalate`, `cartaScelta`;
- **`AbilitaAttiva`** e **`Legend`**: `getEffetto`, `avviaRicarica`, `scalaRicarica`, `getPassiva`, `creaAbilitaAttiva`;
- **classi** (con il loro costruttore): `EffettoArcobaleno`, `EffettoCongela`, `EffettoPescaBersaglio`, `EffettoRegalaCarte`, `EffettoSceltaCartaPescata` (più `getCartaTenuta`), `PassivaColoreLibero`.

Restano package-private tutte le altre operazioni interne, ad esempio `segnaComeTerminato`, `segnaComeEliminato`, `iniziaTurno`, `terminaTurno` e le classi `OrdineDiGioco`, `Classifica`, `RegistroEventi` e `AzioneInAttesa`.

## Perché questa strada e che cosa costa

Sono state valutate tre alternative:

- **A, scelta**: sottopackage con i metodi necessari resi `public`. È la più semplice e non cambia nessuna firma.
- **B**: sottopackage più un'interfaccia `ContestoEffetto`, implementata da una classe interna privata di `Partita` e passata agli effetti al posto di `Partita`. Mantiene l'incapsulamento, ma cambia la firma di `Ieffetto` e di tutti gli effetti.
- **C**: spostare solo i gruppi che non richiedono cambi di visibilità (configurazione, eventi). In `model` sarebbero però rimasti proprio effetti e passive.

Il costo della strada A è che il compilatore non impedisce più al controller di chiamare, per esempio, `partita.segnalaSaltoTurno()`. La regola diventa una **convenzione**: questi metodi li chiamano solo il model, gli effetti e le passive. La UI resta comunque protetta dalla regola architetturale "la UI non importa mai il model". Se in futuro servisse di nuovo la garanzia del compilatore, la strada B si può applicare sopra questa struttura senza spostare altri file.

## Separazione di carta 7 e Scambia mazzo (2026-12-02)

`EffettoScambiaMano` serviva sia per la carta 7 sia per l'abilità "Scambia mazzo" del Fantasma, distinte da un campo `boolean comeCarta` controllato in due metodi. Era un *type code* nascosto: due classi in una, con due motivi per cambiare (le regole della carta e il bilanciamento dell'abilità), in contrasto con la scelta del progetto di usare il polimorfismo al posto degli `if` sul tipo.

Ora le classi sono due, entrambe sottoclassi di `EffettoConBersaglio`:

- **`EffettoScambiaMano`** (carta 7): nessuna richiesta se è l'ultima carta o se non ci sono bersagli; non è ammessa come carta iniziale;
- **`EffettoRubaMano`** (abilità del Fantasma): il bersaglio deve avere più di una carta.

Lo scambio vero e proprio è **`Giocatore.scambiaManoCon(altro)`**: riguarda solo le mani dei due giocatori, quindi sta nel loro Information Expert e non in `Partita`, coerentemente con la decisione 4.B. Le due classi lo condividono senza un'ulteriore classe astratta. Sono state scartate `EffettoRubaMano extends EffettoScambiaMano`, che avrebbe ereditato le regole della carta per poi doverle annullare, e una classe astratta `EffettoScambioMani` sopra le due, cioè un livello di gerarchia in più solo per condividere tre righe.

Il comportamento del gioco non cambia: verificato con un programma di prova esterno (scambio, bersagli dell'abilità, carta 7 come ultima carta, carta iniziale).
