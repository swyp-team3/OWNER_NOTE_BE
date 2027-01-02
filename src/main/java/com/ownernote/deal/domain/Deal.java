package com.ownernote.deal.domain;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.deal.exception.DealErrorCode;
import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Deal extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long dealId;

    @Column(nullable = false)
    private Long businessId;

    private Long customerId;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DealStatus status;

    private LocalDate scheduledDate;

    private LocalDateTime confirmedAt;

    private LocalDateTime completedAt;

    @Column(nullable = false)
    private LocalDateTime statusChangedAt;

    @Column(nullable = false)
    private boolean invoiceSkipped;

    private LocalDate paymentDueDate;

    @Column(nullable = false, length = 64, unique = true)
    private String shareToken;

    public static Deal create(
            Long businessId,
            Long customerId,
            String name,
            LocalDate scheduledDate,
            LocalDate paymentDueDate,
            String shareToken,
            LocalDateTime statusChangedAt
    ) {
        Deal deal = new Deal();
        deal.businessId = businessId;
        deal.customerId = customerId;
        deal.name = name;
        deal.scheduledDate = scheduledDate;
        deal.paymentDueDate = paymentDueDate;
        deal.shareToken = shareToken;
        deal.status = DealStatus.ESTIMATE_SENT;
        deal.statusChangedAt = statusChangedAt;
        return deal;
    }

    public void viewEstimate(LocalDateTime viewedAt) {
        transitionTo(DealStatus.ESTIMATE_VIEWED, viewedAt);
    }

    public void confirmEstimate(LocalDateTime changedAt) {
        transitionTo(DealStatus.ESTIMATE_CONFIRMED, changedAt);
    }

    public void changeWorkSchedule(LocalDate scheduledDate) {
        if (status != DealStatus.ESTIMATE_CONFIRMED && status != DealStatus.WORK_IN_PROGRESS) {
            throw new BusinessException(
                    DealErrorCode.INVALID_DEAL_STATUS,
                    "작업 일정은 견적 확정 또는 작업 중 거래에서만 바꿀 수 있습니다. 현재 상태: %s".formatted(status));
        }
        if (this.scheduledDate != null) {
            throw new BusinessException(DealErrorCode.WORK_SCHEDULE_ALREADY_SET, "이미 작업 일정이 있습니다. 한 번 정한 일정은 바꿀 수 없습니다.");
        }
        this.scheduledDate = scheduledDate;
    }

    public void confirmWork(LocalDateTime confirmedAt) {
        transitionTo(DealStatus.WORK_IN_PROGRESS, confirmedAt);
        this.confirmedAt = confirmedAt;
    }

    public void completeWork(LocalDateTime completedAt) {
        transitionTo(DealStatus.WORK_COMPLETED, completedAt);
        this.completedAt = completedAt;
    }

    /**
     * 받을 돈이 남아 있으면 작업 완료로, 남아 있지 않으면 바로 입금 완료로 바꾼다.
     */
    public void completeWork(LocalDateTime completedAt, Money remainingAmount) {
        if (remainingAmount.isPositive()) {
            completeWork(completedAt);
            return;
        }
        completeWorkWithFullPayment(completedAt);
    }

    public void completeWorkWithFullPayment(LocalDateTime completedAt) {
        completeWork(completedAt);
        completePayment(completedAt);
    }

    /**
     * 청구서를 작성할 수 있는 거래인지 확인한다. 작업 완료 거래, 또는 청구서 없이 입금 완료가 된 거래만 작성할 수 있다.
     * 청구서를 건너뛴 거래는 입금 완료가 된 뒤에도 작성할 수 없다.
     */
    public void validateInvoiceable(boolean invoiceExists) {
        if (invoiceExists) {
            throw new BusinessException(DealErrorCode.INVOICE_ALREADY_ISSUED, "청구서는 한 번만 보낼 수 있습니다.");
        }
        if (invoiceSkipped) {
            throw new BusinessException(DealErrorCode.INVALID_DEAL_STATUS, "청구서를 건너뛴 거래는 청구서를 보낼 수 없습니다.");
        }
        if (status != DealStatus.WORK_COMPLETED && status != DealStatus.PAYMENT_COMPLETED) {
            throw new BusinessException(
                    DealErrorCode.INVALID_DEAL_STATUS,
                    "청구서는 작업 완료 또는 입금 완료 거래에서만 작성할 수 있습니다. 현재 상태: %s".formatted(status));
        }
    }

    /**
     * 청구서를 보낸다. 청구금액이 있으면 청구/입금대기로, 0원이면 받을 돈이 없으므로 입금 완료로 바꾼다.
     * 이미 입금 완료인 거래에 0원 청구서를 보내면 상태를 그대로 둔다.
     */
    public void sendInvoice(LocalDateTime changedAt, Money billingAmount) {
        if (invoiceSkipped) {
            throw new BusinessException(DealErrorCode.INVALID_DEAL_STATUS, "청구서를 건너뛴 거래는 청구서를 보낼 수 없습니다.");
        }
        if (status != DealStatus.WORK_COMPLETED && status != DealStatus.PAYMENT_COMPLETED) {
            throw new BusinessException(
                    DealErrorCode.INVALID_DEAL_STATUS,
                    "청구서는 작업 완료 또는 입금 완료 거래에서만 보낼 수 있습니다. 현재 상태: %s".formatted(status));
        }
        if (billingAmount.isPositive()) {
            transitionTo(DealStatus.PAYMENT_PENDING, changedAt);
            return;
        }
        if (status == DealStatus.WORK_COMPLETED) {
            transitionTo(DealStatus.PAYMENT_COMPLETED, changedAt);
        }
    }

    /**
     * 입금 예정일을 바꾼다. 지난 날짜는 받을 수 없고, null이면 입금 예정일을 해제한다.
     */
    public void changePaymentDueDate(LocalDate paymentDueDate, LocalDate today) {
        validatePaymentDueDate(paymentDueDate, today);
        this.paymentDueDate = paymentDueDate;
    }

    /**
     * 입금 예정일로 정할 수 있는 날짜인지 확인한다. 거래는 바꾸지 않는다.
     */
    public static void validatePaymentDueDate(LocalDate paymentDueDate, LocalDate today) {
        if (paymentDueDate != null && paymentDueDate.isBefore(today)) {
            throw new BusinessException(
                    DealErrorCode.PAST_DUE_DATE,
                    List.of(new FieldError("paymentDueDate", FieldErrorCode.INVALID_VALUE)));
        }
    }

    public void skipInvoice(LocalDateTime changedAt) {
        if (status != DealStatus.WORK_COMPLETED) {
            throw new BusinessException(
                    DealErrorCode.INVALID_DEAL_STATUS,
                    "청구 건너뛰기는 작업 완료 상태에서만 할 수 있습니다. 현재 상태: %s".formatted(status));
        }
        transitionTo(DealStatus.PAYMENT_PENDING, changedAt);
        this.invoiceSkipped = true;
    }

    public void completePayment(LocalDateTime changedAt) {
        transitionTo(DealStatus.PAYMENT_COMPLETED, changedAt);
    }

    private void transitionTo(DealStatus target, LocalDateTime changedAt) {
        if (!status.canTransitionTo(target)) {
            throw new BusinessException(
                    DealErrorCode.INVALID_DEAL_STATUS,
                    "거래 상태를 %s에서 %s(으)로 바꿀 수 없습니다.".formatted(status, target));
        }
        this.status = target;
        this.statusChangedAt = changedAt;
    }
}
