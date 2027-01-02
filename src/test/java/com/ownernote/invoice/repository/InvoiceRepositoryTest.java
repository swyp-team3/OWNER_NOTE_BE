package com.ownernote.invoice.repository;

import com.ownernote.invoice.domain.AdjustmentType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static com.ownernote.support.InvoiceFixture.addition;
import static com.ownernote.support.InvoiceFixture.deduction;
import static com.ownernote.support.InvoiceFixture.invoice;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
class InvoiceRepositoryTest {

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Nested
    @DisplayName("거래별 조정 항목 조회")
    class FindAdjustmentsByDealIds {

        @Test
        @DisplayName("지정한 거래의 조정 항목을 유형과 금액과 함께 조회하고 다른 거래의 항목은 제외한다")
        void findsAdjustmentsOfGivenDealsOnly() {
            invoiceRepository.save(invoice(1L, addition(30_000), deduction(10_000)));
            invoiceRepository.save(invoice(2L, addition(5_000)));
            invoiceRepository.save(invoice(3L, addition(999_000)));

            var rows = invoiceRepository.findAdjustmentsByDealIds(List.of(1L, 2L));

            assertThat(rows).extracting(InvoiceAdjustmentRow::getDealId, InvoiceAdjustmentRow::getAdjustmentType, row -> row.getAmount().amount())
                    .containsExactlyInAnyOrder(
                            tuple(1L, AdjustmentType.ADDITION, 30_000L),
                            tuple(1L, AdjustmentType.DEDUCTION, 10_000L),
                            tuple(2L, AdjustmentType.ADDITION, 5_000L));
        }

        @Test
        @DisplayName("조정 항목이 없는 청구서는 조회하지 않는다")
        void skipsInvoiceWithoutAdjustments() {
            invoiceRepository.save(invoice(1L));

            assertThat(invoiceRepository.findAdjustmentsByDealIds(List.of(1L))).isEmpty();
        }
    }

    @Nested
    @DisplayName("거래의 청구서 존재 확인")
    class ExistsByDealId {

        @Test
        @DisplayName("해당 거래의 청구서가 있을 때만 true다")
        void existsOnlyForDealWithInvoice() {
            invoiceRepository.save(invoice(1L));

            assertThat(invoiceRepository.existsByDealId(1L)).isTrue();
            assertThat(invoiceRepository.existsByDealId(2L)).isFalse();
        }
    }
}
