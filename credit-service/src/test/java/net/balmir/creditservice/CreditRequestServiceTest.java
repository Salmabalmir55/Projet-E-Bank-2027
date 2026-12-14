package net.balmir.creditservice;

import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.exceptions.AccessDeniedException;
import net.balmir.creditservice.exceptions.CreditRequestNotFoundException;
import net.balmir.creditservice.service.CreditRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CreditRequestServiceTest {

    @Autowired
    CreditRequestService service;

    @Test
    void uneDemandeEnregistreeRecoitUneReferenceEtLeStatutEnAttente() {
        CreditRequest request = service.submit("client-a", new BigDecimal("25000"), 60, Channel.ANGULAR);

        assertNotNull(request.getId());
        assertTrue(request.getReference().matches("CR-\\d{8}-[A-Z0-9]{6}"));
        assertEquals(CreditStatus.PENDING, request.getStatus());
        assertEquals(Channel.ANGULAR, request.getChannel());
        assertNotNull(request.getCreatedAt());
    }

    @Test
    void deuxDemandesOntDesReferencesDistinctes() {
        CreditRequest first = service.submit("client-a", new BigDecimal("5000"), 12, Channel.ANGULAR);
        CreditRequest second = service.submit("client-a", new BigDecimal("5000"), 12, Channel.TELEGRAM);

        assertNotEquals(first.getReference(), second.getReference());
    }

    @Test
    void unClientNeVoitQueSesPropresDemandes() {
        service.submit("client-b", new BigDecimal("8000"), 24, Channel.ANGULAR);
        service.submit("client-c", new BigDecimal("9000"), 36, Channel.ANGULAR);

        List<CreditRequest> mine = service.findByCustomer("client-b");

        assertFalse(mine.isEmpty());
        assertTrue(mine.stream().allMatch(r -> r.getCustomerId().equals("client-b")));
    }

    @Test
    void unAutreClientNePeutPasConsulterLaDemande() {
        CreditRequest request = service.submit("client-d", new BigDecimal("12000"), 48, Channel.ANGULAR);

        assertEquals(request.getReference(), service.getOwned(request.getReference(), "client-d").getReference());
        assertThrows(AccessDeniedException.class, () -> service.getOwned(request.getReference(), "client-e"));
    }

    @Test
    void uneReferenceInconnueEstRefusee() {
        assertThrows(CreditRequestNotFoundException.class, () -> service.getOwned("CR-00000000-AAAAAA", "client-a"));
    }
}
