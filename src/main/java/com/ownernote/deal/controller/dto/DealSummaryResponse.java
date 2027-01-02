package com.ownernote.deal.controller.dto;

import com.ownernote.deal.domain.DealStatus;

import java.util.Map;

public record DealSummaryResponse(
        Boolean hasDeals,

        Integer estimateConfirmedCount,

        Integer workInProgressCount,

        Integer workInProgressScheduledTodayCount,

        // 작업 완료 상태이거나 청구서 발송 여부를 결정한 거래 수입니다. WORK_COMPLETED(workCompletedBeforeInvoiceCount)와 PAYMENT_PENDING(paymentPendingCount)의 합입니다.
        Integer workCompletedOrPaymentPendingCount,

        // 청구서를 발송하거나 건너뛰기 전인 WORK_COMPLETED 거래 수입니다.
        Integer workCompletedBeforeInvoiceCount,

        Integer paymentPendingCount,

        // paymentPendingCount 중 입금 예정일이 지난 거래 수입니다.
        Integer paymentPendingOverdueCount
) {

    public static DealSummaryResponse of(
            Map<DealStatus, Long> countsByStatus,
            long workInProgressScheduledTodayCount,
            long paymentPendingOverdueCount
    ) {
        int workCompletedBeforeInvoiceCount = count(countsByStatus, DealStatus.WORK_COMPLETED);
        int paymentPendingCount = count(countsByStatus, DealStatus.PAYMENT_PENDING);

        return new DealSummaryResponse(
                !countsByStatus.isEmpty(),
                count(countsByStatus, DealStatus.ESTIMATE_CONFIRMED),
                count(countsByStatus, DealStatus.WORK_IN_PROGRESS),
                Math.toIntExact(workInProgressScheduledTodayCount),
                workCompletedBeforeInvoiceCount + paymentPendingCount,
                workCompletedBeforeInvoiceCount,
                paymentPendingCount,
                Math.toIntExact(paymentPendingOverdueCount)
        );
    }

    private static int count(Map<DealStatus, Long> countsByStatus, DealStatus status) {
        return Math.toIntExact(countsByStatus.getOrDefault(status, 0L));
    }
}
