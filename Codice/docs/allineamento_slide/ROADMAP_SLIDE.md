# UnoLegends — Roadmap di Allineamento alle Dispense del Corso (`refactoring_slide`)

**Audit di riferimento:** [`audit_architetturale.md`](audit_architetturale.md) · **Roadmap funzionale:** [`../pianificazione/ROADMAP.md`](../pianificazione/ROADMAP.md) · **Target d'esame:** Interfaccia **CLI** (`unolegends.ui`), **Controller** (`unolegends.controller`) e **Dominio** (`unolegends.model.*`).

Questa cartella pianifica il refactoring completo del codice per eliminare tutte le **13 incongruenze** (`[A1]`–`[A2]`, `[M1]`–`[M7]`, `[B1]`–`[B4]`) e chiarire le **3 ambiguità terminologiche** emerse dall'audit rispetto alle **27 dispense ufficiali del corso** (*Software Process, Quality, and Layered Design*).

Il lavoro è suddiviso in **8 step atomici**, pensati in modo che **ogni singolo step corrisponda a un commit GitHub pulito, autoconsistente, compilabile e giocabile da CLI**.

---

## Regole d'oro del refactoring

1. **Un commit per step, zero refactoring "big-bang".** Alla fine di ciascuno degli 8 step l'intero albero `src/main/java` deve compilare senza errori (`javac -d out (Get-ChildItem -Recurse src\main\java -Filter *.java).FullName`) e la partita da CLI (`java -cp out unolegends.ui.UnoLegendsCli`) deve funzionare dall'inizio alla fine senza regressioni comportamentali.
2. **Le dispense della docente sono l'unica fonte di verità.** Nessuna best practice generica viene introdotta se in contrasto con i principi architetturali, GRASP e GoF illustrati nelle slide del corso.
3. **Focus su CLI, Controller e Dominio, mantenendo funzionante la GUI (`unolegends.ui.gui`).** In sede d'esame verrà mostrata la **CLI** (`unolegends.ui`), quindi non si modifica né si ristruttura il design grafico della GUI Swing (`PannelloSetup`, `PannelloTavolo`, `DisegnoCarte`, `Componenti`, `Tema`). Tuttavia, poiché la GUI convive in `src/main/java` e usa lo stesso layer `unolegends.controller`:
   - ogni volta che uno step modifica un DTO, un metodo di `ImpostazioniPartita`/`UnoLegendsGame` o un contratto usato dalla GUI, lo step indica esplicitamente gli **hook minimi da aggiornare in `unolegends.ui.gui`** (es. costruttori di `StatoPartitaDto.Carta`, stringhe di stato/validazione in `PannelloSetup` e `PannelloTavolo`);
   - alla fine di ogni step si verifica non solo la compilazione dell'intero albero `src/main/java`, ma anche l'avvio di `java -cp out unolegends.ui.gui.UnoLegendsGui` per confermare che schermata di setup, tavolo, carte, animazioni e cronaca continuino a visualizzarsi identici a prima.
4. **Invarianti architetturali del progetto preservati e rafforzati:**
   - `unolegends.ui` parla **solo** con `unolegends.controller` (mai import dal dominio);
   - `Partita` resta priva di `instanceof` e `switch` sui tipi concreti di carte, modalità o Legend;
   - i test di non-regressione restano programmi Java esterni compilati con `javac` (niente Maven/JUnit, decisione confermata in [`../pianificazione/ROADMAP.md`](../pianificazione/ROADMAP.md)).

---

## Panoramica degli 8 Step

