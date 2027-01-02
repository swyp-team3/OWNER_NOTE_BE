package com.ownernote.customer.repository;

import com.ownernote.customer.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    boolean existsByCustomerIdAndBusinessId(Long customerId, Long businessId);
}
