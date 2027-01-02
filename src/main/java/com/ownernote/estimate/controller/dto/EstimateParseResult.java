package com.ownernote.estimate.controller.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 키를 포함하고 값이 없을 때 null로 보내는 필드: workTitle, workAddress, workScheduledDate, statedTotalAmount
 */
public record EstimateParseResult(
        EstimateCustomer customer,
        String workTitle,
        String workAddress,
        LocalDate workScheduledDate,
        List<EstimateItem> items,
        Long statedTotalAmount,
        List<EstimateWarning> warnings
) {
}
