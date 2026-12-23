package com.karthick.pharmacy.repository;

import com.karthick.pharmacy.model.Prescription;
import com.karthick.pharmacy.model.PrescriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrescriptionRepository extends JpaRepository<Prescription, Long> {
    List<Prescription> findAllByOrderByCreatedAtDesc();

    List<Prescription> findByStatus(PrescriptionStatus status);

    long countByStatus(PrescriptionStatus status);
}
