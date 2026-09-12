package id.my.mfikriproject.widuri.erp.modules.inventory.repository;

import id.my.mfikriproject.widuri.erp.modules.inventory.entity.ProductModel;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<ProductModel, Long> {
    Page<ProductModel> findByStoreModelId(Integer storeId, Pageable pageable);
    Optional<ProductModel> findByIdAndStoreModelId(Long id, Integer storeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ProductModel p WHERE p.id = :id AND p.storeModel.id = :storeId")
    Optional<ProductModel> findByIdAndStoreModelIdForUpdate(
            @Param("id") Long id,
            @Param("storeId") Integer storeId);

    // ORDER BY ties criticality to stock/min ratio ascending (0% = out of stock = most
    // critical), id as tiebreak. The CASE guard avoids a Postgres division-by-zero error
    // when minStockLevel = 0; 0 is also the semantically correct rank since such a row
    // only qualifies when stock is also 0. countQuery is explicit because a count derived
    // from an ORDER BY'd query is not reliable in Spring Data JPA.
    @Query(value = "SELECT p FROM ProductModel p "
            + "WHERE p.storeModel.id = :storeId AND p.stockQuantity <= p.minStockLevel "
            + "ORDER BY CASE WHEN p.minStockLevel = 0 THEN 0 "
            + "ELSE (p.stockQuantity * 1.0 / p.minStockLevel) END ASC, p.id ASC",
            countQuery = "SELECT COUNT(p) FROM ProductModel p "
                    + "WHERE p.storeModel.id = :storeId AND p.stockQuantity <= p.minStockLevel")
    Page<ProductModel> findLowStock(@Param("storeId") Integer storeId, Pageable pageable);
}
