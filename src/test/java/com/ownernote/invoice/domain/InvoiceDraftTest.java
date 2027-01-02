package com.ownernote.invoice.domain;

import com.ownernote.common.exception.BusinessException;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import com.ownernote.invoice.exception.InvoiceErrorCode;
import com.ownernote.support.EstimateFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvoiceDraftTest {

    @Test
    @DisplayName("견적서 금액에 추가 항목을 더하고 받은 돈을 빼서 청구금액을 계산한다")
    void calculatesBillingAmountWithAddition() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 727_273, 72_727);
        InvoiceAdjustment addition = adjustment(AdjustmentType.ADDITION, 50_000, VatType.INCLUSIVE);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(addition), new Money(300_000));

        assertThat(draft.supplyAmount()).isEqualTo(new Money(772_728));
        assertThat(draft.vatAmount()).isEqualTo(new Money(77_272));
        assertThat(draft.totalAmount()).isEqualTo(new Money(850_000));
        assertThat(draft.paidAmountAtIssue()).isEqualTo(new Money(300_000));
        assertThat(draft.billingAmount()).isEqualTo(new Money(550_000));
        assertThat(draft.adjustments()).containsExactly(addition);
    }

    @Test
    @DisplayName("조정 항목이 없으면 견적서 합계에서 받은 돈을 뺀 금액이 청구금액이다")
    void calculatesBillingAmountWithoutAdjustments() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(), new Money(300_000));

        assertThat(draft.totalAmount()).isEqualTo(new Money(800_000));
        assertThat(draft.billingAmount()).isEqualTo(new Money(500_000));
    }

    @Test
    @DisplayName("차감 항목은 공급가액, 세액, 합계에서 각각 뺀다")
    void subtractsDeductionFromEachAmount() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 909_091, 90_909);
        InvoiceAdjustment addition = adjustment(AdjustmentType.ADDITION, 11_000, VatType.INCLUSIVE);
        InvoiceAdjustment deduction = adjustment(AdjustmentType.DEDUCTION, 5_500, VatType.INCLUSIVE);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(addition, deduction), Money.ZERO);

        assertThat(draft.supplyAmount()).isEqualTo(new Money(914_091));
        assertThat(draft.vatAmount()).isEqualTo(new Money(91_409));
        assertThat(draft.totalAmount()).isEqualTo(new Money(1_005_500));
        assertThat(draft.billingAmount()).isEqualTo(new Money(1_005_500));
    }

    @Test
    @DisplayName("합계는 항상 공급가액과 세액을 더한 금액이다")
    void totalAmountIsSupplyPlusVat() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 727_273, 72_727);
        InvoiceAdjustment addition = adjustment(AdjustmentType.ADDITION, 33_333, VatType.INCLUSIVE);
        InvoiceAdjustment deduction = adjustment(AdjustmentType.DEDUCTION, 7_777, VatType.INCLUSIVE);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(addition, deduction), new Money(100_000));

        assertThat(draft.totalAmount()).isEqualTo(draft.supplyAmount().plus(draft.vatAmount()));
        assertThat(draft.billingAmount()).isEqualTo(draft.totalAmount().minus(draft.paidAmountAtIssue()));
    }

    @Test
    @DisplayName("전액을 받은 뒤 추가 항목만 청구하면 추가 금액이 청구금액이다")
    void billsOnlyAdditionAfterFullPayment() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);
        InvoiceAdjustment addition = adjustment(AdjustmentType.ADDITION, 50_000, VatType.NOT_APPLICABLE);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(addition), new Money(800_000));

        assertThat(draft.billingAmount()).isEqualTo(new Money(50_000));
    }

    @Test
    @DisplayName("차감으로 청구금액이 0원이 되어도 계산할 수 있다")
    void allowsZeroBillingAmount() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);
        InvoiceAdjustment deduction = adjustment(AdjustmentType.DEDUCTION, 500_000, VatType.NOT_APPLICABLE);

        assertThatCode(() -> {
            InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(deduction), new Money(300_000));

            assertThat(draft.totalAmount()).isEqualTo(new Money(300_000));
            assertThat(draft.billingAmount()).isEqualTo(Money.ZERO);
        }).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("차감이 받을 돈보다 커서 청구금액이 음수가 되면 INVALID_ADJUSTMENT로 거절한다")
    void rejectsNegativeBillingAmount() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);
        InvoiceAdjustment deduction = adjustment(AdjustmentType.DEDUCTION, 600_000, VatType.NOT_APPLICABLE);

        assertThatThrownBy(() -> InvoiceDraft.calculate(estimate, List.of(deduction), new Money(300_000)))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(InvoiceErrorCode.INVALID_ADJUSTMENT));
    }

    @Test
    @DisplayName("부가세 별도 추가 항목은 세액을 더한 금액이 합계에 반영된다")
    void addsVatOfExclusiveAddition() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);
        InvoiceAdjustment addition = adjustment(AdjustmentType.ADDITION, 50_000, VatType.EXCLUSIVE);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(addition), new Money(300_000));

        assertThat(draft.supplyAmount()).isEqualTo(new Money(850_000));
        assertThat(draft.vatAmount()).isEqualTo(new Money(5_000));
        assertThat(draft.totalAmount()).isEqualTo(new Money(855_000));
        assertThat(draft.billingAmount()).isEqualTo(new Money(555_000));
    }

    @Test
    @DisplayName("부가세 유형이 다른 조정 항목을 섞어도 항목마다 계산해 더하고 뺀다")
    void calculatesEachAdjustmentByItsOwnVatType() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 727_273, 72_727);
        InvoiceAdjustment inclusive = adjustment(AdjustmentType.ADDITION, 50_000, VatType.INCLUSIVE);
        InvoiceAdjustment exclusive = adjustment(AdjustmentType.ADDITION, 10_000, VatType.EXCLUSIVE);
        InvoiceAdjustment notApplicable = adjustment(AdjustmentType.DEDUCTION, 5_000, VatType.NOT_APPLICABLE);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(inclusive, exclusive, notApplicable), Money.ZERO);

        assertThat(draft.supplyAmount()).isEqualTo(new Money(777_728));
        assertThat(draft.vatAmount()).isEqualTo(new Money(78_272));
        assertThat(draft.totalAmount()).isEqualTo(new Money(856_000));
    }

    @Test
    @DisplayName("빼는 금액은 차감 항목의 부가세 포함 금액만 더한 값이다")
    void sumsOnlyDeductionAmounts() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);
        InvoiceAdjustment addition = adjustment(AdjustmentType.ADDITION, 30_000, VatType.NOT_APPLICABLE);
        InvoiceAdjustment smallDeduction = adjustment(AdjustmentType.DEDUCTION, 5_000, VatType.NOT_APPLICABLE);
        InvoiceAdjustment exclusiveDeduction = adjustment(AdjustmentType.DEDUCTION, 10_000, VatType.EXCLUSIVE);

        InvoiceDraft draft = InvoiceDraft.calculate(
                estimate, List.of(addition, smallDeduction, exclusiveDeduction), Money.ZERO);

        assertThat(draft.deductionAmount()).isEqualTo(new Money(16_000));
    }

    @Test
    @DisplayName("차감 항목이 없으면 빼는 금액은 0원이다")
    void hasZeroDeductionAmountWithoutDeductions() {
        Estimate estimate = EstimateFixture.estimateWithVat(1L, 800_000, 0);

        InvoiceDraft draft = InvoiceDraft.calculate(estimate, List.of(), Money.ZERO);

        assertThat(draft.deductionAmount()).isEqualTo(Money.ZERO);
    }

    private static InvoiceAdjustment adjustment(AdjustmentType type, long unitPrice, VatType vatType) {
        return InvoiceAdjustment.create(type, "조정", null, BigDecimal.ONE, null, new Money(unitPrice), vatType);
    }
}