| Step | Documento | Incongruenze risolte | Obiettivo del commit | Stato |
|---|---|---|---|---|
| **1** | [`step1_pulizia_codice_e_naming.md`](step1_pulizia_codice_e_naming.md) | `[B1]`, `[B2]` | Rimozione di codice morto/overload inutilizzati e uniformazione naming (`IEffetto`, `Effetto*` in `PascalCase`) | ✅ fatto |
| **2** | [`step2_separazione_ansi_model_view.md`](step2_separazione_ansi_model_view.md) | `[A1]` | Rimozione totale dei codici di escape ANSI dal Model e dal Controller; colorazione confinata in `unolegends.ui` | ✅ fatto |
| **3** | [`step3_package_dominio_e_factory.md`](step3_package_dominio_e_factory.md) | `[A2]`, `[M7]` | Unificazione package del dominio (`unolegends.model.rules`), estrazione di `RegoleFactory` (*Simple Factory*) e allineamento *Singleton* / `MazzoFactory` | ✅ fatto |
| **4** | [`step4_deduplicazione_regole_pesca_e_passive.md`](step4_deduplicazione_regole_pesca_e_passive.md) | `[M1]`, `[M2]`, `[M3]`, `[M5]` | `FaseTurno.consenteGiocata()`, fattorizzazione `pescaFinoA`, `verificaEliminazioni()` nella Doppia Pesca e separazione sconto/immunità nelle passive | ✅ fatto |
| **5** | [`step5_validazione_setup_unica.md`](step5_validazione_setup_unica.md) | `[M4]` | Eliminazione della tripla validazione nel setup e spostamento della regola sui nomi predefiniti fuori da `SetupCli` | ✅ fatto |
| **6** | [`step6_eventi_coesi_polimorfici.md`](step6_eventi_coesi_polimorfici.md) | `[M6]` | Sostituzione del record `EventoPartita` a 7 campi nullable + `TipoEvento` con `sealed interface EventoPartita` e piccoli record ad alta coesione | ✅ fatto |
| **7** | [`step7_incapsulamento_contesto_effetti.md`](step7_incapsulamento_contesto_effetti.md) | `[B3]` | Introduzione di `ContestoEffetto` **non applicata** per evitare classi/interfacce di sola delega su `Partita` (resta Alternativa A di `refactoring_package.md`) | ⏭️ saltato |
| **8** | [`step8_uml_documentazione_e_note_esame.md`](step8_uml_documentazione_e_note_esame.md) | `[B4]` + Ambiguità 1–3 | Riallineamento di `roles_and_patterns.md`, `README.md` e note terminologiche per l'orale (`.puml` esclusi) | ✅ fatto |

---

## Perché esattamente quest'ordine

1. **Pulizia e naming prima di tutto (Step 1):** eliminare subito metodi morti (`estraiCarta`, `OriginePesca.VOLONTARIA`, overload a 3 parametri) e rinominare `Ieffetto` / `Effetto_*` riduce il rumore nei diff di tutti gli step successivi (specialmente nello Step 3 e nello Step 7, che toccano `IEffetto` e le factory dei mazzi).
2. **Separazione ANSI prima degli eventi e dei package (Step 2):** togliere `Colore.formatta(...)` e `Carta.getDescrizioneBreve()` ripulisce `EffettoSceltaCartaPescata` e `DescrittoreEventi` prima di ristrutturare gli eventi nello Step 6.
3. **Struttura dei package e Factory prima della logica interna (Step 3):** stabilizzare i nomi definitivi dei package (`unolegends.model.rules`) ed estrarre `RegoleFactory` evita conflitti di `import` quando nello Step 4 si interviene su `StrategiaPescaFinoAGiocabile`, `RegoleDiGioco` e `Partita`.
4. **Consolidamento logico per area funzionale (Step 4, Step 5, Step 6):**
   - lo **Step 4** concentra tutte le correzioni alla meccanica del turno (`Partita`, `FaseTurno`, `IPassiva`, pesca);
   - lo **Step 5** è completamente ortogonale e tocca solo il caso d'uso *Configura Partita* (`SetupCli`, `ImpostazioniPartita`, `ConfigurazionePartita`);
   - lo **Step 6** isola la trasformazione di `EventoPartita` e `DescrittoreEventi`.
