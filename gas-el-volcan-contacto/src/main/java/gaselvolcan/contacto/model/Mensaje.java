package gaselvolcan.contacto.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "mensajes")
public class Mensaje {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 80)
    private String nombre;
    @Column(nullable = false, length = 200)
    private String correo;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Asunto asunto;
    @Column(nullable = false, length = 1000)
    private String texto;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoMensaje estado = EstadoMensaje.NUEVO;
    @Column(nullable = false, updatable = false)
    private LocalDateTime fecha = LocalDateTime.now();

    public Mensaje() {}
    public Mensaje(String nombre, String correo, Asunto asunto, String texto) {
        this.nombre = nombre; this.correo = correo; this.asunto = asunto; this.texto = texto;
    }
    public Long getId() { return id; }
    public String getNombre() { return nombre; }
    public String getCorreo() { return correo; }
    public Asunto getAsunto() { return asunto; }
    public String getTexto() { return texto; }
    public EstadoMensaje getEstado() { return estado; }
    public void setEstado(EstadoMensaje estado) { this.estado = estado; }
    public LocalDateTime getFecha() { return fecha; }
}
