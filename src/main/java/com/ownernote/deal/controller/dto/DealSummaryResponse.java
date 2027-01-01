package com.ownernote.deal.controller.dto;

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
}
