package com.ownernote;

import com.ownernote.business.domain.BankCode;
import com.ownernote.estimate.domain.DepositType;
import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateItem;
import com.ownernote.global.domain.Money;
import com.ownernote.global.domain.VatType;
import com.ownernote.invoice.domain.AdjustmentType;
import com.ownernote.invoice.domain.Invoice;
import com.ownernote.invoice.domain.InvoiceAdjustment;
import com.ownernote.member.domain.Member;
import com.ownernote.member.domain.OAuthProvider;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class EntityMappingTests {

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("견적서를 저장하면 품목과 금액, 생성·수정 일시가 함께 저장된다")
    void persistsEstimateWithItems() {
        Estimate estimate = Estimate.builder()
                .dealId(1L)
                .estimateNumber("E-20261227-001")
                .title("도배 견적")
                .supplierName("오너노트")
                .supplierPhone("010-0000-0000")
                .bank(BankCode.KB)
                .accountNumber("123-456")
                .accountHolder("홍길동")
                .supplyAmount(new Money(100_000))
                .vatAmount(new Money(10_000))
                .totalAmount(new Money(110_000))
                .depositType(DepositType.NONE)
                .depositAmount(Money.ZERO)
                .items(List.of(
                        EstimateItem.create(null, "장판", BigDecimal.ONE, "식", new Money(40_000), VatType.EXCLUSIVE, 2),
                        EstimateItem.create(null, "도배", BigDecimal.ONE, "식", new Money(60_000), VatType.EXCLUSIVE, 1)))
                .build();

        Long estimateId = entityManager.persistAndGetId(estimate, Long.class);
        entityManager.flush();
        entityManager.clear();

        Estimate found = entityManager.find(Estimate.class, estimateId);
        assertThat(found.getTotalAmount()).isEqualTo(new Money(110_000));
        assertThat(found.getItems()).extracting(EstimateItem::getName).containsExactly("도배", "장판");
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("청구서를 저장하면 조정 항목이 함께 저장되고 비어 있는 금액은 null로 유지된다")
    void persistsInvoiceWithAdjustments() {
        Invoice invoice = Invoice.builder()
                .dealId(1L)
                .invoiceNumber("B-20261227-001")
                .adjustments(List.of(InvoiceAdjustment.builder()
                        .adjustmentType(AdjustmentType.ADDITION)
                        .vatType(VatType.NOT_APPLICABLE)
                        .amount(new Money(50_000))
                        .build()))
                .build();

        Long invoiceId = entityManager.persistAndGetId(invoice, Long.class);
        entityManager.flush();
        entityManager.clear();

        Invoice found = entityManager.find(Invoice.class, invoiceId);
        assertThat(found.getAdjustments()).extracting(InvoiceAdjustment::getAmount)
                .containsExactly(new Money(50_000));
        assertThat(found.getBillingAmount()).isNull();
    }

    @Test
    @DisplayName("청구 조정 항목의 수량 단위를 저장하고 다시 읽을 수 있다")
    void persistsAdjustmentUnit() {
        Invoice invoice = Invoice.builder()
                .dealId(2L)
                .invoiceNumber("B-20261227-002")
                .adjustments(List.of(InvoiceAdjustment.builder()
                        .adjustmentType(AdjustmentType.ADDITION)
                        .unit("개")
                        .vatType(VatType.NOT_APPLICABLE)
                        .amount(new Money(10_000))
                        .build()))
                .build();

        Long invoiceId = entityManager.persistAndGetId(invoice, Long.class);
        entityManager.flush();
        entityManager.clear();

        Invoice found = entityManager.find(Invoice.class, invoiceId);
        assertThat(found.getAdjustments()).extracting(InvoiceAdjustment::getUnit).containsExactly("개");
    }

    @Test
    @DisplayName("같은 소셜 계정으로 회원을 두 번 저장할 수 없다")
    void rejectsDuplicateSocialAccount() {
        entityManager.persistAndFlush(Member.create(OAuthProvider.KAKAO, "social-1", null, null));

        assertThatThrownBy(() -> entityManager.persistAndFlush(
                Member.create(OAuthProvider.KAKAO, "social-1", null, null)))
                .isInstanceOf(ConstraintViolationException.class);
    }
}
