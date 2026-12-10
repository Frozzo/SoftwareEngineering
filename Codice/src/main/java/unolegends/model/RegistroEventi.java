package unolegends.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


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
