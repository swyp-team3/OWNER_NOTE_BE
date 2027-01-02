package com.ownernote.payment.repository;

import com.ownernote.global.domain.Money;

public interface PaymentAmountRow {

    Long getDealId();

    Money getAmount();
}
