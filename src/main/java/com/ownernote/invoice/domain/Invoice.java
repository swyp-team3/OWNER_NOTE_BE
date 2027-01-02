package com.ownernote.invoice.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Invoice extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long invoiceId;

    @Column(nullable = false, unique = true)
    private Long dealId;

    @Column(nullable = false, length = 20)
    private String invoiceNumber;

    private Money supplyAmount;

    private Money vatAmount;

    private Money totalAmount;

    private Money paidAmountAtIssue;

    private Money billingAmount;

    @Column(length = 1000)
    private String message;

    private LocalDateTime sendRequestedAt;

    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<InvoiceAdjustment> adjustments = new ArrayList<>();

    @Builder
    private Invoice(
            Long dealId,
            String invoiceNumber,
            Money supplyAmount,
            Money vatAmount,
            Money totalAmount,
            Money paidAmountAtIssue,
            Money billingAmount,
            String message,
            LocalDateTime sendRequestedAt,
            List<InvoiceAdjustment> adjustments
    ) {
        this.dealId = dealId;
        this.invoiceNumber = invoiceNumber;
        this.supplyAmount = supplyAmount;
        this.vatAmount = vatAmount;
        this.totalAmount = totalAmount;
        this.paidAmountAtIssue = paidAmountAtIssue;
        this.billingAmount = billingAmount;
        this.message = message;
        this.sendRequestedAt = sendRequestedAt;
        if (adjustments != null) {
            addAdjustments(adjustments);
        }
    }

    /**
     * 계산한 금액으로 청구서를 발행한다. 합계는 계산 결과의 공급가액과 세액을 더한 값이다.
     */
    public static Invoice issue(
            Long dealId,
            String invoiceNumber,
            InvoiceDraft draft,
            String message,
            LocalDateTime sendRequestedAt
    ) {
        return Invoice.builder()
                .dealId(dealId)
                .invoiceNumber(invoiceNumber)
                .supplyAmount(draft.supplyAmount())
                .vatAmount(draft.vatAmount())
                .totalAmount(draft.totalAmount())
                .paidAmountAtIssue(draft.paidAmountAtIssue())
                .billingAmount(draft.billingAmount())
                .message(message)
                .sendRequestedAt(sendRequestedAt)
                .adjustments(draft.adjustments())
                .build();
    }

    /**
     * 청구서 번호는 발송일과 거래 ID로 만든다. 거래당 청구서가 하나라 번호가 겹치지 않는다.
     */
    public static String numberOf(LocalDate issuedDate, Long dealId) {
        return "I-%s-%d".formatted(issuedDate.format(DateTimeFormatter.BASIC_ISO_DATE), dealId);
    }

    public List<InvoiceAdjustment> getAdjustments() {
        return Collections.unmodifiableList(adjustments);
    }

    private void addAdjustments(List<InvoiceAdjustment> adjustments) {
        adjustments.forEach(adjustment -> {
            adjustment.assignTo(this);
            this.adjustments.add(adjustment);
        });
    }
}
