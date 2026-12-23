package com.karthick.pharmacy.controller;

import com.karthick.pharmacy.service.ReportService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Controller
@RequestMapping("/reports")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("files", reports.fileNames());
        model.addAttribute("exportDir", reports.getExportDir().toAbsolutePath().normalize().toString());
        return "reports";
    }

    @PostMapping("/export")
    public String export(RedirectAttributes ra) {
        List<String> written = reports.exportAll();
        ra.addFlashAttribute("message", "Exported " + written.size() + " files to "
                + reports.getExportDir().toAbsolutePath().normalize());
        return "redirect:/reports";
    }

    @GetMapping("/download/{name}")
    public ResponseEntity<byte[]> download(@PathVariable String name) {
        String csv = reports.buildAll().get(name);
        if (csv == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + name + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
