package com.ownernote.invoice.repository;

import com.ownernote.invoice.domain.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    boolean existsByDealId(Long dealId);

    @Query("""
            select i.dealId as dealId, a.adjustmentType as adjustmentType, a.amount as amount
            from Invoice i
            join i.adjustments a
            where i.dealId in :dealIds
            """)
    List<InvoiceAdjustmentRow> findAdjustmentsByDealIds(@Param("dealIds") Collection<Long> dealIds);
}
