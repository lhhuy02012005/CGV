package com.cgv.paymentservice.repository;

import com.cgv.paymentservice.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Payment> {
    Optional<Payment> findByTransactionId(String transactionId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Payment p where p.transactionId = :transactionId")
    Optional<Payment> findByTransactionIdForUpdate(@org.springframework.data.repository.query.Param("transactionId") String transactionId);
    Optional<Payment> findFirstByBookingIdOrderByCreatedAtDesc(UUID bookingId);

    java.util.List<Payment> findTop100ByProviderAndStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
            String provider, com.cgv.paymentservice.enums.PaymentStatus status, java.time.Instant createdBefore);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
}
