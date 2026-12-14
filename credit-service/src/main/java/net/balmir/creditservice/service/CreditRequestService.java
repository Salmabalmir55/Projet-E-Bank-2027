package net.balmir.creditservice.service;

import lombok.RequiredArgsConstructor;
import net.balmir.creditservice.entities.Channel;
import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import net.balmir.creditservice.exceptions.AccessDeniedException;
import net.balmir.creditservice.exceptions.AlreadyDecidedException;
import net.balmir.creditservice.exceptions.CreditRequestNotFoundException;
import net.balmir.creditservice.repository.CreditRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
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

    private final CreditRequestRepository repository;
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
        return repository.save(request);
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
        return repository.save(request);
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
