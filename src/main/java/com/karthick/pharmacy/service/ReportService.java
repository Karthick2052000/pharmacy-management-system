package com.karthick.pharmacy.service;

import com.karthick.pharmacy.model.Medicine;
import com.karthick.pharmacy.model.Prescription;
import com.karthick.pharmacy.model.PrescriptionItem;
import com.karthick.pharmacy.repository.MedicineRepository;
import com.karthick.pharmacy.repository.PrescriptionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds the CSV files that Power BI imports. */
@Service
public class ReportService {

    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MedicineRepository medicines;
    private final PrescriptionRepository prescriptions;
    private final Path exportDir;

    public ReportService(MedicineRepository medicines, PrescriptionRepository prescriptions,
                         @Value("${pharmacy.export-dir:powerbi-exports}") String exportDir) {
        this.medicines = medicines;
        this.prescriptions = prescriptions;
        this.exportDir = Path.of(exportDir);
    }

    public Path getExportDir() {
        return exportDir;
    }

    public List<String> fileNames() {
        return new ArrayList<>(List.of("inventory", "prescriptions", "prescription_items"));
    }

    @Transactional(readOnly = true)
    public Map<String, String> buildAll() {
        Map<String, String> out = new LinkedHashMap<>();
        out.put("inventory", inventoryCsv());
        out.put("prescriptions", prescriptionsCsv());
        out.put("prescription_items", itemsCsv());
        return out;
    }

    /** Runs every night at 01:00 and once at startup. */
    @Scheduled(cron = "0 0 1 * * *")
    @Transactional(readOnly = true)
    public List<String> exportAll() {
        List<String> written = new ArrayList<>();
        try {
            Files.createDirectories(exportDir);
            for (Map.Entry<String, String> e : buildAll().entrySet()) {
                Files.writeString(exportDir.resolve(e.getKey() + ".csv"), e.getValue(), StandardCharsets.UTF_8);
                written.add(e.getKey() + ".csv");
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return written;
    }

    private String inventoryCsv() {
        StringBuilder sb = new StringBuilder(
                "medicine_id,name,category,supplier,price,quantity,reorder_level,expiry_date,days_to_expiry,stock_status,stock_value\n");
        for (Medicine m : medicines.findAll()) {
            String status = m.isExpired() ? "Expired" : m.isLowStock() ? "Low Stock" : "In Stock";
            sb.append(row(m.getId(), m.getName(), m.getCategory(), m.getSupplier(), m.getPrice(), m.getQuantity(),
                    m.getReorderLevel(), m.getExpiryDate(), m.getDaysToExpiry(), status, m.getStockValue()));
        }
        return sb.toString();
    }

    private String prescriptionsCsv() {
        StringBuilder sb = new StringBuilder(
                "prescription_id,patient_name,doctor_name,created_at,created_date,status,created_by,processed_by,processed_at,item_count,total_amount\n");
        for (Prescription p : prescriptions.findAllByOrderByCreatedAtDesc()) {
            sb.append(row(p.getId(), p.getPatientName(), p.getDoctorName(), p.getCreatedAt().format(DT),
                    p.getCreatedAt().toLocalDate(), p.getStatus(), p.getCreatedBy(), p.getProcessedBy(),
                    p.getProcessedAt() == null ? "" : p.getProcessedAt().format(DT), p.getItems().size(), p.getTotal()));
        }
        return sb.toString();
    }

    private String itemsCsv() {
        StringBuilder sb = new StringBuilder(
                "prescription_id,created_date,status,medicine_id,medicine,category,quantity,unit_price,line_total\n");
        for (Prescription p : prescriptions.findAllByOrderByCreatedAtDesc()) {
            for (PrescriptionItem i : p.getItems()) {
                sb.append(row(p.getId(), p.getCreatedAt().toLocalDate(), p.getStatus(), i.getMedicine().getId(),
                        i.getMedicine().getName(), i.getMedicine().getCategory(), i.getQuantity(),
                        i.getUnitPrice(), i.getLineTotal()));
            }
        }
        return sb.toString();
    }

    private String row(Object... values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            String v = values[i] == null ? "" : String.valueOf(values[i]);
            sb.append('"').append(v.replace("\"", "\"\"")).append('"');
        }
        return sb.append('\n').toString();
    }
}
