package com.ownernote.estimate.domain;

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
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EstimateItem extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long estimateItemId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "estimate_id", nullable = false)
    private Estimate estimate;

    private Long catalogItemId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, precision = 10, scale = 1)
    private BigDecimal quantity;

    @Column(length = 20)
    private String unit;

    @Column(nullable = false)
    private Money unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VatType vatType;

    @Column(nullable = false)
    private int displayOrder;

    public static EstimateItem create(
            Long catalogItemId,
            String name,
            BigDecimal quantity,
            String unit,
            Money unitPrice,
            VatType vatType,
            int displayOrder
    ) {
        EstimateItem estimateItem = new EstimateItem();
        estimateItem.catalogItemId = catalogItemId;
        estimateItem.name = name;
        estimateItem.quantity = quantity;
        estimateItem.unit = unit;
        estimateItem.unitPrice = unitPrice;
        estimateItem.vatType = vatType;
        estimateItem.displayOrder = displayOrder;
        return estimateItem;
    }

    public Money calculateLineAmount() {
        return unitPrice.multiply(quantity);
    }

    void assignTo(Estimate estimate) {
        this.estimate = estimate;
    }
}
