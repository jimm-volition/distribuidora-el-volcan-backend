package gaselvolcan.contacto.service;

import gaselvolcan.contacto.dto.MensajeRequest;
import gaselvolcan.contacto.exception.RecursoNoEncontradoException;
import gaselvolcan.contacto.model.*;
import gaselvolcan.contacto.repository.MensajeRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MensajeServiceTest {
    @Mock MensajeRepository mensajes;
    @InjectMocks MensajeService servicio;

    @Test void guardaElMensajeComoNuevoYNormalizaElCorreo() {
        when(mensajes.save(any())).thenAnswer(i -> i.getArgument(0));
        var r = servicio.crear(new MensajeRequest(" Ana ", "ANA@Example.com ", Asunto.COBERTURA, "¿Llegan a San Carlos?"));
        assertEquals("Ana", r.nombre());
        assertEquals("ana@example.com", r.correo());
        assertEquals(EstadoMensaje.NUEVO, r.estado());
    }
    @Test void cambiaElEstado() {
        when(mensajes.findById(1L)).thenReturn(Optional.of(new Mensaje("Ana", "a@b.cl", Asunto.OTRO, "Hola, consulta")));
        assertEquals(EstadoMensaje.RESPONDIDO, servicio.cambiarEstado(1L, EstadoMensaje.RESPONDIDO).estado());
    }
    @Test void mensajeInexistente() {
        when(mensajes.findById(9L)).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class, () -> servicio.buscar(9L));
    }
}
