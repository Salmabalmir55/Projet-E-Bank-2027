package net.balmir.creditservice.telegram;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

interface TelegramLinkRepository extends JpaRepository<TelegramLink, Long> {
    Optional<TelegramLink> findByCustomerId(String customerId);
}

interface TelegramLinkCodeRepository extends JpaRepository<TelegramLinkCode, String> {
    void deleteByExpiresAtBefore(Instant now);
}

interface PendingCreditRequestRepository extends JpaRepository<PendingCreditRequest, Long> {
}
