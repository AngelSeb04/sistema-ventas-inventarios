package com.angelseb.ventasinventarios.catalog.repository;

import com.angelseb.ventasinventarios.catalog.entity.Category;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query("""
            select c from Category c
            where (:visibleOnly = false or c.active = true)
              and (:active is null or c.active = :active)
              and locate(lower(:term), lower(c.name)) > 0
            """)
    Page<Category> search(String term, Boolean active, boolean visibleOnly, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Category c where c.id = :id")
    Optional<Category> lockById(Long id);
}
