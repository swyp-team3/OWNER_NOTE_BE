package com.ownernote.invoice.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Invoice extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long invoiceId;

    @Column(nullable = false, unique = true)
    private Long dealId;

    @Column(nullable = false, length = 20)
    private String invoiceNumber;

    private Money supplyAmount;

    private Money vatAmount;

    private Money totalAmount;

    private Money paidAmountAtIssue;

    private Money billingAmount;

    private LocalDate paymentDueDate;

    @Column(length = 1000)
    private String message;

    private LocalDateTime sendRequestedAt;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceAdjustment> adjustments = new ArrayList<>();

    @Builder
    private Invoice(
            Long dealId,
            String invoiceNumber,
            Money supplyAmount,
            Money vatAmount,
            Money totalAmount,
            Money paidAmountAtIssue,
            Money billingAmount,
            LocalDate paymentDueDate,
            String message,
            LocalDateTime sendRequestedAt,
            List<InvoiceAdjustment> adjustments
    ) {
        this.dealId = dealId;
        this.invoiceNumber = invoiceNumber;
        this.supplyAmount = supplyAmount;
        this.vatAmount = vatAmount;
        this.totalAmount = totalAmount;
        this.paidAmountAtIssue = paidAmountAtIssue;
        this.billingAmount = billingAmount;
        this.paymentDueDate = paymentDueDate;
        this.message = message;
        this.sendRequestedAt = sendRequestedAt;
        if (adjustments != null) {
            addAdjustments(adjustments);
        }
    }

    public List<InvoiceAdjustment> getAdjustments() {
        return Collections.unmodifiableList(adjustments);
    }

    private void addAdjustments(List<InvoiceAdjustment> adjustments) {
        adjustments.forEach(adjustment -> {
            adjustment.assignTo(this);
            this.adjustments.add(adjustment);
        });
    }
}
