package hiou.hicham.customerservice.onboarding;

/** Ce que l'ouverture de compte attend du fournisseur d'identité. */
public interface IdentityProvider {
    void grantClientRole(String userId);
}
