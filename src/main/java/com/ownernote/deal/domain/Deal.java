package com.ownernote.deal.domain;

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

    private LocalDateTime paidAt;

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
}
