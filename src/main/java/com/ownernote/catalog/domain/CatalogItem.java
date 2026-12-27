package com.ownernote.catalog.domain;

import com.ownernote.global.domain.BaseTimeEntity;
import com.ownernote.global.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CatalogItem extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long catalogItemId;

    @Column(nullable = false)
    private Long businessId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false)
    private Money defaultPrice;

    @Column(length = 20)
    private String unit;

    public static CatalogItem create(Long businessId, String name, Money defaultPrice, String unit) {
        CatalogItem catalogItem = new CatalogItem();
        catalogItem.businessId = businessId;
        catalogItem.name = name;
        catalogItem.defaultPrice = defaultPrice;
        catalogItem.unit = unit;
        return catalogItem;
    }
}
