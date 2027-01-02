package com.ownernote.invoice.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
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

    @Column(length = 20)
    private String unit;

    private Money unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VatType vatType;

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
            String unit,
            Money unitPrice,
            VatType vatType,
            Money supplyAmount,
            Money vatAmount,
            Money amount
    ) {
        this.adjustmentType = adjustmentType;
        this.title = title;
        this.reason = reason;
        this.quantity = quantity;
        this.unit = unit;
        this.unitPrice = unitPrice;
        this.vatType = vatType;
        this.supplyAmount = supplyAmount;
        this.vatAmount = vatAmount;
        this.amount = amount;
    }

    /**
     * 수량과 단가를 곱한 품목 금액에서 부가세 유형에 따라 공급가액과 세액을 구한다.
     * 조정 금액은 공급가액과 세액을 더한 부가세 포함 금액이다.
     */
    public static InvoiceAdjustment create(
            AdjustmentType adjustmentType,
            String title,
            String reason,
            BigDecimal quantity,
            String unit,
            Money unitPrice,
            VatType vatType
    ) {
        Money lineAmount = unitPrice.multiply(quantity);
        Money supplyAmount = vatType.supplyAmountOf(lineAmount);
        Money vatAmount = vatType.vatAmountOf(lineAmount);
        return InvoiceAdjustment.builder()
                .adjustmentType(adjustmentType)
                .title(title)
                .reason(reason)
                .quantity(quantity)
                .unit(unit)
                .unitPrice(unitPrice)
                .vatType(vatType)
                .supplyAmount(supplyAmount)
                .vatAmount(vatAmount)
                .amount(supplyAmount.plus(vatAmount))
                .build();
    }

    void assignTo(Invoice invoice) {
        this.invoice = invoice;
    }

    /**
     * 청구서 금액에 더할 공급가액. 추가 항목은 양수, 차감 항목은 음수다.
     */
    public Money signedSupplyAmount() {
        return new Money(adjustmentType.getSign() * supplyAmount.amount());
    }

    /**
     * 청구서 금액에 더할 세액. 추가 항목은 양수, 차감 항목은 음수다.
     */
    public Money signedVatAmount() {
        return new Money(adjustmentType.getSign() * vatAmount.amount());
    }
}
