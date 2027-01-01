package com.ownernote.payment.controller.dto;

/**
 * thisWeekCount에는 todayCount로 집계한 거래도 포함합니다.
 */
public record SettlementDueCounts(
        Integer allCount,
        Integer overdueCount,
        Integer todayCount,
        Integer thisWeekCount
) {
}
