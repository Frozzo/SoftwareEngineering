package unolegends.model;

import java.util.List;

/**
 * Informazione richiesta da un effetto prima di poter essere applicato.
 *
 * <p>Contiene il {@link TipoRichiesta} e le opzioni ammesse, ma nessun testo per
 * l'utente: la traduzione in una frase è compito del controller.</p>
 */
public final class RichiestaInput {
    private final TipoRichiesta tipo;
    private final List<String> opzioni;

    public RichiestaInput(TipoRichiesta tipo, List<String> opzioni) {
        this.tipo = tipo;
        this.opzioni = List.copyOf(opzioni);
    }

    public TipoRichiesta getTipo() {
        return tipo;
    }

    public List<String> getOpzioni() {
        return opzioni;
    }
}
