package com.ownernote.catalog.repository;

import com.ownernote.catalog.domain.CatalogItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogItemRepository extends JpaRepository<CatalogItem, Long> {

    boolean existsByCatalogItemIdAndBusinessId(Long catalogItemId, Long businessId);
}
