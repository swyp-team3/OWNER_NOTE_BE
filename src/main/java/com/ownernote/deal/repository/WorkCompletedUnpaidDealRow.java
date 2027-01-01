package com.ownernote.deal.repository;

import com.ownernote.deal.domain.DealStatus;
import com.ownernote.global.domain.Money;

import java.time.LocalDate;

public interface WorkCompletedUnpaidDealRow {

    Long getDealId();

    String getName();

    String getCustomerName();

    DealStatus getStatus();

    LocalDate getPaymentDueDate();

    Money getTotalAmount();
}
