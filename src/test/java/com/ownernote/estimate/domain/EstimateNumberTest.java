package com.ownernote.estimate.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class EstimateNumberTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 21);

    @Test
    @DisplayName("그날 첫 견적번호는 001로 끝난다")
    void startsFromOne() {
        assertThat(EstimateNumber.first(DATE).value()).isEqualTo("Q-20261221-001");
    }

    @ParameterizedTest(name = "{0} 다음은 {1}")
    @CsvSource({"Q-20261221-002, Q-20261221-003", "Q-20261221-099, Q-20261221-100", "Q-20261221-999, Q-20261221-1000"})
    @DisplayName("마지막 견적번호에 1을 더한다")
    void increasesSequence(String lastNumber, String expected) {
        assertThat(EstimateNumber.next(DATE, lastNumber).value()).isEqualTo(expected);
    }
}
