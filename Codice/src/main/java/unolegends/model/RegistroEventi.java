package unolegends.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Registro "pull" degli {@link EventoPartita}: chi si accorge che è successo qualcosa
 * lo registra, il controller li preleva dopo ogni comando.
 *
 * <p>È separato da {@link Partita} perché non è solo lei a registrare eventi: anche
 * {@link OrdineDiGioco} lo fa (turno saltato, turno extra, congelato). Con un registro
 * condiviso nessuno ha bisogno di un riferimento all'indietro a {@code Partita}.</p>
 */
final class RegistroEventi {
    private final List<EventoPartita> eventi = new ArrayList<>();

    void registra(EventoPartita evento) {
        eventi.add(Objects.requireNonNull(evento, "evento non puo essere null"));
    }

    /** Restituisce gli eventi registrati dall'ultima lettura e svuota il registro. */
    List<EventoPartita> preleva() {
        List<EventoPartita> copia = List.copyOf(eventi);
        eventi.clear();
        return copia;
    }
}
