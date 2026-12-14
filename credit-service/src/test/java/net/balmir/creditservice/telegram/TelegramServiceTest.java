package net.balmir.creditservice.telegram;

import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.repository.CreditRequestRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class TelegramServiceTest {

    @Autowired TelegramService telegram;
    @Autowired TelegramLinkCodeRepository codes;
    @Autowired CreditRequestRepository credits;
    @MockitoBean JwtDecoder jwtDecoder;

    private static final AtomicLong CHAT = new AtomicLong(9_000_000);

    private long linkedChat(String customerId) {
        long chat = CHAT.incrementAndGet();
        telegram.link(telegram.createLinkCode(customerId).code(), chat);
        return chat;
    }

    @Test
    void leCodeLieLeChatALIdentiteQuiAGenereLeCode() {
        long chat = linkedChat("tg-alice");

        assertEquals("tg-alice", telegram.customerOf(chat).orElseThrow());
        assertTrue(telegram.isLinked("tg-alice"));
    }

    @Test
    void unCodeNeServQuUneFois() {
        String code = telegram.createLinkCode("tg-bob").code();
        telegram.link(code, CHAT.incrementAndGet());

        assertThrows(IllegalArgumentException.class, () -> telegram.link(code, CHAT.incrementAndGet()));
    }

    @Test
    void unCodeExpireOuInconnuEstRefuse() {
        String code = telegram.createLinkCode("tg-carol").code();
        TelegramLinkCode c = codes.findById(code).orElseThrow();
        c.setExpiresAt(Instant.now().minusSeconds(1));
        codes.save(c);

        assertThrows(IllegalArgumentException.class, () -> telegram.link(code, CHAT.incrementAndGet()));
        assertThrows(IllegalArgumentException.class, () -> telegram.link("ZZZZZZZZ", CHAT.incrementAndGet()));
        assertThrows(IllegalArgumentException.class, () -> telegram.link(null, CHAT.incrementAndGet()));
    }

    @Test
    void unChatNonLieNePeutRienDeposer() {
        assertThrows(IllegalArgumentException.class,
                () -> telegram.prepare(CHAT.incrementAndGet(), new BigDecimal("20000"), 24));
    }

    @Test
    void preparerNeCreeAucuneDemande() {
        long chat = linkedChat("tg-dave");
        long avant = credits.findByCustomerIdOrderByCreatedAtDesc("tg-dave").size();

        telegram.prepare(chat, new BigDecimal("20000"), 24);

        assertEquals(avant, credits.findByCustomerIdOrderByCreatedAtDesc("tg-dave").size(),
                "un echange interrompu avant confirmation ne doit rien creer");
    }

    @Test
    void confirmerCreeLaDemandeAuNomDuClientLieSurLeCanalTelegram() {
        long chat = linkedChat("tg-erin");
        var prepared = telegram.prepare(chat, new BigDecimal("35000"), 48);

        CreditRequest created = telegram.confirm(chat, prepared.confirmationToken());

        assertEquals("tg-erin", created.getCustomerId());
        assertEquals(Channel.TELEGRAM, created.getChannel());
        assertEquals(CreditStatus.PENDING, created.getStatus());
        assertEquals(new BigDecimal("35000"), created.getAmount().stripTrailingZeros().setScale(0));
        assertEquals(1, credits.findByCustomerIdOrderByCreatedAtDesc("tg-erin").size());
    }

    @Test
    void laConfirmationNeFonctionneQuUneFois() {
        long chat = linkedChat("tg-frank");
        var prepared = telegram.prepare(chat, new BigDecimal("12000"), 12);
        telegram.confirm(chat, prepared.confirmationToken());

        assertThrows(IllegalArgumentException.class, () -> telegram.confirm(chat, prepared.confirmationToken()));
        assertEquals(1, credits.findByCustomerIdOrderByCreatedAtDesc("tg-frank").size());
    }

    @Test
    void unMauvaisJetonOuUnAutreChatNeCreeRien() {
        long chatA = linkedChat("tg-gina");
        long chatB = linkedChat("tg-hugo");
        var prepared = telegram.prepare(chatA, new BigDecimal("12000"), 12);

        assertThrows(IllegalArgumentException.class, () -> telegram.confirm(chatA, "mauvais-jeton"));
        assertThrows(IllegalArgumentException.class, () -> telegram.confirm(chatB, prepared.confirmationToken()));
        assertEquals(0, credits.findByCustomerIdOrderByCreatedAtDesc("tg-gina").size());
        assertEquals(0, credits.findByCustomerIdOrderByCreatedAtDesc("tg-hugo").size());
    }

    @Test
    void unAnnulationEmpecheLaConfirmation() {
        long chat = linkedChat("tg-iris");
        var prepared = telegram.prepare(chat, new BigDecimal("12000"), 12);

        telegram.cancel(chat);

        assertThrows(IllegalArgumentException.class, () -> telegram.confirm(chat, prepared.confirmationToken()));
        assertEquals(0, credits.findByCustomerIdOrderByCreatedAtDesc("tg-iris").size());
    }

    @Test
    void lesLimitesDeMontantEtDeDureeSontAppliquees() {
        long chat = linkedChat("tg-jack");

        assertThrows(IllegalArgumentException.class, () -> telegram.prepare(chat, new BigDecimal("50"), 24));
        assertThrows(IllegalArgumentException.class, () -> telegram.prepare(chat, new BigDecimal("20000"), 2));
        assertThrows(IllegalArgumentException.class, () -> telegram.prepare(chat, new BigDecimal("20000"), 999));
        assertThrows(IllegalArgumentException.class, () -> telegram.prepare(chat, null, 24));
    }

    @Test
    void lierUnNouveauChatRemplaceLAncienEtDelierRetireLaLiaison() {
        long ancien = linkedChat("tg-kim");
        long nouveau = linkedChat("tg-kim");

        assertTrue(telegram.customerOf(ancien).isEmpty());
        assertEquals("tg-kim", telegram.customerOf(nouveau).orElseThrow());

        telegram.unlink("tg-kim");
        assertTrue(telegram.customerOf(nouveau).isEmpty());
        assertFalse(telegram.isLinked("tg-kim"));
    }

    @Test
    void lesDemandesAfficheesSontCellesDuClientLie() {
        long chat = linkedChat("tg-lea");
        telegram.confirm(chat, telegram.prepare(chat, new BigDecimal("15000"), 24).confirmationToken());
        linkedChat("tg-max");

        var list = telegram.requestsOf(chat);

        assertEquals(1, list.size());
        assertEquals("tg-lea", list.get(0).getCustomerId());
    }
}
