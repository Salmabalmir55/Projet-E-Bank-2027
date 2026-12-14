package net.balmir.creditservice.exceptions;

/** Le client connecte n'est pas le proprietaire de la demande demandee. */
public class AccessDeniedException extends RuntimeException {
    public AccessDeniedException(String message) {
        super(message);
    }
}
