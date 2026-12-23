package com.karthick.pharmacy.service;

import com.karthick.pharmacy.model.Medicine;
import com.karthick.pharmacy.model.Prescription;
import com.karthick.pharmacy.model.PrescriptionItem;
import com.karthick.pharmacy.model.PrescriptionStatus;
import com.karthick.pharmacy.repository.MedicineRepository;
import com.karthick.pharmacy.repository.PrescriptionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PrescriptionService {

    private final PrescriptionRepository prescriptions;
    private final MedicineRepository medicines;

    public PrescriptionService(PrescriptionRepository prescriptions, MedicineRepository medicines) {
        this.prescriptions = prescriptions;
        this.medicines = medicines;
    }

    @Transactional
    public Prescription create(String patient, String doctor, List<Long> medicineIds,
                               List<Integer> quantities, String username) {
        if (patient == null || patient.isBlank()) {
            throw new BusinessException("Patient name is required");
        }
        if (doctor == null || doctor.isBlank()) {
            throw new BusinessException("Doctor name is required");
        }
        Prescription p = new Prescription();
        p.setPatientName(patient.trim());
        p.setDoctorName(doctor.trim());
        p.setCreatedBy(username);

        if (medicineIds != null && quantities != null) {
            for (int i = 0; i < medicineIds.size() && i < quantities.size(); i++) {
                Long medicineId = medicineIds.get(i);
                Integer qty = quantities.get(i);
                if (medicineId == null || qty == null || qty <= 0) {
                    continue;
                }
                Medicine m = medicines.findById(medicineId)
                        .orElseThrow(() -> new BusinessException("Medicine not found"));
                p.addItem(m, qty);
            }
        }
        if (p.getItems().isEmpty()) {
            throw new BusinessException("Add at least one medicine with a quantity greater than 0");
        }
        return prescriptions.save(p);
    }

    @Transactional(readOnly = true)
    public Prescription get(Long id) {
        return prescriptions.findById(id).orElseThrow(() -> new BusinessException("Prescription not found"));
    }

    /** Checks stock + expiry for every line, then reduces stock and marks the prescription as DISPENSED. */
    @Transactional
    public Prescription dispense(Long id, String username) {
        Prescription p = get(id);
        if (p.getStatus() != PrescriptionStatus.PENDING) {
            throw new BusinessException("Prescription is already " + p.getStatus());
        }
        for (PrescriptionItem item : p.getItems()) {
            Medicine m = item.getMedicine();
            if (m.isExpired()) {
                throw new BusinessException("Cannot dispense expired medicine: " + m.getName());
            }
            if (m.getQuantity() < item.getQuantity()) {
                throw new BusinessException("Insufficient stock for " + m.getName()
                        + " (available " + m.getQuantity() + ", needed " + item.getQuantity() + ")");
            }
        }
        for (PrescriptionItem item : p.getItems()) {
            Medicine m = item.getMedicine();
            m.setQuantity(m.getQuantity() - item.getQuantity());
            item.setUnitPrice(m.getPrice());
            medicines.save(m);
        }
        p.setStatus(PrescriptionStatus.DISPENSED);
        p.setProcessedBy(username);
        p.setProcessedAt(LocalDateTime.now());
        return prescriptions.save(p);
    }

    @Transactional
    public Prescription reject(Long id, String username) {
        Prescription p = get(id);
        if (p.getStatus() != PrescriptionStatus.PENDING) {
            throw new BusinessException("Prescription is already " + p.getStatus());
        }
        p.setStatus(PrescriptionStatus.REJECTED);
        p.setProcessedBy(username);
        p.setProcessedAt(LocalDateTime.now());
        return prescriptions.save(p);
    }
}
