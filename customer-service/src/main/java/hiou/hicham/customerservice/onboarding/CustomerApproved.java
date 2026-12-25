package hiou.hicham.customerservice.onboarding;

/** Événement métier : aucune donnée d'identité sensible (ni CIN, ni adresse). */
public record CustomerApproved(long customerId) {
}
