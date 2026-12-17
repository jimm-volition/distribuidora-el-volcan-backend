package gaselvolcan.catalogo.repository;

import gaselvolcan.catalogo.model.ReservaStock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservaStockRepository extends JpaRepository<ReservaStock, Long> {
    boolean existsByReferencia(String referencia);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ReservaStock r WHERE r.referencia = :referencia")
    Optional<ReservaStock> bloquearPorReferencia(@Param("referencia") String referencia);
}
