package unolegends.model;


/**
 * Dati transitori di una pesca forzata, passati alle regole per calcolare quante
 * carte vanno pescate davvero. Raggrupparli in un unico oggetto immutabile evita
 * di cambiare la firma dei metodi quando serviranno nuove informazioni.
 *
 * @param bersaglio    giocatore che deve pescare
 * @param numeroCarte  numero di carte richiesto da chi ha causato la pesca
 * @param origine      causa della pesca
 */
public record ContestoPesca(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
    public ContestoPesca {
        if (numeroCarte < 0) {
            throw new IllegalArgumentException("numeroCarte non puo essere negativo");
        }
    }
}
