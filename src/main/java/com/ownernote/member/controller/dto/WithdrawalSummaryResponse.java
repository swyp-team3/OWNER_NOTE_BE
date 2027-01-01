package com.ownernote.member.controller.dto;

public record WithdrawalSummaryResponse(
        Integer ongoingDealCount,
        Long remainingAmount
) {
}
