package net.balmir.notificationservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.balmir.notificationservice.dto.DecisionEvent;
import net.balmir.notificationservice.entities.Notification;
import net.balmir.notificationservice.repository.NotificationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repository;

    /**
     * Cree la notification d'une decision. Idempotent: un evenement deja traite (meme eventId)
     * est ignore, que ce soit par la verification prealable ou, en cas de traitement
     * concurrent, par la contrainte d'unicite en base.
     *
     * @return true si une notification a ete creee, false si l'evenement etait un doublon
     */
    public boolean handleDecision(DecisionEvent event) {
        if (event == null || blank(event.eventId()) || blank(event.reference()) || blank(event.customerId())
                || blank(event.status())) {
            throw new IllegalArgumentException("Evenement de decision incomplet");
        }
        if (repository.existsByEventId(event.eventId())) {
            log.info("Evenement {} deja traite: ignore (rejeu)", event.eventId());
            return false;
        }
        try {
            repository.saveAndFlush(Notification.builder()
                    .eventId(event.eventId())
                    .customerId(event.customerId())
                    .reference(event.reference())
                    .decision(event.status())
                    .message(message(event))
                    .createdAt(event.occurredAt() != null ? event.occurredAt() : Instant.now())
                    .read(false)
                    .build());
            return true;
        } catch (DataIntegrityViolationException duplicate) {
            log.info("Evenement {} traite en parallele: ignore", event.eventId());
            return false;
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> forCustomer(String customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    @Transactional(readOnly = true)
    public long unreadCount(String customerId) {
        return repository.countByCustomerIdAndReadFalse(customerId);
    }

    /** Marque comme lue une notification du client; vide si elle n'existe pas ou n'est pas a lui. */
    @Transactional
    public Optional<Notification> markRead(Long id, String customerId) {
        return repository.findByIdAndCustomerId(id, customerId).map(n -> {
            n.setRead(true);
            return n;
        });
    }

    private static String message(DecisionEvent e) {
        String verdict = "ACCEPTED".equals(e.status()) ? "acceptée" : "refusée";
        String reason = blank(e.decisionReason()) ? "" : " Motif : " + e.decisionReason();
        return "Votre demande de crédit " + e.reference() + " a été " + verdict + "." + reason;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
