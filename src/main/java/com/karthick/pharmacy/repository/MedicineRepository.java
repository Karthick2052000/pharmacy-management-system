package com.karthick.pharmacy.repository;

import com.karthick.pharmacy.model.Medicine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface MedicineRepository extends JpaRepository<Medicine, Long> {

    List<Medicine> findByNameContainingIgnoreCaseOrCategoryContainingIgnoreCase(String name, String category);

    @Query("select m from Medicine m where m.quantity <= m.reorderLevel order by m.quantity")
    List<Medicine> findLowStock();

    List<Medicine> findByExpiryDateBetweenOrderByExpiryDate(LocalDate from, LocalDate to);
}
