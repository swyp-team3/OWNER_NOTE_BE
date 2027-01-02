package com.ownernote.estimate.repository;

import com.ownernote.estimate.domain.Estimate;
import com.ownernote.estimate.domain.EstimateStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EstimateRepository extends JpaRepository<Estimate, Long> {

    Optional<Estimate> findByDealIdAndStatusNot(Long dealId, EstimateStatus status);
}
