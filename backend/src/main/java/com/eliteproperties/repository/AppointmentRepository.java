package com.eliteproperties.repository;

import com.eliteproperties.entity.Appointment;
import java.time.Instant;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AppointmentRepository extends JpaRepository<Appointment, String>, JpaSpecificationExecutor<Appointment> {
    long countByStatus(String status);
    long countByUserId(String userId);
    long countByStatusInAndStartsAtAfter(Collection<String> statuses, Instant after);
    boolean existsByPropertyIdAndStartsAtAndStatusIn(String propertyId, Instant startsAt, Collection<String> statuses);
}
