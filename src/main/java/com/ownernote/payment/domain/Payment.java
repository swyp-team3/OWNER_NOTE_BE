package com.ownernote.payment.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long paymentId;

    @Column(nullable = false)
    private Long dealId;

    @Column(nullable = false)
    private Money amount;

    @Column(nullable = false)
    private LocalDate paidDate;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PaymentMethod method;

    public static Payment create(Long dealId, Money amount, LocalDate paidDate, PaymentMethod method) {
        Payment payment = new Payment();
        payment.dealId = dealId;
        payment.amount = amount;
        payment.paidDate = paidDate;
        payment.method = method;
        return payment;
    }
}
