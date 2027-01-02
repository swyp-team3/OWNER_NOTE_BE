package com.ownernote.support;

import com.ownernote.business.domain.BankCode;
import com.ownernote.estimate.domain.DepositType;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateAmounts;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.estimate.domain.EstimateSendHistory;
import com.ownernote.estimate.domain.EstimateStatus;
import com.ownernote.estimate.domain.SendChannel;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 거래에 딸린 견적서와 발송 이력을 만든다.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class EstimateFixture {

    public static Estimate estimate(Long dealId, String customerName, long totalAmount) {
        return Estimate.builder()
                .dealId(dealId)
                .estimateNumber(UUID.randomUUID().toString().substring(0, 20))
                .title("견적")
                .supplierName("오너노트")
                .supplierPhone("010-0000-0000")
                .bank(BankCode.KB)
                .accountNumber("123-456")
                .accountHolder("홍길동")
                .customerName(customerName)
                .supplyAmount(new Money(totalAmount))
                .vatAmount(Money.ZERO)
                .totalAmount(new Money(totalAmount))
                .depositType(DepositType.NONE)
                .depositAmount(Money.ZERO)
                .items(List.of(EstimateItem.create(null, "품목", BigDecimal.ONE, "식", new Money(totalAmount), VatType.EXCLUSIVE, 1)))
                .build();
    }

    /**
     * 공급가액과 세액을 정한 견적서를 만든다. 합계는 공급가액과 세액의 합이다.
     */
    public static Estimate estimateWithVat(Long dealId, long supplyAmount, long vatAmount) {
        Estimate estimate = estimate(dealId, "고객", supplyAmount + vatAmount);
        ReflectionTestUtils.setField(estimate, "supplyAmount", new Money(supplyAmount));
        ReflectionTestUtils.setField(estimate, "vatAmount", new Money(vatAmount));
        return estimate;
    }

    /**
     * 품목으로 금액을 계산한 견적서를 만든다. 계약금은 직접 입력한 금액이다.
     */
    public static Estimate estimateWithItems(Long dealId, String customerName, long depositAmount, EstimateItem... items) {
        List<EstimateItem> itemList = List.of(items);
        EstimateAmounts amounts = EstimateAmounts.calculate(itemList, DepositType.CUSTOM, new Money(depositAmount));
        return Estimate.builder()
                .dealId(dealId)
                .estimateNumber(UUID.randomUUID().toString().substring(0, 20))
                .title("견적")
                .supplierName("오너노트")
                .supplierPhone("010-0000-0000")
                .bank(BankCode.KB)
                .accountNumber("123-456")
                .accountHolder("홍길동")
                .customerName(customerName)
                .supplyAmount(amounts.supplyAmount())
                .vatAmount(amounts.vatAmount())
                .totalAmount(amounts.totalAmount())
                .depositType(DepositType.CUSTOM)
                .depositAmount(amounts.depositAmount())
                .items(itemList)
                .build();
    }

    /**
     * 수락된 견적서를 만든다. 수락 일시와 계약금 금액을 정한다.
     */
    public static Estimate acceptedEstimate(
            Long dealId,
            String customerName,
            long totalAmount,
            long depositAmount,
            LocalDateTime acceptedAt
    ) {
        Estimate estimate = estimate(dealId, customerName, totalAmount);
        ReflectionTestUtils.setField(estimate, "status", EstimateStatus.ACCEPTED);
        ReflectionTestUtils.setField(estimate, "acceptedAt", acceptedAt);
        ReflectionTestUtils.setField(estimate, "depositAmount", new Money(depositAmount));
        return estimate;
    }

    /**
     * 수정으로 대체되어 취소된 견적서를 만든다.
     */
    public static Estimate canceledEstimate(Long dealId, String customerName, long totalAmount) {
        Estimate estimate = estimate(dealId, customerName, totalAmount);
        ReflectionTestUtils.setField(estimate, "status", EstimateStatus.CANCELED);
        return estimate;
    }

    public static EstimateSendHistory sendHistory(Long estimateId, LocalDateTime sendRequestedAt) {
        return EstimateSendHistory.create(estimateId, SendChannel.KAKAO, "견적서를 보내드립니다.", sendRequestedAt);
    }
}
