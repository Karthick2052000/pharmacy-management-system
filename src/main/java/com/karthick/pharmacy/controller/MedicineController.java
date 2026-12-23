package com.karthick.pharmacy.controller;

import com.karthick.pharmacy.model.Medicine;
import com.karthick.pharmacy.repository.MedicineRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/medicines")
public class MedicineController {

    private final MedicineRepository medicines;

    public MedicineController(MedicineRepository medicines) {
        this.medicines = medicines;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q, Model model) {
        List<Medicine> list = (q == null || q.isBlank())
                ? medicines.findAll(Sort.by("name"))
                : medicines.findByNameContainingIgnoreCaseOrCategoryContainingIgnoreCase(q.trim(), q.trim());
        model.addAttribute("medicines", list);
        model.addAttribute("q", q == null ? "" : q);
        return "medicines";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("medicine", new Medicine());
        return "medicine-form";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model, RedirectAttributes ra) {
        return medicines.findById(id).map(m -> {
            model.addAttribute("medicine", m);
            return "medicine-form";
        }).orElseGet(() -> {
            ra.addFlashAttribute("error", "Medicine not found");
            return "redirect:/medicines";
        });
    }

    @PostMapping("/save")
    public String save(@Valid @ModelAttribute("medicine") Medicine medicine, BindingResult result,
                       RedirectAttributes ra) {
        if (result.hasErrors()) {
            return "medicine-form";
        }
        boolean isNew = medicine.getId() == null;
        medicines.save(medicine);
        ra.addFlashAttribute("message", "Medicine " + (isNew ? "added: " : "updated: ") + medicine.getName());
        return "redirect:/medicines";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes ra) {
        try {
            medicines.deleteById(id);
            ra.addFlashAttribute("message", "Medicine deleted");
        } catch (DataIntegrityViolationException e) {
            ra.addFlashAttribute("error", "Cannot delete: this medicine is used in prescriptions");
        }
        return "redirect:/medicines";
    }
}
