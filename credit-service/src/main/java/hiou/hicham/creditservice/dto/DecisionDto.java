package hiou.hicham.creditservice.dto;

import hiou.hicham.creditservice.entities.CreditStatus;
import jakarta.validation.constraints.NotNull;

public record DecisionDto(@NotNull CreditStatus decision, String reason) {
}
