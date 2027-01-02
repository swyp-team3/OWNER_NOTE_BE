package com.ownernote.estimate.domain;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 고객에게 보이는 견적번호. 예: Q-20261221-003. 끝 번호는 사업장마다 날짜별로 001부터 센다.
 */
public record EstimateNumber(String value) {

    public static String prefixOf(LocalDate date) {
        return "Q-%s-".formatted(date.format(DateTimeFormatter.BASIC_ISO_DATE));
    }

    public static EstimateNumber first(LocalDate date) {
        return of(date, 1);
    }

    /** 같은 날짜의 마지막 견적번호 다음 번호를 만든다. */
    public static EstimateNumber next(LocalDate date, String lastNumber) {
        return of(date, Integer.parseInt(lastNumber.substring(prefixOf(date).length())) + 1);
    }

    private static EstimateNumber of(LocalDate date, int sequence) {
        return new EstimateNumber(prefixOf(date) + "%03d".formatted(sequence));
    }
}
