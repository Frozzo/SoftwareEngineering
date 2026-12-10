package unolegends.model;

import java.util.List;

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
