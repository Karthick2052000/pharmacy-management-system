package com.karthick.pharmacy.controller;

import com.karthick.pharmacy.model.Prescription;
import com.karthick.pharmacy.model.PrescriptionStatus;
import com.karthick.pharmacy.repository.MedicineRepository;
import com.karthick.pharmacy.repository.PrescriptionRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.time.LocalDate;

@Controller
public class DashboardController {

    private final MedicineRepository medicines;
    private final PrescriptionRepository prescriptions;

    public DashboardController(MedicineRepository medicines, PrescriptionRepository prescriptions) {
        this.medicines = medicines;
        this.prescriptions = prescriptions;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        BigDecimal revenue = BigDecimal.ZERO;
        for (Prescription p : prescriptions.findByStatus(PrescriptionStatus.DISPENSED)) {
            revenue = revenue.add(p.getTotal());
        }
        var lowStock = medicines.findLowStock();
        var expiring = medicines.findByExpiryDateBetweenOrderByExpiryDate(LocalDate.now(), LocalDate.now().plusDays(60));

        model.addAttribute("totalMedicines", medicines.count());
        model.addAttribute("lowStock", lowStock);
        model.addAttribute("expiring", expiring);
        model.addAttribute("pendingCount", prescriptions.countByStatus(PrescriptionStatus.PENDING));
        model.addAttribute("dispensedCount", prescriptions.countByStatus(PrescriptionStatus.DISPENSED));
        model.addAttribute("revenue", revenue);
        return "dashboard";
    }
}
