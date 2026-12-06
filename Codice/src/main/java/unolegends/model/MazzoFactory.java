package unolegends.model;

/**
 * Abstract factory per creare le famiglie di oggetti legate al mazzo.
 */
public interface MazzoFactory {
    /** Crea un Mazzo con le carte specifiche della famiglia concreta. */
    Mazzo creaMazzo();
}
