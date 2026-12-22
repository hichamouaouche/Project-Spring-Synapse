package hiou.hicham.creditservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record SubmitCreditDto(
        @NotNull @DecimalMin(value = "1000", message = "Le montant minimum est de 1 000 MAD")
        @DecimalMax(value = "5000000", message = "Le montant maximum est de 5 000 000 MAD")
        BigDecimal amount,
        @Min(value = 6, message = "La duree minimum est de 6 mois")
        @Max(value = 360, message = "La duree maximum est de 360 mois")
        int durationMonths) {
}
