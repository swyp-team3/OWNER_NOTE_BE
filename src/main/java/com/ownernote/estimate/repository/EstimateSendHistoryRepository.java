package com.ownernote.estimate.repository;

import com.ownernote.estimate.domain.EstimateSendHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EstimateSendHistoryRepository extends JpaRepository<EstimateSendHistory, Long> {

    Optional<EstimateSendHistory> findFirstByEstimateIdOrderByEstimateSendHistoryId(Long estimateId);
}
