package net.balmir.creditservice.entities;

/** Etat d'une demande de credit. Toute demande enregistree commence a PENDING. */
public enum CreditStatus {
    PENDING,
    ACCEPTED,
    REFUSED
}
