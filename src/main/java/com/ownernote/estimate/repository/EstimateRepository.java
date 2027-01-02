package com.ownernote.estimate.repository;

import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EstimateRepository extends JpaRepository<Estimate, Long> {

    Optional<Estimate> findByDealIdAndStatusNot(Long dealId, EstimateStatus status);

    Optional<Estimate> findFirstByDealIdOrderByEstimateId(Long dealId);

    /** 사업장에서 prefix로 시작하는 견적번호 중 끝 번호가 가장 큰 것을 찾는다. 999 다음의 1000도 비교할 수 있게 길이부터 본다. */
    @Query("""
            select e.estimateNumber
            from Estimate e
            join Deal d on d.dealId = e.dealId
            where d.businessId = :businessId
              and e.estimateNumber like concat(:prefix, '%')
            order by length(e.estimateNumber) desc, e.estimateNumber desc
            limit 1
            """)
    Optional<String> findLastEstimateNumber(@Param("businessId") Long businessId, @Param("prefix") String prefix);
}
