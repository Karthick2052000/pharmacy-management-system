package com.karthick.pharmacy.service;

import com.karthick.pharmacy.model.Medicine;
import com.karthick.pharmacy.model.Prescription;
import com.karthick.pharmacy.model.PrescriptionStatus;
import com.karthick.pharmacy.repository.MedicineRepository;
import com.karthick.pharmacy.support.CsvResultExtension;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:svctest;DB_CLOSE_DELAY=-1",
        "pharmacy.export-dir=target/test-exports-service"})
@ExtendWith(CsvResultExtension.class)
@Transactional
class PrescriptionServiceTest {

    @Autowired PrescriptionService service;
    @Autowired MedicineRepository medicines;

    private Medicine medicine(String name, int qty, LocalDate expiry) {
        Medicine m = new Medicine();
        m.setName(name);
        m.setCategory("Test");
        m.setSupplier("Test Supplier");
        m.setPrice(new BigDecimal("10.00"));
        m.setQuantity(qty);
        m.setReorderLevel(5);
        m.setExpiryDate(expiry);
        return medicines.save(m);
    }

    @Test
    @DisplayName("SVC01 - Dispensing reduces stock and sets status")
    void dispenseReducesStock() {
        Medicine m = medicine("SvcMed-A", 20, LocalDate.now().plusYears(1));
        Prescription p = service.create("Jane Doe", "Dr. Test", List.of(m.getId()), List.of(4), "pharmacist");
        service.dispense(p.getId(), "pharmacist");

        assertEquals(16, medicines.findById(m.getId()).orElseThrow().getQuantity());
        assertEquals(PrescriptionStatus.DISPENSED, service.get(p.getId()).getStatus());
    }

    @Test
    @DisplayName("SVC02 - Dispensing fails with insufficient stock")
    void dispenseFailsWhenStockTooLow() {
        Medicine m = medicine("SvcMed-B", 2, LocalDate.now().plusYears(1));
        Prescription p = service.create("Jane Doe", "Dr. Test", List.of(m.getId()), List.of(5), "pharmacist");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.dispense(p.getId(), "pharmacist"));
        assertTrue(ex.getMessage().contains("Insufficient stock"));
        assertEquals(2, medicines.findById(m.getId()).orElseThrow().getQuantity());
    }

    @Test
    @DisplayName("SVC03 - Expired medicine cannot be dispensed")
    void expiredMedicineBlocked() {
        Medicine m = medicine("SvcMed-C", 50, LocalDate.now().minusDays(1));
        Prescription p = service.create("Jane Doe", "Dr. Test", List.of(m.getId()), List.of(1), "pharmacist");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.dispense(p.getId(), "pharmacist"));
        assertTrue(ex.getMessage().contains("expired"));
    }

    @Test
    @DisplayName("SVC04 - Prescription without medicines is rejected")
    void emptyPrescriptionRejected() {
        assertThrows(BusinessException.class,
                () -> service.create("Jane Doe", "Dr. Test", List.of(), List.of(), "pharmacist"));
    }

    @Test
    @DisplayName("SVC05 - A dispensed prescription cannot be dispensed twice")
    void cannotDispenseTwice() {
        Medicine m = medicine("SvcMed-D", 20, LocalDate.now().plusYears(1));
        Prescription p = service.create("Jane Doe", "Dr. Test", List.of(m.getId()), List.of(1), "pharmacist");
        service.dispense(p.getId(), "pharmacist");

        assertThrows(BusinessException.class, () -> service.dispense(p.getId(), "pharmacist"));
    }
}
