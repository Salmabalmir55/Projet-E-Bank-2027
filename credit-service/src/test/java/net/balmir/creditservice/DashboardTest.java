package net.balmir.creditservice;

import net.balmir.creditservice.dto.DashboardStats;
import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.repository.CreditRequestRepository;
import net.balmir.creditservice.service.CreditRequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DashboardTest {

    @Autowired CreditRequestService service;
    @Autowired CreditRequestRepository repository;

    private static final Instant D1 = Instant.parse("2030-01-10T08:00:00Z");
    private static final Instant D2 = Instant.parse("2030-02-10T08:00:00Z");

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private CreditRequest at(Instant created, CreditStatus status, Long decisionAfterHours) {
        return repository.save(CreditRequest.builder()
                .reference("CR-T-" + System.nanoTime())
                .customerId("c").amount(new BigDecimal("5000")).durationMonths(12)
                .status(status).channel(Channel.ANGULAR).createdAt(created)
                .decidedAt(decisionAfterHours == null ? null : created.plus(decisionAfterHours, ChronoUnit.HOURS))
                .build());
    }

    @Test
    void compteLesDemandesParStatutEtCalculeLeDelaiMoyen() {
        at(D1, CreditStatus.PENDING, null);
        at(D1, CreditStatus.ACCEPTED, 2L);
        at(D1, CreditStatus.REFUSED, 4L);

        DashboardStats stats = service.dashboard(null, null);

        assertEquals(3, stats.total());
        assertEquals(1, stats.pending());
        assertEquals(1, stats.accepted());
        assertEquals(1, stats.refused());
        assertEquals(3.0, stats.averageDecisionDelayHours(), 0.001);
    }

    @Test
    void sansDemandeTraiteeLeDelaiMoyenEstAbsent() {
        at(D1, CreditStatus.PENDING, null);

        assertNull(service.dashboard(null, null).averageDecisionDelayHours());
    }

    @Test
    void leFiltreDePeriodeSeBaseSurLaDateDeDepot() {
        at(D1, CreditStatus.ACCEPTED, 1L);
        at(D2, CreditStatus.REFUSED, 5L);

        DashboardStats janvier = service.dashboard(Instant.parse("2030-01-01T00:00:00Z"), Instant.parse("2030-02-01T00:00:00Z"));
        assertEquals(1, janvier.total());
        assertEquals(1, janvier.accepted());
        assertEquals(1.0, janvier.averageDecisionDelayHours(), 0.001);

        DashboardStats fevrier = service.dashboard(Instant.parse("2030-02-01T00:00:00Z"), null);
        assertEquals(1, fevrier.refused());
        assertEquals(5.0, fevrier.averageDecisionDelayHours(), 0.001);
    }

    @Test
    void unePeriodeInverseeEstRefusee() {
        assertThrows(IllegalArgumentException.class, () -> service.dashboard(D2, D1));
    }
}
