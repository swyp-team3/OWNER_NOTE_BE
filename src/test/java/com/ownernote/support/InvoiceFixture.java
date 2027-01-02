package com.ownernote.support;

import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import com.ownernote.invoice.domain.AdjustmentType;
import com.ownernote.invoice.domain.Invoice;
import com.ownernote.invoice.domain.InvoiceAdjustment;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * 거래에 딸린 청구서와 조정 항목을 만든다.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class InvoiceFixture {

    public static Invoice invoice(Long dealId, InvoiceAdjustment... adjustments) {
        return Invoice.builder()
                .dealId(dealId)
                .invoiceNumber(UUID.randomUUID().toString().substring(0, 20))
                .adjustments(List.of(adjustments))
                .build();
    }

    public static InvoiceAdjustment addition(long amount) {
        return adjustment(AdjustmentType.ADDITION, amount);
    }

    public static InvoiceAdjustment deduction(long amount) {
        return adjustment(AdjustmentType.DEDUCTION, amount);
    }

    private static InvoiceAdjustment adjustment(AdjustmentType type, long amount) {
        return InvoiceAdjustment.builder()
                .adjustmentType(type)
                .title("조정")
                .vatType(VatType.NOT_APPLICABLE)
                .amount(new Money(amount))
                .build();
    }
}
