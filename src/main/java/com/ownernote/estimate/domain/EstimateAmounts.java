package com.ownernote.estimate.domain;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.estimate.exception.EstimateErrorCode;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 품목별 부가세와 계약금 방식으로 계산한 견적 금액. 공급가액 + 세액 = 합계가 항상 성립한다.
 */
public record EstimateAmounts(
        Money supplyAmount,
        Money vatAmount,
        Money totalAmount,
        Money depositAmount
) {

    private static final BigDecimal VAT_RATE = new BigDecimal("0.1");
    private static final BigDecimal VAT_INCLUDED_RATE = new BigDecimal("1.1");

    /** API 명세의 금액 최댓값. */
    private static final Money MAX_TOTAL_AMOUNT = new Money(9_007_199_254_740_991L);

    /**
     * 부가세 유형이 같은 품목끼리 금액을 더해 세액을 계산한 뒤 모두 더한다.
     *
     * @param customDepositAmount 계약금 직접 입력(CUSTOM)일 때만 사용한다.
     */
    public static EstimateAmounts calculate(
            List<EstimateItem> items,
            DepositType depositType,
            Money customDepositAmount
    ) {
        Money supplyAmount = Money.ZERO;
        Money vatAmount = Money.ZERO;
        for (Map.Entry<VatType, Money> entry : sumByVatType(items).entrySet()) {
            Money itemsAmount = entry.getValue();
            Money supply = supplyAmountOf(entry.getKey(), itemsAmount);
            supplyAmount = supplyAmount.plus(supply);
            vatAmount = vatAmount.plus(vatAmountOf(entry.getKey(), itemsAmount, supply));
        }

        Money totalAmount = supplyAmount.plus(vatAmount);
        if (totalAmount.isGreaterThan(MAX_TOTAL_AMOUNT)) {
            throw new BusinessException(EstimateErrorCode.INVALID_ESTIMATE);
        }

        Money depositAmount = depositType == DepositType.CUSTOM
                ? customDepositAmount
                : totalAmount.multiply(depositType.getRatio());
        if (depositAmount.isGreaterThan(totalAmount)) {
            throw new BusinessException(
                    EstimateErrorCode.DEPOSIT_EXCEEDS_TOTAL,
                    List.of(new FieldError("depositAmount", FieldErrorCode.INVALID_VALUE)));
        }

        return new EstimateAmounts(supplyAmount, vatAmount, totalAmount, depositAmount);
    }

    private static Money supplyAmountOf(VatType vatType, Money itemsAmount) {
        return vatType == VatType.INCLUSIVE ? itemsAmount.divide(VAT_INCLUDED_RATE) : itemsAmount;
    }

    private static Money vatAmountOf(VatType vatType, Money itemsAmount, Money supplyAmount) {
        return switch (vatType) {
            case EXCLUSIVE -> supplyAmount.multiply(VAT_RATE);
            case INCLUSIVE -> itemsAmount.minus(supplyAmount);
            case NOT_APPLICABLE -> Money.ZERO;
        };
    }

    private static Map<VatType, Money> sumByVatType(List<EstimateItem> items) {
        Map<VatType, Money> sums = new EnumMap<>(VatType.class);
        try {
            items.forEach(item -> sums.merge(item.getVatType(), item.calculateLineAmount(), Money::plus));
        } catch (ArithmeticException exception) {
            // 저장할 수 있는 숫자 범위를 넘은 금액
            throw new BusinessException(EstimateErrorCode.INVALID_ESTIMATE);
        }
        // 세액을 더하다가 숫자 범위를 넘지 않도록 먼저 확인한다.
        if (sums.values().stream().anyMatch(sum -> sum.isGreaterThan(MAX_TOTAL_AMOUNT))) {
            throw new BusinessException(EstimateErrorCode.INVALID_ESTIMATE);
        }
        return sums;
    }
}
