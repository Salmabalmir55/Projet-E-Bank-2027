package net.balmir.creditservice.exceptions;

public class CreditRequestNotFoundException extends RuntimeException {
    public CreditRequestNotFoundException(String reference) {
        super("Aucune demande de credit avec la reference " + reference);
    }
}
