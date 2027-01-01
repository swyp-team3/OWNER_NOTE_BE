package com.ownernote.deal.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class DealStatusTest {

    @Test
    @DisplayName("거래 상태별 한글 표시명이 일치한다")
    void matchesExpectedDisplayNames() {
        assertThat(DealStatus.values())
                .extracting(DealStatus::name, DealStatus::getDisplayName)
                .containsExactlyInAnyOrder(
                        tuple("ESTIMATE_SENT", "보냄"),
                        tuple("ESTIMATE_VIEWED", "고객 열람"),
                        tuple("ESTIMATE_CONFIRMED", "견적 확정"),
                        tuple("WORK_IN_PROGRESS", "작업 중"),
                        tuple("WORK_COMPLETED", "작업 완료"),
                        tuple("PAYMENT_PENDING", "청구/입금대기"),
                        tuple("PAYMENT_COMPLETED", "입금 완료"));
    }
}
