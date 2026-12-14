package net.balmir.creditservice.telegram;

import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.service.CreditRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/** Outil MCP de suivi: le client lie ne voit que ses propres demandes. */
@SpringBootTest
class CreditMcpToolsTest {

    @Autowired CreditMcpTools tools;
    @Autowired TelegramService telegram;
    @Autowired CreditRequestService credits;
    @MockitoBean JwtDecoder jwtDecoder;

    private static final AtomicLong CHAT = new AtomicLong(7_000_000);

    private long linkedChat(String customerId) {
        long chat = CHAT.incrementAndGet();
        telegram.link(telegram.createLinkCode(customerId).code(), chat);
        return chat;
    }

    private String deposit(long chat, int amount) {
        return telegram.confirm(chat, telegram.prepare(chat, new BigDecimal(amount), 24).confirmationToken()).getReference();
    }

    @Test
    void leSuiviListeLesDemandesDuClientAvecStatutEtMotif() {
        long chat = linkedChat("suivi-alice");
        String ref = deposit(chat, 10000);
        deposit(chat, 20000);
        credits.decide(ref, CreditStatus.REFUSED, "Revenus insuffisants", "conseiller1");

        var result = tools.myCreditRequests(chat, null);

        assertTrue(result.ok());
        assertEquals(2, result.requests().size());
        var refused = result.requests().stream().filter(r -> r.reference().equals(ref)).findFirst().orElseThrow();
        assertEquals("REFUSED", refused.status());
        assertEquals("Revenus insuffisants", refused.decisionReason());
        assertTrue(result.requests().stream().anyMatch(r -> r.status().equals("PENDING")));
    }

    @Test
    void ilNeRenvoieJamaisLesDemandesDUnAutreClient() {
        long chatA = linkedChat("suivi-bob");
        long chatB = linkedChat("suivi-carol");
        String refDeBob = deposit(chatA, 15000);
        deposit(chatB, 18000);

        var carol = tools.myCreditRequests(chatB, null);
        assertEquals(1, carol.requests().size());
        assertTrue(carol.requests().stream().noneMatch(r -> r.reference().equals(refDeBob)));

        var tentative = tools.myCreditRequests(chatB, refDeBob);
        assertFalse(tentative.ok(), "la reference d'un autre client doit etre introuvable");
        assertTrue(tentative.requests().isEmpty());
    }

    @Test
    void uneReferencePrecisePeutEtreDemandeeSansTenirCompteDeLaCasse() {
        long chat = linkedChat("suivi-dave");
        String ref = deposit(chat, 11000);
        deposit(chat, 12000);

        var result = tools.myCreditRequests(chat, ref.toLowerCase());

        assertTrue(result.ok());
        assertEquals(1, result.requests().size());
        assertEquals(ref, result.requests().get(0).reference());
    }

    @Test
    void sansDemandeOnLeDitEtUnChatNonLieEstRefuse() {
        var vide = tools.myCreditRequests(linkedChat("suivi-erin"), null);
        assertTrue(vide.ok());
        assertTrue(vide.requests().isEmpty());

        var nonLie = tools.myCreditRequests(CHAT.incrementAndGet(), null);
        assertFalse(nonLie.ok());
        assertTrue(nonLie.message().contains("pas lie"));
    }

    @Test
    void laListeEstLimiteeAuxDixPlusRecentes() {
        long chat = linkedChat("suivi-frank");
        for (int i = 0; i < 12; i++) deposit(chat, 10000 + i);

        assertEquals(10, tools.myCreditRequests(chat, null).requests().size());
    }
}
