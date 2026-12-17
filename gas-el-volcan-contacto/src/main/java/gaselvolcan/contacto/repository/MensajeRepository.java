package gaselvolcan.contacto.repository;

import gaselvolcan.contacto.model.Mensaje;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MensajeRepository extends JpaRepository<Mensaje, Long> {
    List<Mensaje> findAllByOrderByFechaDesc();
}
