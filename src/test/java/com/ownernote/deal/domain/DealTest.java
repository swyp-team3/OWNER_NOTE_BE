package com.ownernote.deal.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DealTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 28, 10, 0);

    @Test
    @DisplayName("거래를 만들면 보낸 상태로 시작한다")
    void startsAsEstimateSent() {
        Deal deal = newDeal();

        assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_SENT);
        assertThat(deal.getInvoiceAction()).isNull();
    }

    @Nested
    @DisplayName("견적 확정")
    class ConfirmEstimate {

        @Test
        @DisplayName("보낸 거래를 견적 확정으로 바꾼다")
        void confirmsSentDeal() {
            Deal deal = newDeal();

            deal.confirmEstimate();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
        }

        @Test
        @DisplayName("이미 확정한 거래는 다시 확정할 수 없다")
        void rejectsConfirmedDeal() {
            Deal deal = confirmedDeal();

            assertThatThrownBy(deal::confirmEstimate).isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("작업 확정")
    class ConfirmWork {

        @Test
        @DisplayName("견적 확정 거래를 작업 중으로 바꾸고 작업 확정 일시를 기록한다")
        void confirmsWork() {
            Deal deal = confirmedDeal();

            deal.confirmWork(NOW);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
            assertThat(deal.getConfirmedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("견적이 확정되지 않은 거래는 작업 확정할 수 없다")
        void rejectsUnconfirmedDeal() {
            Deal deal = newDeal();

            assertThatThrownBy(() -> deal.confirmWork(NOW)).isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("작업 완료")
    class CompleteWork {

        @Test
        @DisplayName("작업 중인 거래를 작업 완료로 바꾸고 작업 완료 일시를 기록한다")
        void completesWork() {
            Deal deal = workInProgressDeal();

            deal.completeWork(NOW);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(deal.getCompletedAt()).isEqualTo(NOW);
            assertThat(deal.getInvoiceAction()).isNull();
        }

        @Test
        @DisplayName("작업 중이 아닌 거래는 작업 완료할 수 없다")
        void rejectsDealNotInProgress() {
            Deal deal = confirmedDeal();

            assertThatThrownBy(() -> deal.completeWork(NOW)).isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("청구서 처리")
    class HandleInvoice {

        @Test
        @DisplayName("청구서를 보내면 청구/입금대기로 바꾸고 청구서 발송으로 기록한다")
        void sendsInvoice() {
            Deal deal = workCompletedDeal();

            deal.sendInvoice();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.getInvoiceAction()).isEqualTo(InvoiceAction.SENT);
        }

        @Test
        @DisplayName("청구서를 건너뛰면 청구/입금대기로 바꾸고 청구 건너뛰기로 기록한다")
        void skipsInvoice() {
            Deal deal = workCompletedDeal();

            deal.skipInvoice();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.getInvoiceAction()).isEqualTo(InvoiceAction.SKIPPED);
        }

        @Test
        @DisplayName("작업이 완료되지 않은 거래는 청구서를 보내거나 건너뛸 수 없다")
        void rejectsDealNotCompleted() {
            Deal deal = workInProgressDeal();

            assertThatThrownBy(deal::sendInvoice).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(deal::skipInvoice).isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("입금 완료된 거래에 추가로 청구서를 보내면 청구/입금대기로 돌아가고 작업 완료 일시는 유지한다")
        void sendsAdditionalInvoiceAfterPaymentCompleted() {
            Deal deal = workCompletedDeal();
            deal.completePayment();

            deal.sendInvoice();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.getInvoiceAction()).isEqualTo(InvoiceAction.SENT);
            assertThat(deal.getCompletedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("청구서를 건너뛰고 입금 완료된 거래는 추가로 청구서를 보낼 수 있다")
        void sendsInvoiceAfterSkippedAndPaid() {
            Deal deal = workCompletedDeal();
            deal.skipInvoice();
            deal.completePayment();

            deal.sendInvoice();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.getInvoiceAction()).isEqualTo(InvoiceAction.SENT);
        }

        @Test
        @DisplayName("청구서를 이미 보낸 거래는 입금 완료 후에도 다시 보낼 수 없다")
        void rejectsSecondInvoiceAfterSent() {
            Deal deal = workCompletedDeal();
            deal.sendInvoice();
            deal.completePayment();

            assertThatThrownBy(deal::sendInvoice).isInstanceOf(IllegalStateException.class);
            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
        }

        @Test
        @DisplayName("입금 완료된 거래는 청구서를 건너뛸 수 없다")
        void rejectsSkipAfterPaymentCompleted() {
            Deal deal = workCompletedDeal();
            deal.completePayment();

            assertThatThrownBy(deal::skipInvoice).isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("이미 청구 처리한 거래는 다시 처리할 수 없다")
        void rejectsDealAlreadyHandled() {
            Deal deal = workCompletedDeal();
            deal.skipInvoice();

            assertThatThrownBy(deal::sendInvoice).isInstanceOf(IllegalStateException.class);
            assertThatThrownBy(deal::skipInvoice).isInstanceOf(IllegalStateException.class);
        }
    }

    @Nested
    @DisplayName("입금 완료")
    class CompletePayment {

        @Test
        @DisplayName("청구/입금대기 거래를 입금 완료로 바꾼다")
        void completesPaymentOfPendingDeal() {
            Deal deal = workCompletedDeal();
            deal.skipInvoice();

            deal.completePayment();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
        }

        @Test
        @DisplayName("작업 완료 직후 전액을 받은 거래도 입금 완료로 바꾼다")
        void completesPaymentOfWorkCompletedDeal() {
            Deal deal = workCompletedDeal();

            deal.completePayment();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
        }

        @Test
        @DisplayName("견적 확정 거래도 전액을 받으면 작업 완료 없이 입금 완료로 바꾼다")
        void completesPaymentOfConfirmedDeal() {
            Deal deal = confirmedDeal();

            deal.completePayment();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.getCompletedAt()).isNull();
        }

        @Test
        @DisplayName("작업 중인 거래도 전액을 받으면 작업 완료 없이 입금 완료로 바꾼다")
        void completesPaymentOfDealInProgress() {
            Deal deal = workInProgressDeal();

            deal.completePayment();

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.getCompletedAt()).isNull();
        }

        @Test
        @DisplayName("보낸 거래는 전액을 받아도 입금 완료로 바꿀 수 없다")
        void rejectsUnconfirmedDeal() {
            Deal deal = newDeal();

            assertThatThrownBy(deal::completePayment).isInstanceOf(IllegalStateException.class);
        }

        @Test
        @DisplayName("입금 완료된 거래는 작업 완료 처리할 수 없다")
        void rejectsWorkCompletionAfterPaymentCompleted() {
            Deal deal = workInProgressDeal();
            deal.completePayment();

            assertThatThrownBy(() -> deal.completeWork(NOW)).isInstanceOf(IllegalStateException.class);
        }
    }

    private Deal newDeal() {
        return Deal.create(1L, null, "거래", NOW.plusDays(1), LocalDate.of(2027, 1, 10), "share-token");
    }

    private Deal confirmedDeal() {
        Deal deal = newDeal();
        deal.confirmEstimate();
        return deal;
    }

    private Deal workInProgressDeal() {
        Deal deal = confirmedDeal();
        deal.confirmWork(NOW);
        return deal;
    }

    private Deal workCompletedDeal() {
        Deal deal = workInProgressDeal();
        deal.completeWork(NOW);
        return deal;
    }
}
