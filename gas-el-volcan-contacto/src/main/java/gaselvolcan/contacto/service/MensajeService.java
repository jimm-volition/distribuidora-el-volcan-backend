package gaselvolcan.contacto.service;

import gaselvolcan.contacto.dto.*;
import gaselvolcan.contacto.exception.RecursoNoEncontradoException;
import gaselvolcan.contacto.model.*;
import gaselvolcan.contacto.repository.MensajeRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MensajeService {
    private final MensajeRepository mensajes;
    public MensajeService(MensajeRepository mensajes) { this.mensajes = mensajes; }

    @Transactional
    public MensajeResponse crear(MensajeRequest req) {
        return respuesta(mensajes.save(new Mensaje(req.nombre().trim(),
            req.correo().trim().toLowerCase(Locale.ROOT), req.asunto(), req.mensaje().trim())));
    }
    @Transactional(readOnly=true)
    public List<MensajeResponse> listar() {
        return mensajes.findAllByOrderByFechaDesc().stream().map(this::respuesta).toList();
    }
    @Transactional(readOnly=true)
    public MensajeResponse buscar(Long id) { return respuesta(obtener(id)); }
    @Transactional
    public MensajeResponse cambiarEstado(Long id, EstadoMensaje estado) {
        Mensaje m = obtener(id);
        m.setEstado(estado);
        return respuesta(m);
    }
    @Transactional
    public void eliminar(Long id) { mensajes.delete(obtener(id)); }

    private Mensaje obtener(Long id) {
        return mensajes.findById(id).orElseThrow(() ->
            new RecursoNoEncontradoException("Mensaje no encontrado: " + id));
    }
    private MensajeResponse respuesta(Mensaje m) {
        return new MensajeResponse(m.getId(), m.getNombre(), m.getCorreo(), m.getAsunto(),
            m.getTexto(), m.getEstado(), m.getFecha());
    }
}
