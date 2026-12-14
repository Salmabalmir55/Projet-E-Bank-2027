package net.balmir.creditservice.repository;

import net.balmir.creditservice.entities.CreditRequest;
import net.balmir.creditservice.entities.CreditStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {

    Optional<CreditRequest> findByReference(String reference);

    boolean existsByReference(String reference);

    List<CreditRequest> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    List<CreditRequest> findAllByOrderByCreatedAtDesc();

    List<CreditRequest> findByStatusOrderByCreatedAtDesc(CreditStatus status);

    /** Demandes deposees dans la periode [from, to[ (bornes obligatoires: PostgreSQL refuse un parametre null non type). */
    @Query("select r from CreditRequest r where r.createdAt >= :from and r.createdAt < :to")
    List<CreditRequest> findCreatedBetween(@Param("from") Instant from, @Param("to") Instant to);
}
