package es.uclm.esi.iso2.B101.cliente.cu17;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.cu17.ClienteAgendasDiariasHttp.AgendaCliente;
import es.uclm.esi.iso2.B101.cliente.cu17.ClienteAgendasDiariasHttp.BloqueoCliente;
import es.uclm.esi.iso2.B101.cliente.cu17.ClienteAgendasDiariasHttp.ErrorAgendasClienteException;
import es.uclm.esi.iso2.B101.cliente.cu17.ClienteAgendasDiariasHttp.LectorJson;
import es.uclm.esi.iso2.B101.servidor.api.AutorizadorAgendasDiarias;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import es.uclm.esi.iso2.B101.servidor.dominio.Cita;
import es.uclm.esi.iso2.B101.servidor.dominio.TipoRecursoHorario;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioBloqueosAgendaMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioCitasMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioHorariosMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAgendasDiarias;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioHorarios;
import java.net.URI;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClienteAgendasDiariasHttpTest {
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-09T09:00:00Z"), ZoneOffset.UTC);

    private ServidorHTTP servidor;
    private URI base;
    private ClienteAgendasDiariasHttp cliente;

    @BeforeEach
    void setUp() throws Exception {
        RepositorioHorariosMemoria horarios = new RepositorioHorariosMemoria();
        new ServicioHorarios(horarios).configurarHorario("H-1", TipoRecursoHorario.MEDICO, "medico 1",
                DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), 30, true, "");
        RepositorioCitasMemoria citas = new RepositorioCitasMemoria();
        citas.guardar(new Cita("cita-1", "paciente-1", "medico 1", "TAC", LocalDate.of(2026, 12, 14).atTime(9, 0), 30));
        AutorizadorAgendasDiarias autorizador = cabecera -> "Bearer token-admision".equals(cabecera)
                ? AutorizadorAgendasDiarias.Autorizacion.permitida("admision-1")
                : AutorizadorAgendasDiarias.Autorizacion.noAutenticado("Sesión inválida");
        servidor = new ServidorHTTP(0, null);
        servidor.registrarAgendasDiarias(
                new ServicioAgendasDiarias(horarios, citas, new RepositorioBloqueosAgendaMemoria(), RELOJ),
                autorizador,
                new ServicioAuditoria(new RepositorioAuditoriaAccesoMemoria(), RELOJ));
        servidor.iniciar();
        base = URI.create("http://127.0.0.1:" + servidor.getPuerto());
        cliente = new ClienteAgendasDiariasHttp(base).conToken("token-admision");
    }

    @AfterEach
    void tearDown() {
        cliente.close();
        servidor.detener();
    }

    @Test
    void consultaBloqueaYAnulaContraElContratoHttp() {
        AgendaCliente agenda = cliente.consultarAgenda("medico 1", "2026-12-14");
        assertEquals("medico 1", agenda.medicoId());
        assertEquals("2026-12-14", agenda.fecha());
        assertEquals(4, agenda.huecos().size());
        assertEquals(1, agenda.contar("OCUPADO"));
        assertEquals("paciente-1", agenda.huecos().get(2).pacienteId());

        BloqueoCliente bloqueo = cliente.bloquearFranja("medico 1", "2026-12-14", "08:00", "09:00",
                "Reunión \"urgente\"\ncon dirección");
        assertTrue(bloqueo.activo());
        assertEquals("Reunión \"urgente\"\ncon dirección", bloqueo.motivo());
        assertEquals(2, cliente.consultarAgenda("medico 1", "2026-12-14").contar("BLOQUEADO"));
        assertEquals(bloqueo.id(), cliente.consultarBloqueo(bloqueo.id()).id());

        BloqueoCliente anulado = cliente.anularBloqueo(bloqueo.id());
        assertFalse(anulado.activo());
        assertEquals(3, cliente.consultarAgenda("medico 1", "2026-12-14").contar("LIBRE"));
    }

    @Test
    void propagaElCodigoYElMensajeDeError() {
        ErrorAgendasClienteException conflicto = assertThrows(ErrorAgendasClienteException.class,
                () -> cliente.bloquearFranja("medico 1", "2026-12-14", "09:00", "09:30", "m"));
        assertEquals(409, conflicto.getCodigoHttp());
        assertTrue(conflicto.getMessage().contains("citas"));

        assertEquals(400, assertThrows(ErrorAgendasClienteException.class,
                () -> cliente.consultarAgenda("medico 1", "14/12/2026")).getCodigoHttp());
        assertEquals(404, assertThrows(ErrorAgendasClienteException.class,
                () -> cliente.anularBloqueo("BLQ-NO")).getCodigoHttp());
        assertEquals(404, assertThrows(ErrorAgendasClienteException.class,
                () -> cliente.consultarBloqueo("BLQ-NO")).getCodigoHttp());

        ClienteAgendasDiariasHttp sinSesion = new ClienteAgendasDiariasHttp(base);
        assertEquals(401, assertThrows(ErrorAgendasClienteException.class,
                () -> sinSesion.consultarAgenda("medico 1", "2026-12-14")).getCodigoHttp());
        assertThrows(IllegalArgumentException.class, () -> cliente.consultarAgenda(" ", "2026-12-14"));
        assertThrows(IllegalArgumentException.class, () -> cliente.consultarBloqueo(null));
    }

    @Test
    void informaDeErroresDeComunicacion() {
        ClienteAgendasDiariasHttp sinServidor = new ClienteAgendasDiariasHttp(URI.create("http://127.0.0.1:1"))
                .conToken("t");
        assertEquals(0, assertThrows(ErrorAgendasClienteException.class,
                () -> sinServidor.consultarAgenda("medico", "2026-12-14")).getCodigoHttp());
    }

    @Test
    void elLectorJsonInterpretaLosTiposDeLaRespuesta() {
        Map<String, Object> json = new LectorJson(
                " { \"a\" : [ 1 , -2 ] , \"b\":{}, \"c\":[], \"d\":true, \"e\":false, \"f\":null,"
                        + " \"g\":\"\\u00e1\\t\\r\\\\\" } ").leerObjeto();
        assertEquals(List.of(1L, -2L), json.get("a"));
        assertEquals(Map.of(), json.get("b"));
        assertEquals(List.of(), json.get("c"));
        assertEquals(Boolean.TRUE, json.get("d"));
        assertEquals(Boolean.FALSE, json.get("e"));
        assertTrue(json.containsKey("f"));
        assertEquals("á\t\r\\", json.get("g"));
        assertThrows(IllegalArgumentException.class, () -> new LectorJson("{\"a\":1").leerObjeto());
        assertThrows(IllegalArgumentException.class, () -> new LectorJson("[1]").leerObjeto());
    }
}
