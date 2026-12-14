package net.balmir.creditservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Donnees saisies par le client pour deposer une demande. */
public record CreditRequestCreate(
        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "1000.00", message = "Le montant minimum est de 1 000")
        @DecimalMax(value = "10000000.00", message = "Le montant maximum est de 10 000 000")
        BigDecimal amount,

        @NotNull(message = "La duree est obligatoire")
        @Min(value = 6, message = "La duree minimale est de 6 mois")
        @Max(value = 360, message = "La duree maximale est de 360 mois")
        Integer durationMonths) {
}
