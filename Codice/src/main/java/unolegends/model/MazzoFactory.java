package unolegends.model;

/**
 * Factory polimorfica per la creazione del {@link Mazzo} della modalità scelta,
 * combinata con il pattern <b>Singleton</b> nelle implementazioni concrete
 * ({@link StandardMazzoFactory}, {@link NoMercyMazzoFactory}).
 *
 * <p>Rispetto a un'Abstract Factory generale a più prodotti astratti, l'unificazione
 * di {@link Carta} tramite composizione su {@link unolegends.model.effetti.IEffetto}
 * rende superflue gerarchie parallele di carte concrete: ogni factory restituisce
 * direttamente un {@link Mazzo} configurato con le carte della propria modalità.</p>
 */
public interface MazzoFactory {
    /** Crea un {@link Mazzo} con le carte specifiche della modalità concreta. */
    Mazzo creaMazzo();
}
