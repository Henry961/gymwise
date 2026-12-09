package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface IPaymentTransactionCrudRepository extends JpaRepository<PaymentTransactionEntity, Long> {

    Optional<PaymentTransactionEntity> findByPublicId(UUID publicId);

    Optional<PaymentTransactionEntity> findByReference(String reference);

    Optional<PaymentTransactionEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<PaymentTransactionEntity> findByGatewayAndGatewayTransactionId(PaymentGateway gateway, String gatewayTransactionId);

    List<PaymentTransactionEntity> findByStatusInAndExpiresAtBefore(Collection<PaymentStatus> statuses, Instant cutoff);

    List<PaymentTransactionEntity> findByUserIdOrderByCreatedAtDesc(Integer userId);

    List<PaymentTransactionEntity> findByCreatedAtBetweenOrderByCreatedAtDesc(Instant start, Instant end);
}
