package net.balmir.creditservice.telegram;

import lombok.RequiredArgsConstructor;
import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.service.CreditRequestService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Liaison Telegram <-> identite E-Bank et depot en deux temps (preparer puis confirmer).
 * Regles: un code de liaison est a usage unique et expire; une demande n'est creee QUE par
 * la confirmation du jeton delivre a la preparation, depuis le meme chat.
 */
@Service
@RequiredArgsConstructor
public class TelegramService {

    static final Duration LINK_CODE_TTL = Duration.ofMinutes(10);
    static final Duration CONFIRMATION_TTL = Duration.ofMinutes(5);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("10000000");
    public static final int MIN_MONTHS = 6;
    public static final int MAX_MONTHS = 360;

    private final TelegramLinkRepository links;
    private final TelegramLinkCodeRepository codes;
    private final PendingCreditRequestRepository pending;
    private final CreditRequestService credits;
    private final SecureRandom random = new SecureRandom();

    public record LinkCode(String code, Instant expiresAt) {}

    public record Prepared(String confirmationToken, BigDecimal amount, int durationMonths, Instant expiresAt) {}

    /** Genere un code de liaison pour le client authentifie (appel REST protege par le jeton). */
    @Transactional
    public LinkCode createLinkCode(String customerId) {
        codes.deleteByExpiresAtBefore(Instant.now());
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 8; i++) code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        Instant expires = Instant.now().plus(LINK_CODE_TTL);
        codes.save(TelegramLinkCode.builder().code(code.toString()).customerId(customerId).expiresAt(expires).build());
        return new LinkCode(code.toString(), expires);
    }

    @Transactional(readOnly = true)
    public boolean isLinked(String customerId) {
        return links.findByCustomerId(customerId).isPresent();
    }

    @Transactional
    public void unlink(String customerId) {
        links.findByCustomerId(customerId).ifPresent(l -> {
            pending.deleteById(l.getChatId());
            links.delete(l);
        });
    }

    /** Appel du bot: associe le chat a l'identite qui a genere le code, puis consomme le code. */
    @Transactional
    public void link(String code, long chatId) {
        TelegramLinkCode found = codes.findById(code == null ? "" : code.trim().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Code de liaison invalide"));
        codes.delete(found); // usage unique, meme s'il est expire
        if (found.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("Code de liaison expire");
        }
        links.findByCustomerId(found.getCustomerId()).ifPresent(old -> {
            if (!old.getChatId().equals(chatId)) {
                pending.deleteById(old.getChatId());
                links.delete(old);
                links.flush();
            }
        });
        links.findById(chatId).ifPresent(old -> pending.deleteById(chatId));
        links.save(TelegramLink.builder().chatId(chatId).customerId(found.getCustomerId()).linkedAt(Instant.now()).build());
    }

    /** Identite verifiee derriere un chat, ou vide si le chat n'est pas lie. */
    @Transactional(readOnly = true)
    public Optional<String> customerOf(long chatId) {
        return links.findById(chatId).map(TelegramLink::getCustomerId);
    }

    /** Etape 1: valide la saisie et la memorise. Ne cree AUCUNE demande de credit. */
    @Transactional
    public Prepared prepare(long chatId, BigDecimal amount, int durationMonths) {
        String customerId = customerOf(chatId)
                .orElseThrow(() -> new IllegalArgumentException("Ce compte Telegram n'est pas lie a un client E-Bank"));
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Le montant doit etre compris entre 1 000 et 10 000 000");
        }
        if (durationMonths < MIN_MONTHS || durationMonths > MAX_MONTHS) {
            throw new IllegalArgumentException("La duree doit etre comprise entre 6 et 360 mois");
        }
        Instant expires = Instant.now().plus(CONFIRMATION_TTL);
        PendingCreditRequest p = PendingCreditRequest.builder()
                .chatId(chatId).confirmationToken(UUID.randomUUID().toString()).customerId(customerId)
                .amount(amount).durationMonths(durationMonths).expiresAt(expires).build();
        pending.save(p); // remplace une preparation precedente du meme chat
        return new Prepared(p.getConfirmationToken(), amount, durationMonths, expires);
    }

    /** Etape 2: la demande n'est creee que si le jeton correspond, n'a pas expire et vient du meme chat. */
    @Transactional
    public CreditRequest confirm(long chatId, String confirmationToken) {
        PendingCreditRequest p = pending.findById(chatId)
                .orElseThrow(() -> new IllegalArgumentException("Aucune demande en attente de confirmation"));
        if (!p.getConfirmationToken().equals(confirmationToken)) {
            throw new IllegalArgumentException("Jeton de confirmation invalide");
        }
        pending.delete(p);
        if (p.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("La confirmation a expire, recommencez la demande");
        }
        return credits.submit(p.getCustomerId(), p.getAmount(), p.getDurationMonths(), Channel.TELEGRAM);
    }

    /** Annulation explicite par le client. */
    @Transactional
    public void cancel(long chatId) {
        pending.findById(chatId).ifPresent(pending::delete);
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> requestsOf(long chatId) {
        String customerId = customerOf(chatId)
                .orElseThrow(() -> new IllegalArgumentException("Ce compte Telegram n'est pas lie a un client E-Bank"));
        return credits.findByCustomer(customerId);
    }
}
