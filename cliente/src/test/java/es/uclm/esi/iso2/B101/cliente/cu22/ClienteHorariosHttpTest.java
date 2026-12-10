package es.uclm.esi.iso2.B101.cliente.cu22;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.cu22.ClienteHorariosHttp.ErrorHorariosClienteException;
import es.uclm.esi.iso2.B101.cliente.cu22.ClienteHorariosHttp.HorarioCliente;
import es.uclm.esi.iso2.B101.servidor.api.AutorizadorHorarios;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import es.uclm.esi.iso2.B101.servidor.dominio.Rol;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioHorarios;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClienteHorariosHttpTest {
    private ServidorHTTP servidor;
    private ClienteHorariosHttp cliente;

    @BeforeEach
    void setUp() throws Exception {
        servidor = new ServidorHTTP(0, null);
        ServicioHorarios servicioHorarios =
                new ServicioHorarios(new RepositorioHorariosMemoria());
        ServicioAuditoria servicioAuditoria =
                new ServicioAuditoria(new RepositorioAuditoriaAccesoMemoria(), Clock.systemUTC());
        AutorizadorHorarios autorizador = token -> "Bearer token-admin".equals(token)
                ? AutorizadorHorarios.Autorizacion.permitida("admin-1", Rol.ADMINISTRADOR)
                : AutorizadorHorarios.Autorizacion.noAutenticado("Sesión inválida");
        servidor.registrarHorarios(servicioHorarios, autorizador, servicioAuditoria);
        servidor.iniciar();
        cliente = new ClienteHorariosHttp(
                URI.create("http://127.0.0.1:" + servidor.getPuerto()))
                .conToken("token-admin");
    }

    @AfterEach
    void tearDown() {
        if (cliente != null) {
            cliente.close();
        }
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void operaContraElContratoHttpDeHorarios() {
        HorarioCliente creado = cliente.crearHorario(
                "H-TAC-1",
                "EQUIPO",
                "tac-1",
                "FRIDAY",
                "08:00",
                "14:00",
                15,
                true,
                "Viernes TAC");
        assertEquals("H-TAC-1", creado.id());
        assertEquals(15, creado.duracionHuecoMinutos());

        List<HorarioCliente> lista = cliente.listarHorarios("EQUIPO", "tac-1", true);
        assertEquals(1, lista.size());

        HorarioCliente desactivado = cliente.cambiarEstado("H-TAC-1", false);
        assertFalse(desactivado.activo());

        HorarioCliente actualizado = cliente.actualizarHorario(
                "H-TAC-1",
                "EQUIPO",
                "tac-1",
                "FRIDAY",
                "09:00",
                "13:00",
                20,
                true,
                "Modificado");
        assertTrue(actualizado.activo());
        assertEquals("09:00", actualizado.horaInicio());

        HorarioCliente consultado = cliente.consultarHorario("H-TAC-1");
        assertEquals("Modificado", consultado.observaciones());

        cliente.eliminarHorario("H-TAC-1");

        ErrorHorariosClienteException ex = assertThrows(
                ErrorHorariosClienteException.class,
                () -> cliente.consultarHorario("H-TAC-1"));
        assertEquals(404, ex.getStatusCode());
    }
}
