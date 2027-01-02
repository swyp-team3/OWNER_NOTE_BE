package com.ownernote.payment.repository;

import com.ownernote.payment.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByDealIdOrderByPaidDateAscPaymentIdAsc(Long dealId);

    @Query("""
            select p.dealId as dealId, p.amount as amount
            from Payment p
            where p.dealId in :dealIds
            """)
    List<PaymentAmountRow> findAmountsByDealIds(@Param("dealIds") Collection<Long> dealIds);
}
