package com.ownernote.payment.controller.dto;

import java.time.LocalDate;

/**
 * dueFilter를 생략하면 전체 탭을 조회합니다.
 */
public record SettlementQuery(
        LocalDate fromDate,
        LocalDate toDate,
        String month,
        Integer page,
        Integer size,
        SettlementDueFilter dueFilter
) {
}
