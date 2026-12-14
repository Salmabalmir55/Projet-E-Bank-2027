package net.balmir.notificationservice.repository;

import net.balmir.notificationservice.entities.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByEventId(String eventId);

    List<Notification> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    long countByCustomerIdAndReadFalse(String customerId);

    Optional<Notification> findByIdAndCustomerId(Long id, String customerId);
}
