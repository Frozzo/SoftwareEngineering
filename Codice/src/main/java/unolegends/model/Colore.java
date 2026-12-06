package unolegends.model;

/**
 * Rappresenta i colori delle carte di gioco ({@code ROSSO}, {@code VERDE},
 * {@code BLU}, {@code GIALLO} e {@code NERO} per le carte jolly).
 */
public enum Colore {
    ROSSO("Rosso"),
    VERDE("Verde"),
    BLU("Blu"),
    GIALLO("Giallo"),
    NERO("Nero");

    private final String nome;

    Colore(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }
}
