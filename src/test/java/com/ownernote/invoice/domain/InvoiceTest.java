package com.ownernote.invoice.domain;

import com.ownernote.estimate.domain.Estimate;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import com.ownernote.support.EstimateFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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

    @Test
    @DisplayName("계산한 금액으로 청구서를 발행하면 금액과 조정 항목, 메시지를 그대로 담는다")
    void issuesInvoiceFromDraft() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 727_273, 72_727);
        InvoiceAdjustment addition = InvoiceAdjustment.create(
                AdjustmentType.ADDITION, "전원 배선 교체", null, BigDecimal.ONE, null, new Money(50_000), VatType.INCLUSIVE);
        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(addition), new Money(300_000));
        LocalDateTime sendRequestedAt = LocalDateTime.of(2026, 12, 28, 16, 10);

        Invoice invoice = Invoice.issue(301L, "I-20261228-301", draft, "배선 교체 비용이 추가되었습니다.", sendRequestedAt);

        assertThat(invoice.getDealId()).isEqualTo(301L);
        assertThat(invoice.getInvoiceNumber()).isEqualTo("I-20261228-301");
        assertThat(invoice.getSupplyAmount()).isEqualTo(new Money(772_728));
        assertThat(invoice.getVatAmount()).isEqualTo(new Money(77_272));
        assertThat(invoice.getTotalAmount()).isEqualTo(new Money(850_000));
        assertThat(invoice.getPaidAmountAtIssue()).isEqualTo(new Money(300_000));
        assertThat(invoice.getBillingAmount()).isEqualTo(new Money(550_000));
        assertThat(invoice.getMessage()).isEqualTo("배선 교체 비용이 추가되었습니다.");
        assertThat(invoice.getSendRequestedAt()).isEqualTo(sendRequestedAt);
        assertThat(invoice.getAdjustments()).containsExactly(addition);
        assertThat(addition.getInvoice()).isSameAs(invoice);
    }

    @Test
    @DisplayName("청구서 합계는 공급가액과 세액을 더한 금액이다")
    void totalAmountIsSupplyPlusVat() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 727_273, 72_727);
        InvoiceAdjustment addition = InvoiceAdjustment.create(
                AdjustmentType.ADDITION, "조정", null, BigDecimal.ONE, null, new Money(33_333), VatType.INCLUSIVE);
        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(addition), Money.ZERO);

        Invoice invoice = Invoice.issue(1L, "I-20261228-1", draft, null, LocalDateTime.of(2026, 12, 28, 10, 0));

        assertThat(invoice.getTotalAmount()).isEqualTo(invoice.getSupplyAmount().plus(invoice.getVatAmount()));
    }

    @Test
    @DisplayName("청구금액이 0원이어도 청구서를 발행한다")
    void issuesInvoiceWithZeroBillingAmount() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);
        InvoiceAdjustment deduction = InvoiceAdjustment.create(
                AdjustmentType.DEDUCTION, "할인", null, BigDecimal.ONE, null, new Money(500_000), VatType.NOT_APPLICABLE);
        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(deduction), new Money(300_000));

        Invoice invoice = Invoice.issue(1L, "I-20261228-1", draft, null, LocalDateTime.of(2026, 12, 28, 10, 0));

        assertThat(invoice.getBillingAmount()).isEqualTo(Money.ZERO);
        assertThat(invoice.getAdjustments()).containsExactly(deduction);
    }

    @Test
    @DisplayName("청구서 번호는 발송일과 거래 ID로 만든다")
    void createsInvoiceNumberFromIssuedDateAndDealId() {
        assertThat(Invoice.numberOf(LocalDate.of(2026, 12, 28), 301L)).isEqualTo("I-20261228-301");
    }

    @Test
    @DisplayName("거래 ID가 9자리여도 청구서 번호는 20자 안에 들어간다")
    void invoiceNumberFitsColumnLength() {
        String number = Invoice.numberOf(LocalDate.of(2026, 12, 28), 999_999_999L);

        assertThat(number).hasSizeLessThanOrEqualTo(20);
    }
}
