package es.uclm.esi.iso2.B101.servidor.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.dominio.RegistroAuditoriaAcceso;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class ServicioAuditoriaTest {

    @Test
    void registraEventoConFechaFijaYDevuelveRegistrosInmutables() {
        Instant fecha = Instant.parse("2026-12-01T10:00:00Z");
        RepositorioAuditoriaAccesoMemoria repositorio =
                new RepositorioAuditoriaAccesoMemoria();
        ServicioAuditoria servicio = new ServicioAuditoria(
                repositorio, Clock.fixed(fecha, ZoneOffset.UTC));

        servicio.registrar(
                "USR-002",
                "medico1",
                true,
                "OK",
                "API",
                "CONSULTAR_HISTORIAL",
                "HISTORIAL_CLINICO",
                "paciente-1");

        List<RegistroAuditoriaAcceso> registros = servicio.consultarTodos();

        assertEquals(1, registros.size());
        RegistroAuditoriaAcceso registro = registros.get(0);
        assertEquals(fecha, registro.fechaHora());
        assertEquals("USR-002", registro.usuarioId());
        assertEquals("medico1", registro.username());
        assertTrue(registro.exito());
        assertEquals("OK", registro.motivo());
        assertEquals("API", registro.origen());
        assertEquals("CONSULTAR_HISTORIAL", registro.operacion());
        assertEquals("HISTORIAL_CLINICO", registro.tipoRecurso());
        assertEquals("paciente-1", registro.recursoId());
        assertThrows(
                UnsupportedOperationException.class,
                registros::clear);
    }
}
