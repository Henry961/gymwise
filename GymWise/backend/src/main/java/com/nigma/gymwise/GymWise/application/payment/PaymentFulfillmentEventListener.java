package com.nigma.gymwise.GymWise.application.payment;

import com.nigma.gymwise.GymWise.domain.model.payment.PaymentApprovedEvent;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IPaymentCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.adapter.IUserMembershipCrudRepository;
import com.nigma.gymwise.GymWise.infrastructure.entity.UserMembershipEntity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Decoupled event listener that fulfills gym business logic upon payment approval.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentFulfillmentEventListener {

    private final IPaymentCrudRepository paymentCrudRepository;
    private final IUserMembershipCrudRepository userMembershipCrudRepository;

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPaymentApproved(PaymentApprovedEvent event) {
        log.info("Handling PaymentApprovedEvent for reference: {}, userId: {}", event.reference(), event.userId());

        if (event.paymentId() != null) {
            paymentCrudRepository.findById(event.paymentId()).ifPresentOrElse(due -> {
                due.setStatus("PAID");
                due.setPaymentDate(LocalDateTime.now());
                paymentCrudRepository.save(due);
                log.info("Marked payment due [{}] as PAID for user [{}]", due.getId(), event.userId());
            }, () -> log.warn("Payment due [{}] not found for reference [{}]", event.paymentId(), event.reference()));
        }

        if (event.userId() != null) {
            UserMembershipEntity userMembership = userMembershipCrudRepository.findByUserId(event.userId())
                    .orElseGet(UserMembershipEntity::new);
            userMembership.setUserId(event.userId());
            if (event.membershipId() != null && event.membershipId() >= 1 && event.membershipId() <= 3) {
                userMembership.setTypeMembershipId(event.membershipId());
            } else if (userMembership.getTypeMembershipId() == null) {
                userMembership.setTypeMembershipId(1);
            }
            userMembership.setActive(true);
            int typeId = userMembership.getTypeMembershipId() != null ? userMembership.getTypeMembershipId() : 1;
            userMembership.setExpirationDate(typeId == 3 ? LocalDate.now().plusYears(1) : LocalDate.now().plusMonths(1));

            userMembershipCrudRepository.save(userMembership);
            log.info("Activated/renewed membership for user [{}] expiring at {}",
                    event.userId(), userMembership.getExpirationDate());
        }
    }
}
