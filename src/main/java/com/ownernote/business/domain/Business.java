package com.ownernote.business.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.VatType;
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

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Business extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long businessId;

    @Column(nullable = false, unique = true)
    private Long memberId;

    @Column(length = 100)
    private String businessName;

    @Column(length = 100)
    private String representativeName;

    @Column(length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private BankCode bank;

    @Column(length = 50)
    private String accountNumber;

    @Column(length = 100)
    private String accountHolder;

    @Column(length = 12)
    private String registrationNumber;

    private String businessAddress;

    @Column(length = 100)
    private String businessType;

    @Column(length = 100)
    private String businessCategory;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private VatType defaultVatType;

    public static Business create(Long memberId) {
        Business business = new Business();
        business.memberId = memberId;
        return business;
    }
}
