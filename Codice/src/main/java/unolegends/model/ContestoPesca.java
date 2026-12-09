package unolegends.model;


/**
 * Dati transitori di una pesca forzata, passati alle regole per calcolare quante
 * carte vanno pescate davvero. Raggrupparli in un unico oggetto immutabile evita
 * di cambiare la firma dei metodi quando serviranno nuove informazioni.
 */
public record ContestoPesca(Giocatore bersaglio, int numeroCarte, OriginePesca origine) {
}
