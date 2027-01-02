package com.ownernote.invoice.domain;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.global.domain.Money;
import com.ownernote.invoice.exception.InvoiceErrorCode;

import java.util.List;

/**
 * 청구서로 저장하기 전에 계산한 금액 묶음. 발송과 미리보기가 같은 계산을 쓴다.
 */
public record InvoiceDraft(
        Money supplyAmount,
        Money vatAmount,
        Money totalAmount,
        Money paidAmountAtIssue,
        Money billingAmount,
        List<InvoiceAdjustment> adjustments
) {

    /**
     * 견적서 금액에 추가 항목을 더하고 차감 항목을 빼서 청구서 금액을 계산한다.
     * 청구금액이 음수이면 조정 금액이 잘못된 것으로 본다.
     */
    public static InvoiceDraft calculate(Estimate estimate, List<InvoiceAdjustment> adjustments, Money paidAmount) {
        Money supply = estimate.getSupplyAmount()
                .plus(Money.sum(adjustments.stream().map(InvoiceAdjustment::signedSupplyAmount).toList()));
                
        Money vat = estimate.getVatAmount()
                .plus(Money.sum(adjustments.stream().map(InvoiceAdjustment::signedVatAmount).toList()));
                
        Money total = supply.plus(vat);
        
        Money billing = total.minus(paidAmount);
        if (billing.isNegative()) {
            throw new BusinessException(
                    InvoiceErrorCode.INVALID_ADJUSTMENT,
                    "청구금액이 음수입니다. 합계: %d, 받은 돈: %d".formatted(total.amount(), paidAmount.amount()));
        }
        return new InvoiceDraft(supply, vat, total, paidAmount, billing, List.copyOf(adjustments));
    }

    /**
     * 빼는 금액. 차감 항목의 부가세 포함 금액을 모두 더한 값이다.
     */
    public Money deductionAmount() {
        return Money.sum(adjustments.stream()
                .filter(adjustment -> adjustment.getAdjustmentType() == AdjustmentType.DEDUCTION)
                .map(InvoiceAdjustment::getAmount)
                .toList());
    }
}
