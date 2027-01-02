package com.ownernote.deal.domain;

import com.ownernote.common.controller.dto.FieldError;
import com.ownernote.common.controller.dto.FieldErrorCode;
import com.ownernote.common.exception.BusinessException;
import com.ownernote.common.exception.ErrorCode;
import com.ownernote.deal.exception.DealErrorCode;
import com.ownernote.global.domain.Money;
import com.ownernote.support.DealFixture;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DealTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 28, 10, 0);
    private static final Money BILLING_AMOUNT = new Money(100_000);

    @Test
    @DisplayName("거래를 만들면 보낸 상태로 시작한다")
    void startsAsEstimateSent() {
        Deal deal = newDeal();

        assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_SENT);
        assertThat(deal.isInvoiceSkipped()).isFalse();
    }

    @Test
    @DisplayName("거래를 만들면 넘긴 시각을 상태 변경 일시로 기록한다")
    void recordsGivenTimeAsStatusChangedAt() {
        Deal deal = newDeal();

        assertThat(deal.getStatusChangedAt()).isEqualTo(NOW);
    }

    @Nested
    @DisplayName("견적 열람")
    class ViewEstimate {

        @Test
        @DisplayName("보낸 거래를 고객 열람으로 바꾼다")
        void movesSentDealToViewed() {
            Deal deal = newDeal();

            deal.viewEstimate(NOW.plusMinutes(5));

            assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_VIEWED);
        }

        @Test
        @DisplayName("고객 열람 거래를 견적 확정으로 바꿀 수 있다")
        void confirmsViewedDeal() {
            Deal deal = newDeal();
            deal.viewEstimate(NOW.plusMinutes(5));

            deal.confirmEstimate(NOW.plusMinutes(10));

            assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
        }

        @Test
        @DisplayName("견적 확정 이후 거래는 고객 열람으로 바꿀 수 없다")
        void rejectsViewAfterConfirmed() {
            Deal deal = confirmedDeal();

            assertBusinessError(() -> deal.viewEstimate(NOW), DealErrorCode.INVALID_DEAL_STATUS);
        }
    }

    @Nested
    @DisplayName("상태 변경 일시")
    class StatusChangedAt {

        @Test
        @DisplayName("상태가 바뀔 때마다 그 시각으로 갱신한다")
        void updatesOnEveryTransition() {
            Deal deal = newDeal();

            deal.viewEstimate(NOW.plusMinutes(1));
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusMinutes(1));

            deal.confirmEstimate(NOW.plusMinutes(2));
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusMinutes(2));

            deal.confirmWork(NOW.plusMinutes(3));
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusMinutes(3));

            deal.completeWork(NOW.plusMinutes(4));
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusMinutes(4));

            deal.sendInvoice(NOW.plusMinutes(5), BILLING_AMOUNT);
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusMinutes(5));

            deal.completePayment(NOW.plusMinutes(6));
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusMinutes(6));
        }

        @Test
        @DisplayName("청구를 건너뛴 시각도 상태 변경 일시로 기록한다")
        void recordsSkipInvoiceTime() {
            Deal deal = workCompletedDeal();

            deal.skipInvoice(NOW.plusMinutes(5));

            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusMinutes(5));
        }

        @Test
        @DisplayName("바꿀 수 없는 상태로 바꾸려 하면 상태 변경 일시를 유지한다")
        void keepsWhenTransitionIsRejected() {
            Deal deal = newDeal();

            assertBusinessError(() -> deal.confirmWork(NOW.plusMinutes(5)), DealErrorCode.INVALID_DEAL_STATUS);

            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("입금 완료 뒤 추가 청구서를 보내면 상태 변경 일시만 갱신하고 작업 완료 일시는 유지한다")
        void keepsCompletedAtOnAdditionalInvoice() {
            Deal deal = workCompletedDeal();
            deal.completePayment(NOW.plusHours(1));

            deal.sendInvoice(NOW.plusHours(2), BILLING_AMOUNT);

            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusHours(2));
            assertThat(deal.getCompletedAt()).isEqualTo(NOW);
        }
    }

    @Nested
    @DisplayName("견적 확정")
    class ConfirmEstimate {

        @Test
        @DisplayName("보낸 거래를 견적 확정으로 바꾼다")
        void confirmsSentDeal() {
            Deal deal = newDeal();

            deal.confirmEstimate(NOW);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
        }

        @Test
        @DisplayName("이미 확정한 거래는 다시 확정할 수 없다")
        void rejectsConfirmedDeal() {
            Deal deal = confirmedDeal();

            assertBusinessError(() -> deal.confirmEstimate(NOW), DealErrorCode.INVALID_DEAL_STATUS);
        }
    }

    @Nested
    @DisplayName("작업 일정 변경")
    class ChangeWorkSchedule {

        private static final LocalDate NEW_SCHEDULE = LocalDate.of(2027, 1, 5);

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"ESTIMATE_CONFIRMED", "WORK_IN_PROGRESS"})
        @DisplayName("견적 확정과 작업 중인 거래는 일정이 없으면 작업 예정일을 정한다")
        void setsScheduleOfConfirmedOrInProgressDeal(DealStatus status) {
            Deal deal = DealFixture.deal(1L, status, null, null);

            deal.changeWorkSchedule(NEW_SCHEDULE);

            assertThat(deal.getScheduledDate()).isEqualTo(NEW_SCHEDULE);
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"ESTIMATE_CONFIRMED", "WORK_IN_PROGRESS"})
        @DisplayName("이미 일정이 있으면 작업 일정을 바꿀 수 없고 기존 일정을 유지한다")
        void rejectsDealWithSchedule(DealStatus status) {
            Deal deal = dealOf(status);
            LocalDate before = deal.getScheduledDate();

            assertBusinessError(() -> deal.changeWorkSchedule(NEW_SCHEDULE), DealErrorCode.WORK_SCHEDULE_ALREADY_SET);

            assertThat(deal.getScheduledDate()).isEqualTo(before);
        }

        @Test
        @DisplayName("작업 예정일을 정해도 거래 상태와 상태 변경 일시는 그대로다")
        void keepsStatusAndStatusChangedAt() {
            Deal deal = Deal.create(1L, null, "거래", null, null, "share-token", NOW);
            deal.confirmEstimate(NOW);

            deal.changeWorkSchedule(NEW_SCHEDULE);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW);
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"ESTIMATE_SENT", "ESTIMATE_VIEWED", "WORK_COMPLETED", "PAYMENT_PENDING", "PAYMENT_COMPLETED"})
        @DisplayName("견적 확정이나 작업 중이 아닌 거래는 작업 일정을 바꿀 수 없고 일정을 유지한다")
        void rejectsOtherStatuses(DealStatus status) {
            Deal deal = dealOf(status);
            LocalDate before = deal.getScheduledDate();

            assertBusinessError(() -> deal.changeWorkSchedule(NEW_SCHEDULE), DealErrorCode.INVALID_DEAL_STATUS);

            assertThat(deal.getScheduledDate()).isEqualTo(before);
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

            assertBusinessError(() -> deal.confirmWork(NOW), DealErrorCode.INVALID_DEAL_STATUS);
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
            assertThat(deal.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("작업 중인 거래를 전액을 이미 받은 채 작업 완료하면 청구 처리 없이 바로 입금 완료로 바꾼다")
        void completesWorkWithFullPayment() {
            Deal deal = workInProgressDeal();

            deal.completeWorkWithFullPayment(NOW.plusHours(1));

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.getCompletedAt()).isEqualTo(NOW.plusHours(1));
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusHours(1));
            assertThat(deal.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("작업 중이 아닌 거래는 전액을 받았어도 작업 완료할 수 없고 상태를 바꾸지 않는다")
        void rejectsWorkCompletionWithFullPaymentWhenNotInProgress() {
            Deal deal = confirmedDeal();

            assertBusinessError(() -> deal.completeWorkWithFullPayment(NOW), DealErrorCode.INVALID_DEAL_STATUS);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
            assertThat(deal.getCompletedAt()).isNull();
        }

        @Test
        @DisplayName("작업 완료와 함께 입금 완료된 거래도 청구서를 보낸 적이 없으면 추가로 보낼 수 있다")
        void sendsAdditionalInvoiceAfterCompletingWithFullPayment() {
            Deal deal = workInProgressDeal();
            deal.completeWorkWithFullPayment(NOW);

            deal.sendInvoice(NOW.plusHours(1), BILLING_AMOUNT);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
        }

        @Test
        @DisplayName("작업 중이 아닌 거래는 작업 완료할 수 없다")
        void rejectsDealNotInProgress() {
            Deal deal = confirmedDeal();

            assertBusinessError(() -> deal.completeWork(NOW), DealErrorCode.INVALID_DEAL_STATUS);
        }
    }

    @Nested
    @DisplayName("받을 돈에 따른 작업 완료")
    class CompleteWorkByRemainingAmount {

        @Test
        @DisplayName("받을 돈이 남아 있으면 작업 완료로 바꾸고 청구 처리는 하지 않는다")
        void completesWorkWhenMoneyRemains() {
            Deal deal = workInProgressDeal();

            deal.completeWork(NOW.plusHours(1), new Money(110_000));

            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_COMPLETED);
            assertThat(deal.getCompletedAt()).isEqualTo(NOW.plusHours(1));
            assertThat(deal.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("받을 돈이 없으면 작업 완료 일시를 기록하고 바로 입금 완료로 바꾼다")
        void completesPaymentWhenNothingRemains() {
            Deal deal = workInProgressDeal();

            deal.completeWork(NOW.plusHours(1), Money.ZERO);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.getCompletedAt()).isEqualTo(NOW.plusHours(1));
            assertThat(deal.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("작업 중이 아닌 거래는 받을 돈과 관계없이 작업 완료할 수 없고 상태를 바꾸지 않는다")
        void rejectsDealNotInProgress() {
            Deal deal = confirmedDeal();

            assertBusinessError(() -> deal.completeWork(NOW, Money.ZERO), DealErrorCode.INVALID_DEAL_STATUS);
            assertBusinessError(() -> deal.completeWork(NOW, new Money(1)), DealErrorCode.INVALID_DEAL_STATUS);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
            assertThat(deal.getCompletedAt()).isNull();
        }
    }

    @Nested
    @DisplayName("청구서 처리")
    class HandleInvoice {

        @Test
        @DisplayName("청구금액이 있는 청구서를 보내면 청구/입금대기로 바꾸고 건너뜀으로 기록하지 않는다")
        void sendsInvoice() {
            Deal deal = workCompletedDeal();

            deal.sendInvoice(NOW.plusHours(1), BILLING_AMOUNT);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusHours(1));
            assertThat(deal.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("청구금액이 0원인 청구서를 보내면 작업 완료 거래를 바로 입금 완료로 바꾼다")
        void completesPaymentWhenBillingAmountIsZero() {
            Deal deal = workCompletedDeal();

            deal.sendInvoice(NOW.plusHours(1), Money.ZERO);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW.plusHours(1));
            assertThat(deal.isInvoiceSkipped()).isFalse();
        }

        @Test
        @DisplayName("입금 완료된 거래에 청구금액이 0원인 청구서를 보내면 상태를 그대로 둔다")
        void keepsPaymentCompletedWhenBillingAmountIsZero() {
            Deal deal = workCompletedDeal();
            deal.completePayment(NOW);

            deal.sendInvoice(NOW.plusHours(1), Money.ZERO);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.getStatusChangedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("청구서를 건너뛰면 청구/입금대기로 바꾸고 건너뜀으로 기록한다")
        void skipsInvoice() {
            Deal deal = workCompletedDeal();

            deal.skipInvoice(NOW);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.isInvoiceSkipped()).isTrue();
        }

        @Test
        @DisplayName("작업이 완료되지 않은 거래는 청구서를 보내거나 건너뛸 수 없다")
        void rejectsDealNotCompleted() {
            Deal deal = workInProgressDeal();

            assertBusinessError(() -> deal.sendInvoice(NOW, BILLING_AMOUNT), DealErrorCode.INVALID_DEAL_STATUS);
            assertBusinessError(() -> deal.sendInvoice(NOW, Money.ZERO), DealErrorCode.INVALID_DEAL_STATUS);
            assertBusinessError(() -> deal.skipInvoice(NOW), DealErrorCode.INVALID_DEAL_STATUS);
            assertThat(deal.getStatus()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
        }

        @Test
        @DisplayName("입금 완료된 거래에 추가로 청구서를 보내면 청구/입금대기로 돌아가고 작업 완료 일시는 유지한다")
        void sendsAdditionalInvoiceAfterPaymentCompleted() {
            Deal deal = workCompletedDeal();
            deal.completePayment(NOW);

            deal.sendInvoice(NOW, new Money(50_000));

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_PENDING);
            assertThat(deal.getCompletedAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("청구서를 건너뛴 거래는 입금 완료가 된 뒤에도 청구서를 보낼 수 없고 건너뜀 기록을 유지한다")
        void rejectsInvoiceAfterSkippedAndPaid() {
            Deal deal = workCompletedDeal();
            deal.skipInvoice(NOW);
            deal.completePayment(NOW);

            assertBusinessError(() -> deal.sendInvoice(NOW, BILLING_AMOUNT), DealErrorCode.INVALID_DEAL_STATUS);
            assertBusinessError(() -> deal.sendInvoice(NOW, Money.ZERO), DealErrorCode.INVALID_DEAL_STATUS);
            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
            assertThat(deal.isInvoiceSkipped()).isTrue();
        }

        @Test
        @DisplayName("입금 완료된 거래는 청구서를 건너뛸 수 없다")
        void rejectsSkipAfterPaymentCompleted() {
            Deal deal = workCompletedDeal();
            deal.completePayment(NOW);

            assertBusinessError(() -> deal.skipInvoice(NOW), DealErrorCode.INVALID_DEAL_STATUS);
        }

        @Test
        @DisplayName("이미 청구 처리한 거래는 다시 처리할 수 없다")
        void rejectsDealAlreadyHandled() {
            Deal deal = workCompletedDeal();
            deal.skipInvoice(NOW);

            assertBusinessError(() -> deal.sendInvoice(NOW, BILLING_AMOUNT), DealErrorCode.INVALID_DEAL_STATUS);
            assertBusinessError(() -> deal.skipInvoice(NOW), DealErrorCode.INVALID_DEAL_STATUS);
        }
    }

    @Nested
    @DisplayName("입금 예정일 변경")
    class ChangePaymentDueDate {

        private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);

        @Test
        @DisplayName("오늘 날짜로 바꿀 수 있다")
        void changesToToday() {
            Deal deal = newDeal();

            deal.changePaymentDueDate(TODAY, TODAY);

            assertThat(deal.getPaymentDueDate()).isEqualTo(TODAY);
        }

        @Test
        @DisplayName("오늘 이후 날짜로 바꿀 수 있다")
        void changesToFutureDate() {
            Deal deal = newDeal();

            deal.changePaymentDueDate(TODAY.plusDays(10), TODAY);

            assertThat(deal.getPaymentDueDate()).isEqualTo(TODAY.plusDays(10));
        }

        @Test
        @DisplayName("지난 날짜로는 바꿀 수 없고 PAST_DUE_DATE로 거절하며 기존 날짜를 유지한다")
        void rejectsPastDate() {
            Deal deal = newDeal();
            LocalDate before = deal.getPaymentDueDate();

            assertThatThrownBy(() -> deal.changePaymentDueDate(TODAY.minusDays(1), TODAY))
                    .isInstanceOfSatisfying(BusinessException.class, e -> {
                        assertThat(e.getErrorCode()).isEqualTo(DealErrorCode.PAST_DUE_DATE);
                        assertThat(e.getDetails())
                                .containsExactly(new FieldError("paymentDueDate", FieldErrorCode.INVALID_VALUE));
                    });
            assertThat(deal.getPaymentDueDate()).isEqualTo(before);
        }

        @Test
        @DisplayName("입금 예정일 검증은 지난 날짜만 PAST_DUE_DATE로 거절하고 오늘, 미래, null은 통과한다")
        void validatesPaymentDueDateWithoutChangingDeal() {
            Deal deal = newDeal();
            LocalDate before = deal.getPaymentDueDate();

            Deal.validatePaymentDueDate(TODAY, TODAY);
            Deal.validatePaymentDueDate(TODAY.plusDays(1), TODAY);
            Deal.validatePaymentDueDate(null, TODAY);
            assertThatThrownBy(() -> Deal.validatePaymentDueDate(TODAY.minusDays(1), TODAY))
                    .isInstanceOfSatisfying(BusinessException.class, e -> {
                        assertThat(e.getErrorCode()).isEqualTo(DealErrorCode.PAST_DUE_DATE);
                        assertThat(e.getDetails())
                                .containsExactly(new FieldError("paymentDueDate", FieldErrorCode.INVALID_VALUE));
                    });
            assertThat(deal.getPaymentDueDate()).isEqualTo(before);
        }

        @Test
        @DisplayName("null을 넘기면 입금 예정일을 해제한다")
        void clearsPaymentDueDate() {
            Deal deal = newDeal();

            deal.changePaymentDueDate(null, TODAY);

            assertThat(deal.getPaymentDueDate()).isNull();
        }
    }

    @Nested
    @DisplayName("청구서 작성 가능 여부 확인")
    class ValidateInvoiceable {

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"WORK_COMPLETED", "PAYMENT_COMPLETED"})
        @DisplayName("작업 완료 거래와 청구서 없이 입금 완료가 된 거래는 청구서를 작성할 수 있다")
        void allowsWorkCompletedAndPaymentCompletedWithoutInvoice(DealStatus status) {
            Deal deal = dealOf(status);

            assertThatCode(() -> deal.validateInvoiceable(false)).doesNotThrowAnyException();
        }

        @ParameterizedTest
        @EnumSource(value = DealStatus.class, names = {"ESTIMATE_SENT", "ESTIMATE_VIEWED", "ESTIMATE_CONFIRMED", "WORK_IN_PROGRESS"})
        @DisplayName("작업을 완료하기 전 거래는 INVALID_DEAL_STATUS로 거절한다")
        void rejectsBeforeWorkCompleted(DealStatus status) {
            assertBusinessError(() -> dealOf(status).validateInvoiceable(false), DealErrorCode.INVALID_DEAL_STATUS);
        }

        @Test
        @DisplayName("청구서를 건너뛴 청구/입금대기 거래는 INVALID_DEAL_STATUS로 거절한다")
        void rejectsSkippedPaymentPending() {
            assertBusinessError(() -> dealOf(DealStatus.PAYMENT_PENDING).validateInvoiceable(false), DealErrorCode.INVALID_DEAL_STATUS);
        }

        @Test
        @DisplayName("청구서를 건너뛰고 입금 완료가 된 거래도 INVALID_DEAL_STATUS로 거절한다")
        void rejectsSkippedAndPaid() {
            Deal deal = dealOf(DealStatus.PAYMENT_PENDING);
            deal.completePayment(NOW);

            assertBusinessError(() -> deal.validateInvoiceable(false), DealErrorCode.INVALID_DEAL_STATUS);
        }

        @Test
        @DisplayName("청구서가 이미 있으면 INVOICE_ALREADY_ISSUED로 거절한다")
        void rejectsAlreadyIssued() {
            Deal deal = workCompletedDeal();
            deal.sendInvoice(NOW, BILLING_AMOUNT);

            assertBusinessError(() -> deal.validateInvoiceable(true), DealErrorCode.INVOICE_ALREADY_ISSUED);
        }
    }

    @Nested
    @DisplayName("입금 완료")
    class CompletePayment {

        @Test
        @DisplayName("청구/입금대기 거래를 입금 완료로 바꾼다")
        void completesPaymentOfPendingDeal() {
            Deal deal = workCompletedDeal();
            deal.skipInvoice(NOW);

            deal.completePayment(NOW);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
        }

        @Test
        @DisplayName("작업 완료 직후 전액을 받은 거래도 입금 완료로 바꾼다")
        void completesPaymentOfWorkCompletedDeal() {
            Deal deal = workCompletedDeal();

            deal.completePayment(NOW);

            assertThat(deal.getStatus()).isEqualTo(DealStatus.PAYMENT_COMPLETED);
        }

        @Test
        @DisplayName("작업 완료 전에는 전액을 받아도 입금 완료로 바꿀 수 없다")
        void rejectsBeforeWorkCompleted() {
            Deal confirmed = confirmedDeal();
            Deal inProgress = workInProgressDeal();

            assertBusinessError(() -> confirmed.completePayment(NOW), DealErrorCode.INVALID_DEAL_STATUS);
            assertBusinessError(() -> inProgress.completePayment(NOW), DealErrorCode.INVALID_DEAL_STATUS);

            assertThat(confirmed.getStatus()).isEqualTo(DealStatus.ESTIMATE_CONFIRMED);
            assertThat(inProgress.getStatus()).isEqualTo(DealStatus.WORK_IN_PROGRESS);
        }

        @Test
        @DisplayName("보낸 거래는 전액을 받아도 입금 완료로 바꿀 수 없다")
        void rejectsUnconfirmedDeal() {
            Deal deal = newDeal();

            assertBusinessError(() -> deal.completePayment(NOW), DealErrorCode.INVALID_DEAL_STATUS);
        }

        @Test
        @DisplayName("입금 완료된 거래는 작업 완료 처리할 수 없다")
        void rejectsWorkCompletionAfterPaymentCompleted() {
            Deal deal = workCompletedDeal();
            deal.completePayment(NOW);

            assertBusinessError(() -> deal.completeWork(NOW), DealErrorCode.INVALID_DEAL_STATUS);
        }
    }

    private static void assertBusinessError(ThrowingCallable action, ErrorCode expected) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private Deal newDeal() {
        return Deal.create(1L, null, "거래", NOW.toLocalDate().plusDays(1), LocalDate.of(2027, 1, 10), "share-token", NOW);
    }

    private Deal dealOf(DealStatus status) {
        return DealFixture.deal(1L, status, NOW.toLocalDate().plusDays(1), null);
    }

    private Deal confirmedDeal() {
        Deal deal = newDeal();
        deal.confirmEstimate(NOW);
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