5. **Step 7 saltato intenzionalmente (`[B3]`):** si è scelto di **non** introdurre `ContestoEffetto` né la relativa classe interna di delega su `Partita` per non aggiungere complessità strutturale e un nuovo tipo che replicherebbe esattamente metodi già presenti su `Partita`. Resta quindi confermata l'**Alternativa A** già motivata in [`../refactoring/refactoring_package.md`](../refactoring/refactoring_package.md): i mutatori usati da `unolegends.model.effetti` restano `public` per convenzione e vengono chiamati esclusivamente dal dominio/effetti.
6. **Documentazione finale per ultimi (Step 8):** aggiornare `roles_and_patterns.md` e `README.md` a codice congelato (Step 1–6) assicura una corrispondenza 1:1 tra documentazione e sorgenti consegnati all'esame (i vecchi `.puml` sono stati rimossi e verranno eventualmente rigenerati a parte).

---

## Matrice di tracciabilità completa (`audit_architetturale.md` $\rightarrow$ Step)

| ID Audit | Gravità | Tema nelle dispense | Step assegnato |
|---|---|---|---|
| `[A1]` | 🔴 ALTA | *Model-View Separation* & *Separation of Concerns* (`14-Chap12-13-14.pdf`, `17-Chap17.pdf`, `18-Chap18-19.pdf`, `24-Chap26.pdf`) | **Step 2** |
| `[A2]` | 🔴 ALTA | *Package naming*, *Open-Closed*, *Simple Factory* (`14-Chap12-13-14.pdf`, `02-CourseKeyPoints.pdf`, `24-Chap26.pdf`) | **Step 3** |
| `[M1]` | 🟠 MEDIA | *Information Expert* & *Duplicated Code* (`17-Chap17.pdf`, `17-Chap17-part2.pdf`, `24-Chap26.pdf`) | **Step 4** |
| `[M2]` | 🟠 MEDIA | *Duplicated Code* & *Extract Method* (`17-Chap17-part2.pdf`, `19-Chap20.pdf`) | **Step 4** |
| `[M3]` | 🟠 MEDIA | *Protected Variations* & contratti d'operazione (`18-Chap18-19.pdf`, `20-Chap23-24-25.pdf`) | **Step 4** |
| `[M4]` | 🟠 MEDIA | *Model-View Separation* & *Duplicated Code* (`14-Chap12-13-14.pdf`, `17-Chap17-part2.pdf`, `19-Chap20.pdf`) | **Step 5** |
| `[M5]` | 🟠 MEDIA | *High Cohesion* & *Polymorphism* (`17-Chap17-part2.pdf`, `20-Chap23-24-25.pdf`) | **Step 4** |
| `[M6]` | 🟠 MEDIA | *Data Cohesion* & *Replace Conditional with Polymorphism* (`17-Chap17-part2.pdf`, `19-Chap20.pdf`, `20-Chap23-24-25.pdf`) | **Step 6** |
| `[M7]` | 🟠 MEDIA | Formulazione canonica di *Singleton* e *Abstract Factory* (`22-DesignPatterns.pdf`, `23-DesignPatternForPOS.pdf`, `24-Chap26.pdf`) | **Step 3** |
| `[B1]` | 🟡 BASSA | Pulizia codice morto e modificatori ridondanti (`19-Chap20.pdf`) | **Step 1** |
| `[B2]` | 🟡 BASSA | Coerenza nelle *Naming Conventions* (`19-Chap20.pdf`, `20-Chap23-24-25.pdf`, `24-Chap26.pdf`) | **Step 1** |
| `[B3]` | 🟡 BASSA | Incapsulamento e visibilità ristretta (`10-OOP vs Procedural programming.pdf`, `16-Chap16.pdf`, `18-Chap18-19.pdf`) | **Step 7 (⏭️ saltato per scelta)** |
| `[B4]` | 🟡 BASSA | Allineamento artefatti UP: DCD, Sequence Diagram, documentazione (`03-chap2.pdf`, `16-Chap16.pdf`, `17-Chap17.pdf`) | **Step 8** |
| Ambiguità 1–3 | ℹ️ Nota esame | *Application/Mediation Layer* vs *GRASP Controller*, *Observer/State*, *Null Object/Template Method/Command* | **Step 8** |
