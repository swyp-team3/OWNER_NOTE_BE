package com.ownernote.estimate.repository;

import com.ownernote.estimate.domain.Estimate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstimateRepository extends JpaRepository<Estimate, Long> {
}
