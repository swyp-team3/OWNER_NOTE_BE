package com.ownernote.business.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;
import java.util.Optional;

@Getter
@RequiredArgsConstructor
public enum BankCode {
    KDB("002", "한국산업은행"),
    IBK("003", "IBK기업은행"),
    KB("004", "KB국민은행"),
    SUHYEOP("007", "Sh수협은행"),
    NONGHYEOP("011", "NH농협은행"),
    LOCAL_NONGHYEOP("012", "단위농협(지역농축협)"),
    WOORI("020", "우리은행"),
    SC("023", "SC제일은행"),
    CITI("027", "씨티은행"),
    SUHYEOP_CENTRAL("030", "수협중앙회"),
    IM_BANK("031", "iM뱅크(대구)"),
    BUSAN("032", "부산은행"),
    GWANGJU("034", "광주은행"),
    JEJU("035", "제주은행"),
    JEONBUK("037", "전북은행"),
    GYEONGNAM("039", "경남은행"),
    SAEMAUL("045", "새마을금고"),
    CREDIT_UNION("048", "신협"),
    SAVINGS_BANK("050", "저축은행중앙회"),
    FORESTRY_COOPERATIVE("064", "산림조합"),
    POST("071", "우체국예금보험"),
    HANA("081", "하나은행"),
    SHINHAN("088", "신한은행"),
    K_BANK("089", "케이뱅크"),
    KAKAO_BANK("090", "카카오뱅크"),
    TOSS_BANK("092", "토스뱅크");

    private final String code;
    private final String displayName;

    public static Optional<BankCode> findByDisplayName(String displayName) {
        return Arrays.stream(values())
                .filter(bank -> bank.displayName.equals(displayName))
                .findFirst();
    }
}
