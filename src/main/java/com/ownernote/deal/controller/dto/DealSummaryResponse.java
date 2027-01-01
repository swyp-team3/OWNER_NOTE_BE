package com.ownernote.deal.controller.dto;

public record DealSummaryResponse(
        Boolean hasDeals,
        Integer estimateConfirmedCount,
        Integer workInProgressCount,
        Integer workInProgressScheduledTodayCount,
        Integer workCompletedOrPaymentPendingCount,
        Integer workCompletedBeforeInvoiceCount,
        Integer paymentPendingCount,
        Integer paymentPendingOverdueCount
) {
}
