package com.ownernote.support;

import com.ownernote.business.domain.BankCode;
import com.ownernote.business.domain.Business;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 견적서를 보낼 수 있도록 필수 정보를 채운 사업장을 만든다.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class BusinessFixture {

    public static Business business(Long memberId) {
        // 사업장 정보를 저장하는 기능이 아직 없어 필드를 직접 채운다.
        Business business = Business.create(memberId);
        ReflectionTestUtils.setField(business, "businessName", "맑은 청소");
        ReflectionTestUtils.setField(business, "representativeName", "김사장");
        ReflectionTestUtils.setField(business, "businessAddress", "서울시 예시로 10");
        ReflectionTestUtils.setField(business, "phone", "010-0000-0000");
        ReflectionTestUtils.setField(business, "bank", BankCode.KB);
        ReflectionTestUtils.setField(business, "accountNumber", "000-000-0000");
        ReflectionTestUtils.setField(business, "accountHolder", "김사장");
        return business;
    }
}
