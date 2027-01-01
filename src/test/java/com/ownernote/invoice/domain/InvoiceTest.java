package com.ownernote.invoice.domain;

import com.ownernote.global.domain.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InvoiceTest {

    @Test
    @DisplayName("청구서를 만들면 조정 항목이 청구서에 연결된다")
    void createsInvoiceWithAdjustments() {
        InvoiceAdjustment adjustment = InvoiceAdjustment.builder()
                .adjustmentType(AdjustmentType.ADDITION)
                .amount(new Money(50_000))
                .build();

        Invoice invoice = Invoice.builder().adjustments(List.of(adjustment)).build();

        assertThat(invoice.getAdjustments()).containsExactly(adjustment);
        assertThat(adjustment.getInvoice()).isSameAs(invoice);
    }

    @Test
    @DisplayName("조정 항목 없이 청구서를 만들 수 있다")
    void createsInvoiceWithoutAdjustments() {
        Invoice invoice = Invoice.builder().build();

        assertThat(invoice.getAdjustments()).isEmpty();
    }
}
