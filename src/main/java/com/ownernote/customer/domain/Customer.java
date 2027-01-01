package com.ownernote.customer.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Customer extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long customerId;

    @Column(nullable = false)
    private Long businessId;

    @Column(length = 100)
    private String name;

    @Column(length = 20)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CustomerType customerType;

    @Column(length = 100)
    private String companyName;

    @Column(length = 12)
    private String registrationNumber;

    private String defaultAddress;

    @Builder
    private Customer(
            Long businessId,
            String name,
            String phone,
            CustomerType customerType,
            String companyName,
            String registrationNumber,
            String defaultAddress
    ) {
        this.businessId = businessId;
        this.name = name;
        this.phone = phone;
        this.customerType = customerType;
        this.companyName = companyName;
        this.registrationNumber = registrationNumber;
        this.defaultAddress = defaultAddress;
    }
}
