package com.ownernote.estimate.domain;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.estimate.exception.EstimateErrorCode;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;

import java.math.BigDecimal;
import java.util.List;

/**
 * 품목별 부가세와 계약금 방식으로 계산한 견적 금액. 공급가액 + 세액 = 합계가 항상 성립한다.
 */
public record EstimateAmounts(
        Money supplyAmount,
        Money vatAmount,
        Money totalAmount,
        Money depositAmount
) {

    /** API 명세의 금액 최댓값. */
    private static final Money MAX_TOTAL_AMOUNT = new Money(9_007_199_254_740_991L);

    /**
     * 품목마다 공급가액과 세액을 계산해 1원 미만을 반올림한 뒤 모두 더한다.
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
        Money totalAmount;
        try {
            for (EstimateItem item : items) {
                Money lineAmount = item.calculateLineAmount();
                supplyAmount = supplyAmount.plus(item.getVatType().supplyAmountOf(lineAmount));
                vatAmount = vatAmount.plus(item.getVatType().vatAmountOf(lineAmount));
            }
            totalAmount = supplyAmount.plus(vatAmount);
        } catch (ArithmeticException exception) {
            // 저장할 수 있는 숫자 범위를 넘은 금액
            throw new BusinessException(EstimateErrorCode.INVALID_ESTIMATE);
        }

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
}
