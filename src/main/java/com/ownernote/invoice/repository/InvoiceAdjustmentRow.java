package com.ownernote.invoice.repository;

import com.ownernote.global.domain.Money;
import com.ownernote.invoice.domain.AdjustmentType;

public interface InvoiceAdjustmentRow {

    Long getDealId();

    AdjustmentType getAdjustmentType();

    Money getAmount();
}
