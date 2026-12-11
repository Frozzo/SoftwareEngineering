package unolegends.model.stati;

import java.util.function.Consumer;

import unolegends.model.FasePartita;
import unolegends.model.Partita;
import unolegends.model.RichiestaInput;
import unolegends.model.effetti.IEffetto;

/**
 * Stato di sospensione in attesa di una risposta dell'utente (colore, bersaglio o
 * carta da tenere nella Doppia pesca).
 *
 * <p>Detiene direttamente l'effetto che valida la risposta e la continuazione da
 * eseguire al ricevimento di una risposta valida.</p>
 */
public final class StatoAttesaInput extends StatoPartita {
    private final IEffetto effetto;
    private final Consumer<String> completamento;

    public StatoAttesaInput(IEffetto effetto, Consumer<String> completamento) {
        super(FasePartita.ATTESA_INPUT);
        this.effetto = effetto;
        this.completamento = completamento;
    }

    @Override
    public RichiestaInput getRichiestaInput(Partita partita) {
        return effetto.getRichiestaInput(partita);
    }

    @Override
    public boolean rispondiInput(Partita partita, String risposta) {
        if (!effetto.validaRispostaInput(risposta, partita)) {
            return false;
        }
        partita.cambiaStato(StatoInizioTurno.INSTANCE);
        completamento.accept(risposta);
        return true;
    }
}
