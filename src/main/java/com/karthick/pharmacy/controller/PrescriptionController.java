package com.karthick.pharmacy.controller;

import com.karthick.pharmacy.model.Prescription;
import com.karthick.pharmacy.repository.MedicineRepository;
import com.karthick.pharmacy.repository.PrescriptionRepository;
import com.karthick.pharmacy.service.BusinessException;
import com.karthick.pharmacy.service.PrescriptionService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/prescriptions")
public class PrescriptionController {

    private final PrescriptionService service;
    private final PrescriptionRepository prescriptions;
    private final MedicineRepository medicines;

    public PrescriptionController(PrescriptionService service, PrescriptionRepository prescriptions,
                                  MedicineRepository medicines) {
        this.service = service;
        this.prescriptions = prescriptions;
        this.medicines = medicines;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("prescriptions", prescriptions.findAllByOrderByCreatedAtDesc());
        return "prescriptions";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("medicines", medicines.findAll(Sort.by("name")));
        return "prescription-form";
    }

    @PostMapping
    public String create(@RequestParam String patientName,
                         @RequestParam String doctorName,
                         @RequestParam(required = false) List<Long> medicineId,
                         @RequestParam(required = false) List<Integer> quantity,
                         Principal principal, RedirectAttributes ra) {
        try {
            Prescription p = service.create(patientName, doctorName, medicineId, quantity, principal.getName());
            ra.addFlashAttribute("message", "Prescription #" + p.getId() + " created");
            return "redirect:/prescriptions/" + p.getId();
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/prescriptions/new";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model, RedirectAttributes ra) {
        try {
            model.addAttribute("p", service.get(id));
            return "prescription-detail";
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/prescriptions";
        }
    }

    @PostMapping("/{id}/dispense")
    public String dispense(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        try {
            service.dispense(id, principal.getName());
            ra.addFlashAttribute("message", "Prescription dispensed and stock updated");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/prescriptions/" + id;
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, Principal principal, RedirectAttributes ra) {
        try {
            service.reject(id, principal.getName());
            ra.addFlashAttribute("message", "Prescription rejected");
        } catch (BusinessException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/prescriptions/" + id;
    }
}
