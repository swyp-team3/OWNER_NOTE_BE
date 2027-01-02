package com.ownernote.payment.repository;

import com.ownernote.global.domain.Money;
import com.ownernote.payment.domain.Payment;
import com.ownernote.payment.domain.PaymentMethod;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
class PaymentRepositoryTest {

    @Autowired
    private PaymentRepository paymentRepository;

    @Nested
    @DisplayName("거래별 입금 금액 조회")
    class FindAmountsByDealIds {

        @Test
        @DisplayName("지정한 거래의 입금 금액을 모두 조회하고 다른 거래의 입금은 제외한다")
        void findsPaymentAmountsOfGivenDealsOnly() {
            savePayment(1L, 100_000);
            savePayment(1L, 50_000);
            savePayment(2L, 30_000);
            savePayment(3L, 999_000);

            var rows = paymentRepository.findAmountsByDealIds(List.of(1L, 2L));

            assertThat(rows).extracting(PaymentAmountRow::getDealId, row -> row.getAmount().amount())
                    .containsExactlyInAnyOrder(tuple(1L, 100_000L), tuple(1L, 50_000L), tuple(2L, 30_000L));
        }

        private void savePayment(Long dealId, long amount) {
            paymentRepository.save(Payment.create(dealId, new Money(amount), LocalDate.of(2026, 12, 1), PaymentMethod.CASH));
        }
    }

    @Nested
    @DisplayName("거래별 입금 내역 조회")
    class FindByDealId {

        @Test
        @DisplayName("입금일 순서로, 같은 날이면 기록 순서로 조회하고 다른 거래의 입금은 제외한다")
        void ordersByPaidDateThenPaymentId() {
            Payment later = paymentRepository.save(payment(1L, 10_000, LocalDate.of(2026, 12, 28)));
            Payment earlierFirst = paymentRepository.save(payment(1L, 20_000, LocalDate.of(2026, 12, 27)));
            Payment earlierSecond = paymentRepository.save(payment(1L, 30_000, LocalDate.of(2026, 12, 27)));
            paymentRepository.save(payment(2L, 99_000, LocalDate.of(2026, 12, 1)));

            var payments = paymentRepository.findByDealIdOrderByPaidDateAscPaymentIdAsc(1L);

            assertThat(payments).containsExactly(earlierFirst, earlierSecond, later);
        }

        private Payment payment(Long dealId, long amount, LocalDate paidDate) {
            return Payment.create(dealId, new Money(amount), paidDate, PaymentMethod.CASH);
        }
    }
}
