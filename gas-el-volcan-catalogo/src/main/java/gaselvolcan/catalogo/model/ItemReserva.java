package gaselvolcan.catalogo.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ItemReserva {
    @Column(nullable = false, length = 20)
    private String codigo;
    @Column(nullable = false)
    private Integer cantidad;

    public ItemReserva() {}
    public ItemReserva(String codigo, Integer cantidad) { this.codigo = codigo; this.cantidad = cantidad; }
    public String getCodigo() { return codigo; }
    public Integer getCantidad() { return cantidad; }
}
