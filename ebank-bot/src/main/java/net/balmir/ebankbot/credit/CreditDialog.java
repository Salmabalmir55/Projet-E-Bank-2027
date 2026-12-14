package net.balmir.ebankbot.credit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dialogue Telegram de depot de demande de credit. C'est du code deterministe, pas le modele de
 * langage: seul un "oui" explicite declenche la confirmation, et le chatId vient de Telegram.
 *
 * Etapes: montant -> duree -> recapitulatif -> "oui". Un echange abandonne ou expire ne cree rien:
 * la demande n'existe cote serveur qu'apres confirmCreditRequest.
 */
@Component
public class CreditDialog {

    static final Duration IDLE_TIMEOUT = Duration.ofMinutes(10);
    private static final String LINK_HELP = "Pour lier ce compte Telegram a votre identite E-Bank : connectez-vous a l'application, "
            + "ouvrez la page Telegram, generez un code, puis envoyez ici : /lier VOTRECODE";

    private enum Step { ASK_AMOUNT, ASK_DURATION, CONFIRM }

    private record Session(Step step, BigDecimal amount, Integer months, String token, Instant lastActivity) {
        Session at(Instant now) { return new Session(step, amount, months, token, now); }
    }

    private final CreditMcpGateway gateway;
    private final Clock clock;
    private final Map<Long, Session> sessions = new ConcurrentHashMap<>();

    @Autowired
    public CreditDialog(CreditMcpGateway gateway) {
        this(gateway, Clock.systemUTC());
    }

    CreditDialog(CreditMcpGateway gateway, Clock clock) {
        this.gateway = gateway;
        this.clock = clock;
    }

    /** @return la reponse a envoyer, ou vide si le message ne concerne pas le credit (il ira au modele de langage). */
    public Optional<String> handle(long chatId, String rawText) {
        if (rawText == null) return Optional.empty();
        String text = rawText.trim();
        Instant now = clock.instant();

        Session session = sessions.get(chatId);
        if (session != null && Duration.between(session.lastActivity(), now).compareTo(IDLE_TIMEOUT) > 0) {
            sessions.remove(chatId); // echange interrompu: rien n'a ete cree
            gateway.cancel(chatId);
            session = null;
        }

        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.startsWith("/lier") || lower.startsWith("/link")) {
            return Optional.of(link(chatId, text));
        }
        if (lower.startsWith("/mes_demandes") || lower.startsWith("/suivi")) {
            // Lecture seule: ne perturbe pas un depot en cours.
            return Optional.of(track(chatId, text));
        }
        if (lower.equals("/credit") || lower.equals("/demande")) {
            sessions.put(chatId, new Session(Step.ASK_AMOUNT, null, null, null, now));
            return Optional.of("Demande de credit. Quel montant souhaitez-vous emprunter ? (entre 1 000 et 10 000 000)");
        }
        if (lower.equals("/annuler")) {
            boolean active = sessions.remove(chatId) != null;
            if (active) gateway.cancel(chatId);
            return Optional.of(active ? "Demande annulee. Rien n'a ete enregistre." : "Aucune demande en cours.");
        }
        if (session == null) return Optional.empty();
        if (lower.startsWith("/")) {
            return Optional.of("Une demande est en cours. Repondez a la question, ou envoyez /annuler.");
        }

