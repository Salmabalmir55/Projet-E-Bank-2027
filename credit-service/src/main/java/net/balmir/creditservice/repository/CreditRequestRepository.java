package net.balmir.creditservice.repository;

import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    Optional<CreditRequest> findByReference(String reference);

    boolean existsByReference(String reference);

    List<CreditRequest> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    List<CreditRequest> findAllByOrderByCreatedAtDesc();

    List<CreditRequest> findByStatusOrderByCreatedAtDesc(CreditStatus status);
}
