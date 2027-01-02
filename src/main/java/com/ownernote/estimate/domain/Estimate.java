package com.ownernote.estimate.domain;

import com.ownernote.business.domain.BankCode;
import com.ownernote.customer.domain.CustomerType;
import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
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
public class Estimate extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long estimateId;

    @Column(nullable = false)
    private Long dealId;

    @Column(nullable = false, length = 20)
    private String estimateNumber;

    @Column(nullable = false, length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstimateStatus status;

    @Column(nullable = false, length = 100)
    private String supplierName;

    @Column(nullable = false, length = 20)
    private String supplierPhone;

    @Column(length = 12)
    private String supplierRegistrationNumber;

    @Column(nullable = false, length = 100)
    private String supplierRepresentativeName;

    @Column(nullable = false)
    private String supplierBusinessAddress;

    @Column(length = 100)
    private String supplierBusinessType;

    @Column(length = 100)
    private String supplierBusinessCategory;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private BankCode bank;

    @Column(nullable = false, length = 50)
    private String accountNumber;

    @Column(nullable = false, length = 100)
    private String accountHolder;

    @Column(length = 100)
    private String customerName;

    @Column(length = 20)
    private String customerPhone;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CustomerType customerType;

    @Column(length = 100)
    private String customerCompanyName;

    @Column(length = 12)
    private String customerRegistrationNumber;

    private String workAddress;

    private LocalDate scheduledDate;

    @Column(nullable = false)
    private Money supplyAmount;

    @Column(nullable = false)
    private Money vatAmount;

    @Column(nullable = false)
    private Money totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DepositType depositType;

    @Column(nullable = false)
    private Money depositAmount;

    private LocalDate paymentDueDate;

    @Column(length = 1000)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private AcceptedBy acceptedBy;

    private LocalDateTime acceptedAt;

    private LocalDateTime canceledAt;

    @Getter(AccessLevel.NONE)
    @OrderBy("displayOrder")
    @OneToMany(mappedBy = "estimate", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EstimateItem> items = new ArrayList<>();

    @Builder
    private Estimate(
            Long dealId,
            String estimateNumber,
            String title,
            String supplierName,
            String supplierPhone,
            String supplierRegistrationNumber,
            String supplierRepresentativeName,
            String supplierBusinessAddress,
            String supplierBusinessType,
            String supplierBusinessCategory,
            BankCode bank,
            String accountNumber,
            String accountHolder,
            String customerName,
            String customerPhone,
            CustomerType customerType,
            String customerCompanyName,
            String customerRegistrationNumber,
            String workAddress,
            LocalDate scheduledDate,
            Money supplyAmount,
            Money vatAmount,
            Money totalAmount,
            DepositType depositType,
            Money depositAmount,
            LocalDate paymentDueDate,
            String message,
            List<EstimateItem> items
    ) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("견적서에는 품목이 1개 이상 있어야 합니다.");
        }
        this.dealId = dealId;
        this.estimateNumber = estimateNumber;
        this.title = title;
        this.supplierName = supplierName;
        this.supplierPhone = supplierPhone;
        this.supplierRegistrationNumber = supplierRegistrationNumber;
        this.supplierRepresentativeName = supplierRepresentativeName;
        this.supplierBusinessAddress = supplierBusinessAddress;
        this.supplierBusinessType = supplierBusinessType;
        this.supplierBusinessCategory = supplierBusinessCategory;
        this.bank = bank;
        this.accountNumber = accountNumber;
        this.accountHolder = accountHolder;
        this.customerName = customerName;
        this.customerPhone = customerPhone;
        this.customerType = customerType;
        this.customerCompanyName = customerCompanyName;
        this.customerRegistrationNumber = customerRegistrationNumber;
        this.workAddress = workAddress;
        this.scheduledDate = scheduledDate;
        this.supplyAmount = supplyAmount;
        this.vatAmount = vatAmount;
        this.totalAmount = totalAmount;
        this.depositType = depositType;
        this.depositAmount = depositAmount;
        this.paymentDueDate = paymentDueDate;
        this.message = message;
        this.status = EstimateStatus.SENT;
        addItems(items);
    }

    /**
     * 남은 돈 = 견적서 합계 + 추가 금액 − 차감 금액 − 이미 받은 돈. 조정 금액은 추가를 더하고 차감을 뺀 값이다.
     */
    public static Money remainingAmount(Money totalAmount, Money adjustmentAmount, Money receivedAmount) {
        return totalAmount.plus(adjustmentAmount).minus(receivedAmount);
    }

    public Money remainingAmount(Money adjustmentAmount, Money receivedAmount) {
        return remainingAmount(totalAmount, adjustmentAmount, receivedAmount);
    }

    public List<EstimateItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    private void addItems(List<EstimateItem> items) {
        items.forEach(item -> {
            item.assignTo(this);
            this.items.add(item);
        });
    }
}
