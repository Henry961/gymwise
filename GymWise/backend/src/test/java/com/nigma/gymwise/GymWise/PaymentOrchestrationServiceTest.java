package com.nigma.gymwise.GymWise;

import com.nigma.gymwise.GymWise.application.payment.PaymentGatewayFactory;
import com.nigma.gymwise.GymWise.application.payment.PaymentOrchestrationService;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentGateway;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentMethod;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentSecurityException;
import com.nigma.gymwise.GymWise.domain.model.payment.PaymentStatus;
import com.nigma.gymwise.GymWise.infrastructure.adapter.*;
import com.nigma.gymwise.GymWise.infrastructure.config.payment.PaymentGatewayProperties;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.CashPaymentCommand;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentInitiateResponse;
import com.nigma.gymwise.GymWise.infrastructure.dto.payment.PaymentOrderCommand;
import com.nigma.gymwise.GymWise.infrastructure.entity.PaymentEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import com.nigma.gymwise.GymWise.infrastructure.entity.payment.PaymentTransactionEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentOrchestrationServiceTest {

    @Mock
    private IPaymentTransactionCrudRepository transactionRepository;
    @Mock
    private IPaymentAuditLogCrudRepository auditLogRepository;
    @Mock
    private IPaymentCrudRepository paymentCrudRepository;
    @Mock
    private IUserMembershipCrudRepository userMembershipCrudRepository;
    @Mock
    private IUserCrudRepository userCrudRepository;
    @Mock
    private INotificationCrudRepository notificationRepository;
    @Mock
    private PaymentGatewayFactory gatewayFactory;
    @Mock
    private PaymentGatewayProperties properties;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private PaymentOrchestrationService service;

    @Test
    @DisplayName("Idempotencia: Si idempotencyKey ya existe con el mismo monto, retorna la transacción existente sin crear duplicados")
    void shouldReturnExistingTransactionOnIdempotentHit() {
        PaymentTransactionEntity existing = PaymentTransactionEntity.newPending()
                .userId(10)
                .gateway(PaymentGateway.WOMPI)
                .paymentMethod(PaymentMethod.PSE)
                .amountInCents(12000000L)
                .currency("COP")
                .customerEmail("socio@gymwise.com")
                .idempotencyKey("IDEMP-KEY-001")
                .timeToLive(Duration.ofMinutes(30))
                .build();
        existing.registerGatewayResponse("WOMPI-TX-99", "PENDING", "https://checkout.wompi.co/p/test");

        when(transactionRepository.findByIdempotencyKey("IDEMP-KEY-001")).thenReturn(Optional.of(existing));

        PaymentOrderCommand cmd = PaymentOrderCommand.builder()
                .userId(10)
                .gateway(PaymentGateway.WOMPI)
                .paymentMethod(PaymentMethod.PSE)
                .amountInCents(12000000L)
                .currency("COP")
                .customerEmail("socio@gymwise.com")
                .idempotencyKey("IDEMP-KEY-001")
                .build();

        PaymentInitiateResponse resp = service.initiateOrder(cmd);

        assertEquals(existing.getReference(), resp.reference());
        assertEquals(PaymentStatus.PENDING, resp.status());
        verify(transactionRepository, never()).saveAndFlush(any());
        verifyNoInteractions(gatewayFactory);
    }

    @Test
    @DisplayName("Seguridad: Si idempotencyKey se reutiliza con monto alterado, lanza PaymentSecurityException")
    void shouldThrowSecurityExceptionWhenIdempotencyKeyAmountTampered() {
        PaymentTransactionEntity existing = PaymentTransactionEntity.newPending()
                .userId(10)
                .gateway(PaymentGateway.WOMPI)
                .paymentMethod(PaymentMethod.PSE)
                .amountInCents(12000000L)
                .currency("COP")
                .customerEmail("socio@gymwise.com")
                .idempotencyKey("IDEMP-KEY-001")
                .timeToLive(Duration.ofMinutes(30))
                .build();

        when(transactionRepository.findByIdempotencyKey("IDEMP-KEY-001")).thenReturn(Optional.of(existing));

        PaymentOrderCommand tamperedCmd = PaymentOrderCommand.builder()
                .userId(10)
                .gateway(PaymentGateway.WOMPI)
                .paymentMethod(PaymentMethod.PSE)
                .amountInCents(1000L) // Monto manipulado
                .currency("COP")
                .customerEmail("socio@gymwise.com")
                .idempotencyKey("IDEMP-KEY-001")
                .build();

        assertThrows(PaymentSecurityException.class, () -> service.initiateOrder(tamperedCmd));
        verify(transactionRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Pago en caja: Actualiza la membresía existente del socio preservando su trainerId sin duplicar registros")
    void shouldUpdateExistingUserMembershipOnCashPayment() {
        UserMembershipEntity existingMembership = new UserMembershipEntity();
        existingMembership.setId(55);
        existingMembership.setUserId(10);
        existingMembership.setTypeMembershipId(2);
        existingMembership.setTrainerId(7); // Entrenador dedicado previamente asignado
        existingMembership.setActive(false);

        PaymentEntity savedPayment = new PaymentEntity();
        savedPayment.setId(99);

        when(userCrudRepository.findById(10)).thenReturn(Optional.empty());
        when(paymentCrudRepository.findByStatus("PENDING")).thenReturn(java.util.Collections.emptyList());
        when(paymentCrudRepository.saveAndFlush(any(PaymentEntity.class))).thenReturn(savedPayment);
        when(userMembershipCrudRepository.findByUserId(10)).thenReturn(Optional.of(existingMembership));
        when(userMembershipCrudRepository.saveAndFlush(any(UserMembershipEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.saveAndFlush(any(PaymentTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(transactionRepository.save(any(PaymentTransactionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CashPaymentCommand cashCmd = CashPaymentCommand.builder()
                .userId(10)
                .membershipId(3)
                .amountInCents(25000000L)
                .currency("COP")
                .paymentMethod("CASH")
                .notes("Renovación VIP en recepción")
                .build();

        PaymentTransactionEntity tx = service.recordCashPayment(cashCmd);

        assertEquals(PaymentStatus.APPROVED, tx.getStatus());

        ArgumentCaptor<UserMembershipEntity> mbsCaptor = ArgumentCaptor.forClass(UserMembershipEntity.class);
        verify(userMembershipCrudRepository).saveAndFlush(mbsCaptor.capture());
        UserMembershipEntity updatedMbs = mbsCaptor.getValue();

        assertEquals(55, updatedMbs.getId(), "Debe reutilizar el ID de membresía existente");
        assertEquals(7, updatedMbs.getTrainerId(), "Debe preservar el entrenador asignado");
        assertEquals(3, updatedMbs.getTypeMembershipId());
        assertTrue(updatedMbs.getActive());
    }
}

