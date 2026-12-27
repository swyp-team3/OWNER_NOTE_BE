package com.ownernote.invoice.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InvoiceAdjustment extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long invoiceAdjustmentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AdjustmentType adjustmentType;

    @Column(length = 100)
    private String title;

    @Column(length = 500)
    private String reason;

    @Column(precision = 10, scale = 1)
    private BigDecimal quantity;

    private Money unitPrice;

    private Money supplyAmount;

    private Money vatAmount;

    @Column(nullable = false)
    private Money amount;

    @Builder
    private InvoiceAdjustment(
            AdjustmentType adjustmentType,
            String title,
            String reason,
            BigDecimal quantity,
            Money unitPrice,
            Money supplyAmount,
            Money vatAmount,
            Money amount
    ) {
        this.adjustmentType = adjustmentType;
        this.title = title;
        this.reason = reason;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.supplyAmount = supplyAmount;
        this.vatAmount = vatAmount;
        this.amount = amount;
    }

    void assignTo(Invoice invoice) {
        this.invoice = invoice;
    }
}
