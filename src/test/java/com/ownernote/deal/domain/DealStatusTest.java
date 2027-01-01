package com.ownernote.deal.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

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

    @ParameterizedTest
    @EnumSource(DealStatus.class)
    @DisplayName("거래 상태는 정해진 다음 상태로만 바꿀 수 있다")
    void transitionsOnlyToAllowedStatuses(DealStatus current) {
        Map<DealStatus, Set<DealStatus>> allowed = Map.of(
                DealStatus.ESTIMATE_SENT, EnumSet.of(DealStatus.ESTIMATE_VIEWED, DealStatus.ESTIMATE_CONFIRMED),
                DealStatus.ESTIMATE_VIEWED, EnumSet.of(DealStatus.ESTIMATE_CONFIRMED),
                DealStatus.ESTIMATE_CONFIRMED, EnumSet.of(DealStatus.WORK_IN_PROGRESS, DealStatus.PAYMENT_COMPLETED),
                DealStatus.WORK_IN_PROGRESS, EnumSet.of(DealStatus.WORK_COMPLETED, DealStatus.PAYMENT_COMPLETED),
                DealStatus.WORK_COMPLETED, EnumSet.of(DealStatus.PAYMENT_PENDING, DealStatus.PAYMENT_COMPLETED),
                DealStatus.PAYMENT_PENDING, EnumSet.of(DealStatus.PAYMENT_COMPLETED),
                DealStatus.PAYMENT_COMPLETED, EnumSet.of(DealStatus.PAYMENT_PENDING));

        Set<DealStatus> actual = EnumSet.noneOf(DealStatus.class);
        for (DealStatus target : DealStatus.values()) {
            if (current.canTransitionTo(target)) {
                actual.add(target);
            }
        }

        assertThat(actual).isEqualTo(allowed.get(current));
    }
}
