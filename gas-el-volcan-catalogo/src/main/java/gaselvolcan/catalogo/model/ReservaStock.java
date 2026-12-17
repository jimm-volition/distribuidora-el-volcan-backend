package gaselvolcan.catalogo.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Stock descontado para un pedido. La referencia la genera Pedidos y permite devolverlo una sola vez. */
@Entity
@Table(name = "reservas_stock", uniqueConstraints = @UniqueConstraint(columnNames = "referencia"))
public class ReservaStock {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 36)
    private String referencia;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoReserva estado;
    @Column(nullable = false, updatable = false)
    private LocalDateTime fecha = LocalDateTime.now();
    @ElementCollection
    @CollectionTable(name = "reservas_stock_items", joinColumns = @JoinColumn(name = "reserva_id"))
    private List<ItemReserva> items = new ArrayList<>();

    public ReservaStock() {}
    public ReservaStock(String referencia, EstadoReserva estado) { this.referencia = referencia; this.estado = estado; }
    public Long getId() { return id; }
    public String getReferencia() { return referencia; }
    public EstadoReserva getEstado() { return estado; }
    public void setEstado(EstadoReserva estado) { this.estado = estado; }
    public LocalDateTime getFecha() { return fecha; }
    public List<ItemReserva> getItems() { return items; }
}
