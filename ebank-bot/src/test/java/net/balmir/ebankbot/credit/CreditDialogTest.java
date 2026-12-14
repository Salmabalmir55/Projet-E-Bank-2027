package net.balmir.ebankbot.credit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CreditDialogTest {

    /** Faux serveur MCP: memorise les appels pour verifier ce qui part reellement vers credit-service. */
    static class FakeGateway implements CreditMcpGateway {
        final List<String> calls = new ArrayList<>();
        boolean linked = true;

        public Result link(String code, long chatId) {
            calls.add("link:" + code + ":" + chatId);
            return code.equals("BONCODE1") ? new Result(true, "ok", null) : new Result(false, "Code de liaison invalide", null);
        }
        public Result prepare(long chatId, BigDecimal amount, int months) {
            calls.add("prepare:" + chatId + ":" + amount + ":" + months);
            if (!linked) return new Result(false, "Ce compte Telegram n'est pas lie a un client E-Bank", null);
            if (amount.compareTo(new BigDecimal("1000")) < 0) return new Result(false, "Le montant doit etre compris entre 1 000 et 10 000 000", null);
            return new Result(true, "ok", "TOKEN-" + chatId);
        }
        public Result confirm(long chatId, String token) {
            calls.add("confirm:" + chatId + ":" + token);
            return new Result(true, "ok", "CR-20300101-ABCDEF");
        }
        public Result cancel(long chatId) {
            calls.add("cancel:" + chatId);
            return new Result(true, "ok", null);
        }
        List<Summary> existing = new ArrayList<>();

        public RequestsResult myRequests(long chatId, String reference) {
            calls.add("track:" + chatId + ":" + reference);
            if (!linked) return new RequestsResult(false, "Ce compte Telegram n'est pas lie a un client E-Bank", List.of());
            List<Summary> found = existing.stream()
                    .filter(r -> reference == null || r.reference().equalsIgnoreCase(reference)).toList();
            if (reference != null && found.isEmpty()) {
                return new RequestsResult(false, "Aucune demande avec cette reference sur votre compte.", List.of());
            }
            return new RequestsResult(true, found.isEmpty() ? "Vous n'avez pas encore de demande." : "ok", found);
        }

        boolean created() { return calls.stream().anyMatch(c -> c.startsWith("confirm:")); }
    }

    static class MutableClock extends Clock {
        Instant now = Instant.parse("2030-01-01T10:00:00Z");
        public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        public Clock withZone(java.time.ZoneId zone) { return this; }
        public Instant instant() { return now; }
    }

    FakeGateway gateway;
    MutableClock clock;
    CreditDialog dialog;

    @BeforeEach
    void setUp() {
        gateway = new FakeGateway();
        clock = new MutableClock();
        dialog = new CreditDialog(gateway, clock);
    }

    private String say(long chat, String text) {
        return dialog.handle(chat, text).orElse("<LLM>");
    }

    @Test
    void parcoursCompletAvecConfirmationExplicite() {
        assertTrue(say(1, "/credit").contains("Quel montant"));
        assertTrue(say(1, "25 000 DH").contains("duree"));
        String recap = say(1, "60");
        assertTrue(recap.contains("25000") && recap.contains("60 mois") && recap.contains("OUI"));
        assertFalse(gateway.created(), "rien n'est cree avant le oui");

        String done = say(1, "OUI");

        assertTrue(done.contains("CR-20300101-ABCDEF"));
        assertEquals(List.of("prepare:1:25000:60", "confirm:1:TOKEN-1"), gateway.calls);
    }

    @Test
    void uneReponseAmbigueNeConfirmePas() {
        say(1, "/credit"); say(1, "20000"); say(1, "24");

        for (String reponse : List.of("peut-etre", "ok", "d'accord", "oui merci mais attendez", "yes", "")) {
            say(1, reponse);
        }

        assertFalse(gateway.created());
    }

    @Test
    void nonAnnuleEtRienNEstCree() {
        say(1, "/credit"); say(1, "20000"); say(1, "24");

        String r = say(1, "non");

        assertTrue(r.contains("Rien n'a ete enregistre"));
        assertFalse(gateway.created());
        assertTrue(gateway.calls.contains("cancel:1"));
        assertEquals("<LLM>", say(1, "bonjour"), "apres l'annulation le dialogue est termine");
    }

    @Test
    void unEchangeInterrompuPuisExpireNeCreeRien() {
        say(1, "/credit"); say(1, "20000"); say(1, "24");

        clock.now = clock.now.plusSeconds(11 * 60);
        String r = say(1, "oui");

        assertEquals("<LLM>", r, "la session a expire: le oui n'est plus un ordre de confirmation");
        assertFalse(gateway.created());
    }

    @Test
    void lAbandonEnPleinDialogueNeCreeRien() {
        say(1, "/credit"); say(1, "20000");
        assertTrue(say(1, "/annuler").contains("annulee"));
        assertFalse(gateway.created());
    }

    @Test
    void lesEntreesInvalidesSontRedemandees() {
        say(1, "/credit");
        assertTrue(say(1, "beaucoup").contains("pas compris le montant"));
        assertTrue(say(1, "-500").contains("pas compris le montant"));
        say(1, "20000");
        assertTrue(say(1, "douze").contains("pas compris la duree"));
        assertTrue(say(1, "12.5").contains("pas compris la duree"));
        assertTrue(gateway.calls.isEmpty(), "aucun appel serveur tant que la saisie est invalide");
    }

    @Test
    void unRefusDuServeurTermineLeDialogueSansRienCreer() {
        say(1, "/credit"); say(1, "50");
        String r = say(1, "24");

        assertTrue(r.contains("1 000"));
        assertFalse(gateway.created());
        assertEquals("<LLM>", say(1, "oui"));
    }

    @Test
    void unChatNonLieRecoitLesInstructionsDeLiaison() {
        gateway.linked = false;
        say(1, "/credit"); say(1, "20000");

        String r = say(1, "24");

        assertTrue(r.contains("/lier"));
        assertFalse(gateway.created());
    }

    @Test
    void laCommandeLierEnvoieLeChatIdDeTelegram() {
        assertTrue(say(42, "/lier BONCODE1").contains("lie"));
        assertTrue(say(42, "/lier MAUVAIS").contains("invalide"));
        assertTrue(say(42, "/lier").contains("/lier VOTRECODE"));
        assertEquals(List.of("link:BONCODE1:42", "link:MAUVAIS:42"), gateway.calls);
    }

    @Test
    void lesConversationsDeDeuxChatsSontIndependantes() {
        say(1, "/credit"); say(1, "20000"); say(1, "24");
        say(2, "/credit"); say(2, "30000"); say(2, "36");

        say(2, "oui");

        assertEquals(List.of("prepare:1:20000:24", "prepare:2:30000:36", "confirm:2:TOKEN-2"), gateway.calls);
        assertTrue(say(1, "non").contains("annulee"));
    }

    @Test
    void lesMessagesHorsCreditVontAuModeleDeLangage() {
        assertEquals("<LLM>", say(1, "liste des comptes"));
        assertEquals("<LLM>", say(1, "oui"));
        assertTrue(dialog.handle(1, null).isEmpty());
    }

    @Test
    void uneCommandeInconnuePendantLeDialogueNeLInterrompPasEnSilence() {
        say(1, "/credit"); say(1, "20000"); say(1, "24");

        assertTrue(say(1, "/start").contains("/annuler"));
        say(1, "oui");

        assertTrue(gateway.created(), "le dialogue etait toujours actif");
    }

    @Test
    void leSuiviAfficheStatutEtMotifDeChaqueDemande() {
        gateway.existing.add(new CreditMcpGateway.Summary("CR-20300101-AAAAAA", new BigDecimal("25000.00"), 60, "REFUSED",
                "2030-01-01T10:00:00Z", "Revenus insuffisants"));
        gateway.existing.add(new CreditMcpGateway.Summary("CR-20300102-BBBBBB", new BigDecimal("8000.00"), 12, "PENDING",
                "2030-01-02T09:00:00Z", null));

        String r = say(1, "/mes_demandes");

        assertTrue(r.contains("CR-20300101-AAAAAA") && r.contains("25000 sur 60 mois") && r.contains("01/01/2030"));
        assertTrue(r.contains("refusee") && r.contains("Motif : Revenus insuffisants"));
        assertTrue(r.contains("CR-20300102-BBBBBB") && r.contains("en attente de traitement"));
    }

    @Test
    void leSuiviPeutCibleUneReferenceEtRefuseUneReferenceInconnue() {
        gateway.existing.add(new CreditMcpGateway.Summary("CR-20300101-AAAAAA", new BigDecimal("25000"), 60, "ACCEPTED",
                "2030-01-01T10:00:00Z", "Dossier solide"));

        assertTrue(say(1, "/suivi cr-20300101-aaaaaa").contains("acceptee"));
        assertTrue(say(1, "/suivi CR-99999999-ZZZZZZ").contains("Aucune demande"));
        assertTrue(gateway.calls.contains("track:1:cr-20300101-aaaaaa"));
    }

    @Test
    void leSuiviSansDemandeOuSansLiaisonDonneLaBonneConsigne() {
        assertTrue(say(1, "/mes_demandes").contains("/credit"));
        gateway.linked = false;
        assertTrue(say(2, "/mes_demandes").contains("/lier"));
    }

    @Test
    void leSuiviNeCreeRienEtNInterrompPasUnDepotEnCours() {
        say(1, "/credit"); say(1, "20000"); say(1, "24");

        say(1, "/mes_demandes");
        say(1, "oui");

        assertTrue(gateway.created(), "le depot en cours doit pouvoir etre confirme apres une consultation");
        assertEquals(1, gateway.calls.stream().filter(c -> c.startsWith("confirm:")).count());
    }
}
