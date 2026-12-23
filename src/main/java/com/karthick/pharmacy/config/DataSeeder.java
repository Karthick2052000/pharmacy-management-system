package com.karthick.pharmacy.config;

import com.karthick.pharmacy.model.AppUser;
import com.karthick.pharmacy.model.Medicine;
import com.karthick.pharmacy.model.Prescription;
import com.karthick.pharmacy.model.PrescriptionStatus;
import com.karthick.pharmacy.repository.MedicineRepository;
import com.karthick.pharmacy.repository.PrescriptionRepository;
import com.karthick.pharmacy.repository.UserRepository;
import com.karthick.pharmacy.service.ReportService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Loads demo users, medicines and 150 historical prescriptions on first start so Power BI has data. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository users;
    private final MedicineRepository medicines;
    private final PrescriptionRepository prescriptions;
    private final PasswordEncoder encoder;
    private final ReportService reports;

    public DataSeeder(UserRepository users, MedicineRepository medicines, PrescriptionRepository prescriptions,
                      PasswordEncoder encoder, ReportService reports) {
        this.users = users;
        this.medicines = medicines;
        this.prescriptions = prescriptions;
        this.encoder = encoder;
        this.reports = reports;
    }

    @Override
    public void run(String... args) {
        if (users.count() == 0) {
            seedUsers();
            List<Medicine> meds = seedMedicines();
            seedPrescriptions(meds);
        }
        reports.exportAll();
    }

    private void seedUsers() {
        users.save(user("admin", "admin123", "Admin User", "ADMIN"));
        users.save(user("pharmacist", "pharma123", "Priya Pharmacist", "PHARMACIST"));
    }

    private AppUser user(String username, String password, String fullName, String role) {
        AppUser u = new AppUser();
        u.setUsername(username);
        u.setPassword(encoder.encode(password));
        u.setFullName(fullName);
        u.setRole(role);
        return u;
    }

    private List<Medicine> seedMedicines() {
        Object[][] data = {
            {"Paracetamol 500mg", "Pain Relief", "Apotex", "5.99", 400, 100, 600},
            {"Ibuprofen 200mg", "Pain Relief", "Advil Health", "8.49", 250, 80, 500},
            {"Amoxicillin 500mg", "Antibiotic", "Teva Canada", "18.75", 120, 50, 300},
            {"Azithromycin 250mg", "Antibiotic", "Pfizer Canada", "24.90", 30, 40, 200},
            {"Metformin 500mg", "Diabetes", "Sandoz", "12.30", 300, 100, 700},
            {"Atorvastatin 20mg", "Cardiac", "Apotex", "21.40", 180, 60, 450},
            {"Amlodipine 5mg", "Cardiac", "Teva Canada", "14.60", 90, 60, 380},
            {"Salbutamol Inhaler", "Respiratory", "GSK", "11.25", 45, 30, 260},
            {"Cetirizine 10mg", "Allergy", "Reactine", "9.80", 220, 70, 520},
            {"Omeprazole 20mg", "Digestive", "Sandoz", "16.20", 20, 50, 150},
            {"Vitamin D3 1000IU", "Supplement", "Jamieson", "10.99", 500, 100, 800},
            {"Loratadine 10mg", "Allergy", "Claritin", "10.40", 60, 50, 20},
            {"Cough Syrup 100ml", "Respiratory", "Buckley's", "13.50", 75, 40, -15}
        };
        List<Medicine> saved = new ArrayList<>();
        for (Object[] d : data) {
            Medicine m = new Medicine();
            m.setName((String) d[0]);
            m.setCategory((String) d[1]);
            m.setSupplier((String) d[2]);
            m.setPrice(new BigDecimal((String) d[3]));
            m.setQuantity((Integer) d[4]);
            m.setReorderLevel((Integer) d[5]);
            m.setExpiryDate(LocalDate.now().plusDays((Integer) d[6]));
            saved.add(medicines.save(m));
        }
        return saved;
    }

    private void seedPrescriptions(List<Medicine> meds) {
        Random rnd = new Random(7);
        String[] patients = {"John Smith", "Aisha Khan", "Liam Tremblay", "Maria Garcia", "Wei Chen", "Emily Brown",
                "Noah Singh", "Olivia Martin", "Ethan Roy", "Sophia Patel", "Lucas Gagnon", "Mia Johnson"};
        String[] doctors = {"Dr. Anderson", "Dr. Lee", "Dr. Nguyen", "Dr. Fraser", "Dr. Sharma"};
        List<Medicine> usable = new ArrayList<>();
        for (Medicine m : meds) {
            if (!m.isExpired()) {
                usable.add(m);
            }
        }
        for (int i = 0; i < 150; i++) {
            Prescription p = new Prescription();
            p.setPatientName(patients[rnd.nextInt(patients.length)]);
            p.setDoctorName(doctors[rnd.nextInt(doctors.length)]);
            LocalDateTime created = LocalDateTime.now().minusDays(rnd.nextInt(90)).minusHours(rnd.nextInt(10));
            p.setCreatedAt(created);
            p.setCreatedBy(rnd.nextBoolean() ? "pharmacist" : "admin");
            int lines = 1 + rnd.nextInt(3);
            for (int j = 0; j < lines; j++) {
                p.addItem(usable.get(rnd.nextInt(usable.size())), 1 + rnd.nextInt(4));
            }
            double roll = rnd.nextDouble();
            boolean recent = created.isAfter(LocalDateTime.now().minusDays(2));
            if (recent && roll < 0.6) {
                p.setStatus(PrescriptionStatus.PENDING);
            } else if (roll < 0.9) {
                p.setStatus(PrescriptionStatus.DISPENSED);
                p.setProcessedBy("pharmacist");
                p.setProcessedAt(created.plusHours(1 + rnd.nextInt(3)));
            } else {
                p.setStatus(PrescriptionStatus.REJECTED);
                p.setProcessedBy("pharmacist");
                p.setProcessedAt(created.plusHours(1));
            }
            prescriptions.save(p);
        }
    }
}
