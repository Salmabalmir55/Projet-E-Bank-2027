package net.balmir.creditservice;

import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.exceptions.AlreadyDecidedException;
import net.balmir.creditservice.exceptions.CreditRequestNotFoundException;
import net.balmir.creditservice.service.CreditRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class CreditDecisionTest {

    @Autowired
    CreditRequestService service;

    private CreditRequest pending() {
        return service.submit("client-x", new BigDecimal("20000"), 36, Channel.ANGULAR);
    }

    @Test
    void leConseillerPeutAccepterEtLaDecisionEstConservee() {
        CreditRequest request = pending();

        service.decide(request.getReference(), CreditStatus.ACCEPTED, "Dossier complet", "conseiller-1");

        CreditRequest reloaded = service.getOwned(request.getReference(), "client-x");
        assertEquals(CreditStatus.ACCEPTED, reloaded.getStatus());
        assertEquals("Dossier complet", reloaded.getDecisionReason());
        assertEquals("conseiller-1", reloaded.getDecidedBy());
        assertNotNull(reloaded.getDecidedAt());
    }

    @Test
    void leConseillerPeutRefuserAvecUnMotif() {
        CreditRequest request = pending();

        service.decide(request.getReference(), CreditStatus.REFUSED, "Revenus insuffisants", "conseiller-1");

        CreditRequest reloaded = service.getOwned(request.getReference(), "client-x");
        assertEquals(CreditStatus.REFUSED, reloaded.getStatus());
        assertEquals("Revenus insuffisants", reloaded.getDecisionReason());
    }

    @Test
    void uneDemandeDejaTraiteeNePeutPlusEtreModifiee() {
        CreditRequest request = pending();
        service.decide(request.getReference(), CreditStatus.REFUSED, "Revenus insuffisants", "conseiller-1");

        assertThrows(AlreadyDecidedException.class,
                () -> service.decide(request.getReference(), CreditStatus.ACCEPTED, "Finalement oui", "conseiller-2"));

        assertEquals(CreditStatus.REFUSED, service.getOwned(request.getReference(), "client-x").getStatus());
    }

    @Test
    void pendingNEstPasUneDecisionValide() {
        CreditRequest request = pending();
        assertThrows(IllegalArgumentException.class,
                () -> service.decide(request.getReference(), CreditStatus.PENDING, "x", "conseiller-1"));
    }

    @Test
    void uneReferenceInconnueEstRefusee() {
        assertThrows(CreditRequestNotFoundException.class,
                () -> service.decide("CR-00000000-AAAAAA", CreditStatus.ACCEPTED, "x", "conseiller-1"));
    }

    @Test
    void laListeDuConseillerPeutEtreFiltreeParStatut() {
        CreditRequest a = pending();
        CreditRequest b = pending();
        service.decide(b.getReference(), CreditStatus.ACCEPTED, "ok", "conseiller-1");

        assertTrue(service.findAll(CreditStatus.PENDING).stream().anyMatch(r -> r.getReference().equals(a.getReference())));
        assertTrue(service.findAll(CreditStatus.PENDING).stream().noneMatch(r -> r.getReference().equals(b.getReference())));
        assertTrue(service.findAll(CreditStatus.ACCEPTED).stream().anyMatch(r -> r.getReference().equals(b.getReference())));
        assertTrue(service.findAll(null).size() >= 2);
    }
}
