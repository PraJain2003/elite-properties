package com.eliteproperties.repository;

import com.eliteproperties.entity.Enquiry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface EnquiryRepository extends JpaRepository<Enquiry, String>, JpaSpecificationExecutor<Enquiry> {
    long countByStatus(String status);
}
