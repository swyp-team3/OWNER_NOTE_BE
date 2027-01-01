package com.ownernote.deal.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DealStatus {
    ESTIMATE_SENT("보냄"),
    ESTIMATE_VIEWED("고객 열람"),
    ESTIMATE_CONFIRMED("견적 확정"),
    WORK_IN_PROGRESS("작업 중"),
    WORK_COMPLETED("작업 완료"),
    PAYMENT_PENDING("청구/입금대기"),
    PAYMENT_COMPLETED("입금 완료");

    private final String displayName;

    public boolean canTransitionTo(DealStatus target) {
        return switch (this) {
            case ESTIMATE_SENT -> target == ESTIMATE_VIEWED || target == ESTIMATE_CONFIRMED;
            case ESTIMATE_VIEWED -> target == ESTIMATE_CONFIRMED;
            case ESTIMATE_CONFIRMED -> target == WORK_IN_PROGRESS || target == PAYMENT_COMPLETED;
            case WORK_IN_PROGRESS -> target == WORK_COMPLETED || target == PAYMENT_COMPLETED;
            case WORK_COMPLETED -> target == PAYMENT_PENDING || target == PAYMENT_COMPLETED;
            case PAYMENT_PENDING -> target == PAYMENT_COMPLETED;
            case PAYMENT_COMPLETED -> target == PAYMENT_PENDING;
        };
    }
}
