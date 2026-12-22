package hiou.hicham.creditservice.dto;

public record StatsDto(long total, long pending, long accepted, long refused,
                       /** Delai moyen depot -> decision, en secondes (null si aucune demande traitee). */
                       Long averageDecisionSeconds) {
}
