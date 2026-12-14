package net.balmir.notificationservice;

import net.balmir.notificationservice.dto.DecisionEvent;
import net.balmir.notificationservice.repository.NotificationRepository;
import net.balmir.notificationservice.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class NotificationServiceTest {

    @Autowired NotificationService service;
    @Autowired NotificationRepository repository;
    @MockitoBean JwtDecoder jwtDecoder;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private static DecisionEvent event(String eventId, String customer, String status, String reason) {
        return new DecisionEvent(eventId, "CREDIT_REQUEST_DECIDED", "CR-20300101-ABCDEF", customer,
                new BigDecimal("10000"), 24, status, reason, Instant.parse("2030-01-01T10:00:00Z"));
    }

    @Test
    void uneDecisionCreeUneNotificationPourLeClient() {
        assertTrue(service.handleDecision(event("e1", "client-a", "REFUSED", "Revenus insuffisants")));

        var list = service.forCustomer("client-a");
        assertEquals(1, list.size());
        assertTrue(list.get(0).getMessage().contains("refusée"));
        assertTrue(list.get(0).getMessage().contains("Revenus insuffisants"));
        assertFalse(list.get(0).isRead());
    }

    @Test
    void unEvenementRejoueNeCreePasDeDoublon() {
        assertTrue(service.handleDecision(event("e2", "client-a", "ACCEPTED", "ok")));
        assertFalse(service.handleDecision(event("e2", "client-a", "ACCEPTED", "ok")));
        assertFalse(service.handleDecision(event("e2", "client-a", "ACCEPTED", "ok")));

        assertEquals(1, repository.count());
    }

    @Test
    void desEvenementsDifferentsCreentDesNotificationsDistinctes() {
        service.handleDecision(event("e3", "client-a", "ACCEPTED", "ok"));
        service.handleDecision(event("e4", "client-a", "REFUSED", "non"));

        assertEquals(2, service.forCustomer("client-a").size());
    }

    @Test
    void lesTraitementsParalleles_duMemeEvenementNeCreentQuUneNotification() throws Exception {
        var pool = Executors.newFixedThreadPool(8);
        try {
            var calls = IntStream.range(0, 8)
                    .<Callable<Boolean>>mapToObj(i -> () -> service.handleDecision(event("e5", "client-a", "ACCEPTED", "ok")))
                    .toList();
            long created = pool.invokeAll(calls).stream().filter(f -> {
                try { return f.get(); } catch (Exception e) { throw new RuntimeException(e); }
            }).count();

            assertEquals(1, created);
            assertEquals(1, repository.count());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void unEvenementIncompletEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> service.handleDecision(event(null, "client-a", "ACCEPTED", "ok")));
        assertThrows(IllegalArgumentException.class, () -> service.handleDecision(event("e6", " ", "ACCEPTED", "ok")));
        assertEquals(0, repository.count());
    }

    @Test
    void unClientNeVoitQueSesNotificationsEtPeutLesMarquerLues() {
        service.handleDecision(event("e7", "client-a", "ACCEPTED", "ok"));
        service.handleDecision(event("e8", "client-b", "REFUSED", "non"));
        Long idA = service.forCustomer("client-a").get(0).getId();

        assertEquals(1, service.unreadCount("client-a"));
        assertTrue(service.markRead(idA, "client-b").isEmpty(), "pas la notification d'un autre client");
        assertTrue(service.markRead(idA, "client-a").isPresent());
        assertEquals(0, service.unreadCount("client-a"));
        assertEquals(1, service.unreadCount("client-b"));
    }
}
