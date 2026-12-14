package net.balmir.creditservice.service;

import lombok.RequiredArgsConstructor;
import net.balmir.creditservice.dto.DashboardStats;
import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.events.CreditEvent;
import net.balmir.creditservice.exceptions.AccessDeniedException;
import net.balmir.creditservice.exceptions.AlreadyDecidedException;
import net.balmir.creditservice.exceptions.CreditRequestNotFoundException;
import net.balmir.creditservice.repository.CreditRequestRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CreditRequestService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final DateTimeFormatter DAY = DateTimeFormatter.BASIC_ISO_DATE;

    /** Bornes ouvertes pour une periode non precisee. */
    private static final Instant MIN_DATE = Instant.parse("1970-01-01T00:00:00Z");
    private static final Instant MAX_DATE = Instant.parse("9999-12-31T00:00:00Z");

    private final CreditRequestRepository repository;
    private final ApplicationEventPublisher events;
    private final SecureRandom random = new SecureRandom();

    /** Enregistre une demande: statut PENDING et reference unique. */
    @Transactional
    public CreditRequest submit(String customerId, BigDecimal amount, int durationMonths, Channel channel) {
        CreditRequest request = CreditRequest.builder()
                .reference(newReference())
                .customerId(customerId)
                .amount(amount)
                .durationMonths(durationMonths)
                .status(CreditStatus.PENDING)
                .channel(channel)
                .createdAt(Instant.now())
                .build();
        CreditRequest saved = repository.save(request);
        events.publishEvent(CreditEvent.created(saved)); // envoye sur Kafka apres le commit
        return saved;
    }

    @Transactional(readOnly = true)
    public List<CreditRequest> findByCustomer(String customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    /** Renvoie la demande si elle appartient bien au client, sinon refuse l'acces. */
    @Transactional(readOnly = true)
    public CreditRequest getOwned(String reference, String customerId) {
        CreditRequest request = repository.findByReference(reference)
                .orElseThrow(() -> new CreditRequestNotFoundException(reference));
        if (!request.getCustomerId().equals(customerId)) {
            throw new AccessDeniedException("Cette demande ne vous appartient pas");
        }
        return request;
    }

    /** Liste des demandes pour le conseiller, eventuellement filtrees par statut. */
    @Transactional(readOnly = true)
    public List<CreditRequest> findAll(CreditStatus status) {
        return status == null
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status);
    }

    /**
     * Traite une demande en attente. La decision (ACCEPTED ou REFUSED) et son motif
     * sont conserves; une demande deja traitee ne peut plus etre modifiee.
     */
    @Transactional
    public CreditRequest decide(String reference, CreditStatus decision, String reason, String advisorId) {
        if (decision != CreditStatus.ACCEPTED && decision != CreditStatus.REFUSED) {
            throw new IllegalArgumentException("La decision doit etre ACCEPTED ou REFUSED");
        }
        CreditRequest request = repository.findByReference(reference)
                .orElseThrow(() -> new CreditRequestNotFoundException(reference));
        if (request.getStatus() != CreditStatus.PENDING) {
            throw new AlreadyDecidedException(reference);
        }
        request.setStatus(decision);
        request.setDecisionReason(reason);
        request.setDecidedBy(advisorId);
        request.setDecidedAt(Instant.now());
        CreditRequest saved = repository.save(request);
        events.publishEvent(CreditEvent.decided(saved)); // envoye sur Kafka apres le commit
        return saved;
    }

    /**
     * Statistiques sur les demandes deposees dans la periode [from, to[.
     * Delai moyen = moyenne (date de decision - date de depot) des demandes traitees.
     */
    @Transactional(readOnly = true)
    public DashboardStats dashboard(Instant from, Instant to) {
        if (from != null && to != null && !from.isBefore(to)) {
            throw new IllegalArgumentException("La date de debut doit preceder la date de fin");
        }
        List<CreditRequest> requests = repository.findCreatedBetween(
                from != null ? from : MIN_DATE, to != null ? to : MAX_DATE);
        long pending = requests.stream().filter(r -> r.getStatus() == CreditStatus.PENDING).count();
        long accepted = requests.stream().filter(r -> r.getStatus() == CreditStatus.ACCEPTED).count();
        long refused = requests.stream().filter(r -> r.getStatus() == CreditStatus.REFUSED).count();
        Double averageHours = requests.stream()
                .filter(r -> r.getDecidedAt() != null)
                .mapToDouble(r -> Duration.between(r.getCreatedAt(), r.getDecidedAt()).toMillis() / 3_600_000.0)
                .average()
                .stream().boxed().findFirst().orElse(null);
        return new DashboardStats(from, to, requests.size(), pending, accepted, refused, averageHours);
    }

    private String newReference() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder suffix = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                suffix.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            String reference = "CR-" + LocalDate.now(ZoneOffset.UTC).format(DAY) + "-" + suffix;
            if (!repository.existsByReference(reference)) {
                return reference;
            }
        }
        throw new IllegalStateException("Impossible de generer une reference unique");
    }
}
