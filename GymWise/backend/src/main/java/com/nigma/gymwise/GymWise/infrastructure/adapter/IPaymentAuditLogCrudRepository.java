package com.nigma.gymwise.GymWise.infrastructure.adapter;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IPaymentAuditLogCrudRepository extends JpaRepository<PaymentAuditLogEntity, Long> {

    boolean existsByGatewayAndGatewayEventId(PaymentGateway gateway, String gatewayEventId);

    List<PaymentAuditLogEntity> findByTransactionIdOrderByCreatedAtAsc(Long transactionId);

    List<PaymentAuditLogEntity> findByCorrelationIdOrderByCreatedAtAsc(String correlationId);
}
