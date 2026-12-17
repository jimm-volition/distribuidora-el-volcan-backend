package gaselvolcan.pedidos.exception;
/** Otro microservicio no respondio o respondio algo inesperado: se traduce a HTTP 503. */
public class ServicioNoDisponibleException extends RuntimeException {
    public ServicioNoDisponibleException(String mensaje, Throwable causa) { super(mensaje, causa); }
}
