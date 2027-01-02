package com.ownernote.deal.repository;

import com.ownernote.deal.domain.Deal;
import com.ownernote.deal.domain.DealStatus;
import com.ownernote.estimate.domain.EstimateStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DealRepository extends JpaRepository<Deal, Long> {

    @Query("""
            select d from Deal d join Business b on b.businessId = d.businessId
            where b.memberId = :memberId and d.dealId = :dealId
            """)
    Optional<Deal> findByMemberIdAndDealId(@Param("memberId") Long memberId, @Param("dealId") Long dealId);

    @Query("""
            select d from Deal d join Business b on b.businessId = d.businessId
            where b.memberId = :memberId
            """)
    Page<Deal> findAllByMemberId(@Param("memberId") Long memberId, Pageable pageable);

    @Query("""
            select d.status as status, count(d) as dealCount
            from Deal d
            join Business b on d.businessId = b.businessId
            where b.memberId = :memberId
            group by d.status
            """)
    List<DealStatusCount> countByStatus(@Param("memberId") Long memberId);

    @Query("""
            select count(d)
            from Deal d
            join Business b on d.businessId = b.businessId
            where b.memberId = :memberId
              and d.status = :status
              and d.scheduledAt >= :from
              and d.scheduledAt < :to
            """)
    long countScheduledBetween(
            @Param("memberId") Long memberId,
            @Param("status") DealStatus status,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to
    );

    @Query("""
            select count(d)
            from Deal d
            join Business b on d.businessId = b.businessId
            where b.memberId = :memberId
              and d.status = :status
              and d.paymentDueDate < :date
            """)
    long countPaymentDueBefore(
            @Param("memberId") Long memberId,
            @Param("status") DealStatus status,
            @Param("date") LocalDate date
    );

    @Query("""
            select d.dealId as dealId, d.name as name, d.status as status,
                   d.statusChangedAt as statusChangedAt,
                   e.customerName as customerName, e.totalAmount as totalAmount
            from Deal d
            join Business b on d.businessId = b.businessId
            join Estimate e on e.dealId = d.dealId and e.status <> :canceled
            where b.memberId = :memberId
              and (:status is null or d.status = :status)
              and d.dealId in (
                  select sentEstimate.dealId
                  from Estimate sentEstimate
                  join EstimateSendHistory h on h.estimateId = sentEstimate.estimateId
                  group by sentEstimate.dealId
                  having min(h.sendRequestedAt) >= :from and min(h.sendRequestedAt) < :to
              )
            order by d.statusChangedAt desc
            """)
    List<DealListRow> findMonthlyDeals(
            @Param("memberId") Long memberId,
            @Param("status") DealStatus status,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("canceled") EstimateStatus canceled);

    @Query("""
            select d.dealId as dealId, d.name as name,
                   e.customerName as customerName, d.scheduledAt as scheduledAt
            from Deal d
            join Business b on d.businessId = b.businessId
            join Estimate e on e.dealId = d.dealId and e.status <> :canceled
            where b.memberId = :memberId
              and d.status = :status
            order by case when d.scheduledAt is null then 1 else 0 end, d.scheduledAt asc, d.dealId desc
            """)
    List<ScheduledDealRow> findDealsByStatusOrderedBySchedule(
            @Param("memberId") Long memberId,
            @Param("status") DealStatus status,
            @Param("canceled") EstimateStatus canceled);

    @Query("""
            select d.dealId as dealId, d.name as name, e.customerName as customerName,
                   d.status as status, d.paymentDueDate as paymentDueDate, e.totalAmount as totalAmount
            from Deal d
            join Business b on d.businessId = b.businessId
            join Estimate e on e.dealId = d.dealId and e.status <> :canceled
            where b.memberId = :memberId
              and d.status in (:paymentPending, :workCompleted)
            order by case
                         when d.status = :paymentPending and d.paymentDueDate is not null then 0
                         when d.status = :paymentPending then 1
                         else 2
                     end,
                     case when d.status = :paymentPending then d.paymentDueDate end asc,
                     d.dealId desc
            """)
    List<WorkCompletedUnpaidDealRow> findWorkCompletedUnpaidDeals(
            @Param("memberId") Long memberId,
            @Param("paymentPending") DealStatus paymentPending,
            @Param("workCompleted") DealStatus workCompleted,
            @Param("canceled") EstimateStatus canceled);
}