        return Optional.of(switch (session.step()) {
            case ASK_AMOUNT -> askAmount(chatId, session, text, now);
            case ASK_DURATION -> askDuration(chatId, session, text, now);
            case CONFIRM -> confirm(chatId, session, lower, now);
        });
    }

    /** Suivi des demandes du client lie: /mes_demandes, ou /suivi CR-... pour une demande precise. */
    private String track(long chatId, String text) {
        String[] parts = text.split("\\s+");
        String reference = parts.length > 1 ? parts[1] : null;
        CreditMcpGateway.RequestsResult r = gateway.myRequests(chatId, reference);
        if (!r.ok()) {
            boolean notLinked = r.message() != null && r.message().contains("pas lie");
            return r.message() + (notLinked ? "\n" + LINK_HELP : "");
        }
        if (r.requests().isEmpty()) return r.message() + " Deposez-en une avec /credit.";
        StringBuilder out = new StringBuilder(reference == null ? "Vos demandes de credit :" : "Votre demande :");
        for (CreditMcpGateway.Summary s : r.requests()) {
            out.append("\n\n").append(s.reference()).append("\n- ")
                    .append(s.amount().stripTrailingZeros().toPlainString()).append(" sur ").append(s.durationMonths()).append(" mois")
                    .append(date(s.createdAt()))
                    .append("\n- Statut : ").append(label(s.status()));
            if (s.decisionReason() != null && !s.decisionReason().isBlank()) {
                out.append("\n- Motif : ").append(s.decisionReason());
            }
        }
        return out.toString();
    }

    private static String label(String status) {
        return switch (status) {
            case "ACCEPTED" -> "acceptee";
            case "REFUSED" -> "refusee";
            default -> "en attente de traitement";
        };
    }

    private static String date(String isoInstant) {
        try {
            LocalDate d = java.time.Instant.parse(isoInstant).atZone(java.time.ZoneOffset.UTC).toLocalDate();
            return " (deposee le " + String.format("%02d/%02d/%d", d.getDayOfMonth(), d.getMonthValue(), d.getYear()) + ")";
        } catch (Exception e) {
            return "";
        }
    }

    private String link(long chatId, String text) {
        String[] parts = text.split("\\s+");
        if (parts.length < 2) return "Envoyez : /lier VOTRECODE (le code est genere dans l'application, page Telegram).";
        CreditMcpGateway.Result r = gateway.link(parts[1], chatId);
        return r.ok() ? "Compte lie. Vous pouvez deposer une demande avec /credit."
                : r.message() + "\n" + LINK_HELP;
    }

    private String askAmount(long chatId, Session s, String text, Instant now) {
        BigDecimal amount = parseNumber(text);
        if (amount == null) return "Je n'ai pas compris le montant. Indiquez un nombre, par exemple 25000.";
        sessions.put(chatId, new Session(Step.ASK_DURATION, amount, null, null, now));
        return "Sur quelle duree, en mois ? (entre 6 et 360)";
    }

    private String askDuration(long chatId, Session s, String text, Instant now) {
        BigDecimal months = parseNumber(text);
        if (months == null || months.stripTrailingZeros().scale() > 0) {
            return "Je n'ai pas compris la duree. Indiquez un nombre entier de mois, par exemple 60.";
        }
        CreditMcpGateway.Result r = gateway.prepare(chatId, s.amount(), months.intValue());
        if (!r.ok() || r.data() == null) {
            sessions.remove(chatId);
            boolean notLinked = r.message() != null && r.message().contains("pas lie");
            return r.message() + "\n" + (notLinked ? LINK_HELP : "Envoyez /credit pour recommencer.");
        }
        sessions.put(chatId, new Session(Step.CONFIRM, s.amount(), months.intValue(), r.data(), now));
        return "Recapitulatif de votre demande :\n- Montant : " + s.amount().stripTrailingZeros().toPlainString()
                + "\n- Duree : " + months.intValue() + " mois\n\n"
                + "Repondez OUI pour confirmer l'envoi, ou NON pour annuler. Rien n'est enregistre avant votre OUI.";
    }

    private String confirm(long chatId, Session s, String lower, Instant now) {
        if (lower.equals("oui") || lower.equals("confirmer") || lower.equals("je confirme")) {
            sessions.remove(chatId);
            CreditMcpGateway.Result r = gateway.confirm(chatId, s.token());
            return r.ok()
                    ? "Votre demande est enregistree. Reference : " + r.data() + ". Statut : en attente de traitement par un conseiller."
                    : r.message() + "\nEnvoyez /credit pour recommencer.";
        }
        if (lower.equals("non") || lower.equals("annuler")) {
            sessions.remove(chatId);
            gateway.cancel(chatId);
            return "Demande annulee. Rien n'a ete enregistre.";
        }
        sessions.put(chatId, s.at(now));
        return "Je n'ai pas compris. Repondez OUI pour confirmer ou NON pour annuler.";
    }

    /** Accepte "25000", "25 000", "25000 DH", "25000,50". */
    static BigDecimal parseNumber(String text) {
        String cleaned = text.toLowerCase(Locale.ROOT)
                .replaceAll("(dh|mad|dirhams?|mois)", "")
                .replaceAll("[\\s\\u00A0]", "").replace(',', '.');
        try {
            BigDecimal value = new BigDecimal(cleaned);
            return value.signum() > 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
