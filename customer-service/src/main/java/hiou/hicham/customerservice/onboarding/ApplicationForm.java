package hiou.hicham.customerservice.onboarding;

import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record ApplicationForm(
        @NotBlank @Pattern(regexp = "\\+?[0-9 ]{9,17}", message = "Numéro de téléphone invalide") String phone,
        @NotBlank @Pattern(regexp = "[A-Za-z]{1,2}[0-9]{4,8}", message = "Numéro de CIN invalide") String cin,
        @NotBlank @Size(max = 200) String address,
        @NotNull @Past @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate birthDate,
        @AssertTrue(message = "Le consentement est obligatoire") boolean consent) {
}
