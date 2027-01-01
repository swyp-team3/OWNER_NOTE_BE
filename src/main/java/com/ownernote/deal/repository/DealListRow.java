package com.ownernote.deal.repository;

import com.ownernote.deal.domain.DealStatus;
import com.ownernote.global.domain.Money;

import java.time.LocalDateTime;

public interface DealListRow {

    Long getDealId();

    String getName();

    DealStatus getStatus();

    LocalDateTime getStatusChangedAt();

    String getCustomerName();

    Money getTotalAmount();
}
