package net.balmir.creditservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import net.balmir.creditservice.entities.CreditStatus;

/** Decision du conseiller: ACCEPTED ou REFUSED, toujours accompagnee d'un motif. */
public record DecisionRequest(
        @NotNull(message = "La decision est obligatoire")
        CreditStatus decision,

        @NotBlank(message = "Le motif est obligatoire")
        @Size(max = 500, message = "Le motif ne doit pas depasser 500 caracteres")
        String reason) {
}
