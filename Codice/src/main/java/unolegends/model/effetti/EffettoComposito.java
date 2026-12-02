package unolegends.model.effetti;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import unolegends.model.Partita;
import unolegends.model.RichiestaInput;

/**
 * Composite di effetti: applica le strategie contenute nell'ordine ricevuto
 */
public final class EffettoComposito implements Ieffetto {
    private final List<Ieffetto> effetti;

    public EffettoComposito(List<Ieffetto> effetti) {
        Objects.requireNonNull(effetti, "effetti non puo essere null");
        this.effetti = new ArrayList<>(effetti);
    }

    public void attivaEffetto(Partita partita) {
        for (Ieffetto effetto : effetti) {
            effetto.attivaEffetto(partita);
        }
    }

    /** Un composito è ammesso come carta iniziale solo se lo sono tutti i suoi effetti. */
    @Override
    public boolean isAmmessoComeCartaIniziale() {
        return effetti.stream().allMatch(Ieffetto::isAmmessoComeCartaIniziale);
    }

    /**
     * Il valore di pesca di un composito è la somma di quelli dei suoi effetti:
     * nel +4 cambio giro, nel +6 e nel +10 l'unico effetto di pesca è
     * {@link Effetto_pescata_carte}, gli altri valgono 0. Così il composito lo
     * calcola da solo e nessuno deve guardare dentro la lista.
     */
    @Override
    public int getValorePenalita() {
        return effetti.stream().mapToInt(Ieffetto::getValorePenalita).sum();
    }

    @Override
    public RichiestaInput getRichiestaInput(Partita partita) {
        for (Ieffetto effetto : effetti) {
            RichiestaInput richiesta = effetto.getRichiestaInput(partita);
            if (richiesta != null) {
                return richiesta;
            }
        }
        return null;
    }

    @Override
    public boolean validaRispostaInput(String risposta, Partita partita) {
        for (Ieffetto effetto : effetti) {
            if (effetto.getRichiestaInput(partita) != null) {
                return effetto.validaRispostaInput(risposta, partita);
            }
        }
        return risposta == null;
    }

    @Override
    public void attivaEffetto(Partita partita, String risposta) {
        boolean rispostaInoltrata = false;
        for (Ieffetto effetto : effetti) {
            if (!rispostaInoltrata && effetto.getRichiestaInput(partita) != null) {
                effetto.attivaEffetto(partita, risposta);
                rispostaInoltrata = true;
            } else {
                effetto.attivaEffetto(partita);
            }
        }
    }
}
