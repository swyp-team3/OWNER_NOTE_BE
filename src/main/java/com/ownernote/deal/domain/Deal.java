package com.ownernote.deal.domain;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.deal.exception.DealErrorCode;
import com.ownernote.global.domain.BaseTimeEntity;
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

    private LocalDateTime scheduledAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime completedAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private InvoiceAction invoiceAction;

    private LocalDate paymentDueDate;

    @Column(nullable = false, length = 64, unique = true)
    private String shareToken;

    public static Deal create(
            Long businessId,
            Long customerId,
            String name,
            LocalDateTime scheduledAt,
            LocalDate paymentDueDate,
            String shareToken
    ) {
        Deal deal = new Deal();
        deal.businessId = businessId;
        deal.customerId = customerId;
        deal.name = name;
        deal.scheduledAt = scheduledAt;
        deal.paymentDueDate = paymentDueDate;
        deal.shareToken = shareToken;
        deal.status = DealStatus.ESTIMATE_SENT;
        return deal;
    }

    public void confirmEstimate() {
        transitionTo(DealStatus.ESTIMATE_CONFIRMED);
    }

    public void confirmWork(LocalDateTime confirmedAt) {
        transitionTo(DealStatus.WORK_IN_PROGRESS);
        this.confirmedAt = confirmedAt;
    }

    public void completeWork(LocalDateTime completedAt) {
        transitionTo(DealStatus.WORK_COMPLETED);
        this.completedAt = completedAt;
    }

    public void sendInvoice() {
        if (invoiceAction == InvoiceAction.SENT) {
            throw new BusinessException(DealErrorCode.INVOICE_ALREADY_ISSUED, "청구서는 한 번만 보낼 수 있습니다.");
        }
        transitionTo(DealStatus.PAYMENT_PENDING);
        this.invoiceAction = InvoiceAction.SENT;
    }

    public void skipInvoice() {
        if (status != DealStatus.WORK_COMPLETED) {
            throw new BusinessException(
                    DealErrorCode.INVALID_DEAL_STATUS,
                    "청구 건너뛰기는 작업 완료 상태에서만 할 수 있습니다. 현재 상태: %s".formatted(status));
        }
        transitionTo(DealStatus.PAYMENT_PENDING);
        this.invoiceAction = InvoiceAction.SKIPPED;
    }

    public void completePayment() {
        transitionTo(DealStatus.PAYMENT_COMPLETED);
    }

    private void transitionTo(DealStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new BusinessException(
                    DealErrorCode.INVALID_DEAL_STATUS,
                    "거래 상태를 %s에서 %s(으)로 바꿀 수 없습니다.".formatted(status, target));
        }
        this.status = target;
    }
}
