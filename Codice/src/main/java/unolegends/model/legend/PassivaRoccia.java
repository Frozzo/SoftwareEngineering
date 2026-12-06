package unolegends.model.legend;

import unolegends.model.Accumulo;
import unolegends.model.ContestoPesca;
import unolegends.model.OriginePesca;

/**
 * Passiva de La Roccia: immune al <b>+2 singolo</b>.
 *
 * <p>Riconosce il +2 dall'origine della pesca: un +2 senza stacking ha origine
 * {@link OriginePesca#PIU_DUE}, e un accumulo fatto da un solo +2 viene accettato
 * con la stessa origine ({@link Accumulo#getOriginePenalita()}). Un accumulo di due o
 * più carte ha origine {@link OriginePesca#ACCUMULO} e La Roccia lo subisce come
 * tutti (decisione presa).</p>
 *
 * <p>Annulla completamente la penalità tramite {@link #annullaPenalitaPesca(ContestoPesca)}:
 * non pesca carte e non salta il turno.</p>
 */
final class PassivaRoccia implements IPassiva {
    @Override
    public boolean annullaPenalitaPesca(ContestoPesca contesto) {
        return contesto.origine() == OriginePesca.PIU_DUE;
    }
}
