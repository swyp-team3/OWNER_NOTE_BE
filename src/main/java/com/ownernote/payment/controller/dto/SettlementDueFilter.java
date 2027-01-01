package com.ownernote.payment.controller.dto;

public enum SettlementDueFilter {
    ALL,
    OVERDUE,
    TODAY,
    /** 한국 날짜 기준 오늘부터 이번 주 일요일까지입니다. */
    THIS_WEEK
}
