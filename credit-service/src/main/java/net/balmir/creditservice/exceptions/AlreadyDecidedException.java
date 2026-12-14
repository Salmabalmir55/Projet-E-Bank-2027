package net.balmir.creditservice.exceptions;

/** La demande a deja ete traitee: sa decision est definitive. */
public class AlreadyDecidedException extends RuntimeException {
    public AlreadyDecidedException(String reference) {
        super("La demande " + reference + " a deja ete traitee");
    }
}
