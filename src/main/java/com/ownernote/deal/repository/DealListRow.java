package com.ownernote.deal.repository;

import com.ownernote.deal.domain.DealStatus;
import com.ownernote.global.domain.Money;

public interface DealListRow {

    Long getDealId();

    String getName();

    DealStatus getStatus();

    String getCustomerName();

    Money getTotalAmount();
}
