package com.ownernote.business.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class BankCodeTest {

    @Test
    @DisplayName("은행 코드는 중복 없이 세 자리 숫자로 구성된다")
    void bankCodesAreUniqueThreeDigitStrings() {
        assertThat(BankCode.values())
                .extracting(BankCode::getCode)
                .doesNotHaveDuplicates()
                .allMatch(code -> code.matches("[0-9]{3}"));
    }

    @Test
    @DisplayName("은행별 금융결제원 코드와 한글명이 일치한다")
    void matchesExpectedDisplayNames() {
        assertThat(BankCode.values())
                .extracting(BankCode::name, BankCode::getCode, BankCode::getDisplayName)
                .containsExactlyInAnyOrder(
                        tuple("KDB", "002", "한국산업은행"),
                        tuple("IBK", "003", "IBK기업은행"),
                        tuple("KB", "004", "KB국민은행"),
                        tuple("SUHYEOP", "007", "Sh수협은행"),
                        tuple("NONGHYEOP", "011", "NH농협은행"),
                        tuple("LOCAL_NONGHYEOP", "012", "단위농협(지역농축협)"),
                        tuple("WOORI", "020", "우리은행"),
                        tuple("SC", "023", "SC제일은행"),
                        tuple("CITI", "027", "씨티은행"),
                        tuple("SUHYEOP_CENTRAL", "030", "수협중앙회"),
                        tuple("IM_BANK", "031", "iM뱅크(대구)"),
                        tuple("BUSAN", "032", "부산은행"),
                        tuple("GWANGJU", "034", "광주은행"),
                        tuple("JEJU", "035", "제주은행"),
                        tuple("JEONBUK", "037", "전북은행"),
                        tuple("GYEONGNAM", "039", "경남은행"),
                        tuple("SAEMAUL", "045", "새마을금고"),
                        tuple("CREDIT_UNION", "048", "신협"),
                        tuple("SAVINGS_BANK", "050", "저축은행중앙회"),
                        tuple("FORESTRY_COOPERATIVE", "064", "산림조합"),
                        tuple("POST", "071", "우체국예금보험"),
                        tuple("HANA", "081", "하나은행"),
                        tuple("SHINHAN", "088", "신한은행"),
                        tuple("K_BANK", "089", "케이뱅크"),
                        tuple("KAKAO_BANK", "090", "카카오뱅크"),
                        tuple("TOSS_BANK", "092", "토스뱅크"));
    }
}
