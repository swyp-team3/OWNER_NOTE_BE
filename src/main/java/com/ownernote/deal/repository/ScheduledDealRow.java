package com.ownernote.deal.repository;

import java.time.LocalDate;

public interface ScheduledDealRow {

    Long getDealId();

    String getName();

    String getCustomerName();

    LocalDate getScheduledDate();
}
