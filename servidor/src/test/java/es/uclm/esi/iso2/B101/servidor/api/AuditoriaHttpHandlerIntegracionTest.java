package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.servidor.integracion.ProveedorSSOSimulado;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioRolesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioSesionesMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioUsuariosMemoria;
import es.uclm.esi.iso2.B101.servidor.seguridad.AutenticadorSesion;
import es.uclm.esi.iso2.B101.servidor.seguridad.GeneradorTokens;
import es.uclm.esi.iso2.B101.servidor.seguridad.GestorContrasenas;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutenticacion;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutorizacionPermisos;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuditoriaHttpHandlerIntegracionTest {

    private static final String RUTA_AUDITORIA = "/api/auditoria";
    private static final String RUTA_LOGIN = "/api/auth/login";

    private final HttpClient clienteHttp = HttpClient.newHttpClient();
    private ServidorHTTP servidor;
    private ServicioAuditoria servicioAuditoria;
    private String baseUrl;

    @BeforeEach
    void iniciarServidor() throws Exception {
        GestorContrasenas gestorContrasenas = new GestorContrasenas();
        RepositorioUsuariosMemoria usuarios =
                RepositorioUsuariosMemoria.conUsuariosPorDefecto(
                        gestorContrasenas);
        RepositorioRolesMemoria roles =
                RepositorioRolesMemoria.conRolesPorDefecto();
        RepositorioSesionesMemoria sesiones =
                new RepositorioSesionesMemoria();
        RepositorioAuditoriaAccesoMemoria registros =
                new RepositorioAuditoriaAccesoMemoria();

        ServicioAutenticacion autenticacion = new ServicioAutenticacion(
                usuarios,
                sesiones,
                registros,
                gestorContrasenas,
                new GeneradorTokens(),
                new ProveedorSSOSimulado());

        AutenticadorSesion autenticadorSesion =
                new AutenticadorSesion(autenticacion);
        ServicioAutorizacionPermisos autorizacion =
                new ServicioAutorizacionPermisos(usuarios, roles);
        servicioAuditoria = new ServicioAuditoria(registros);

        servidor = new ServidorHTTP(0, autenticacion);
        servidor.registrarAuditoria(
                servicioAuditoria, autenticadorSesion, autorizacion);
        servidor.iniciar();
        baseUrl = "http://127.0.0.1:" + servidor.getPuerto();
    }

    @AfterEach
    void detenerServidor() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    void exigeAutenticacionYPermiso() throws Exception {
        String tokenPaciente = iniciarSesion("paciente1", "paciente123");

        assertEquals(401, consultarAuditoria(null).statusCode());
        assertEquals(403, consultarAuditoria(tokenPaciente).statusCode());

        var rechazos = servicioAuditoria.consultarTodos().stream()
                .filter(registro ->
                        "CONSULTAR_AUDITORIA".equals(registro.operacion()))
                .toList();
        assertEquals(2, rechazos.size());
        assertFalse(rechazos.get(0).exito());
        assertEquals("NO_AUTENTICADO", rechazos.get(0).motivo());
        assertEquals("", rechazos.get(0).usuarioId());
        assertFalse(rechazos.get(1).exito());
        assertEquals("PROHIBIDO", rechazos.get(1).motivo());
        assertFalse(rechazos.get(1).usuarioId().isBlank());
    }

    @Test
    void administradorPuedeConsultarLosRegistros() throws Exception {
        servicioAuditoria.registrar(
                "USR-002",
                "medico1",
                true,
                "OK",
                "API",
                "CONSULTAR_HISTORIAL",
                "HISTORIAL_CLINICO",
                "paciente-1");
        String tokenAdmin = iniciarSesion("admin1", "admin123");

        HttpResponse<String> respuesta = consultarAuditoria(tokenAdmin);

        assertEquals(200, respuesta.statusCode());
        assertTrue(respuesta.body().contains("CONSULTAR_HISTORIAL"));
        assertTrue(respuesta.body().contains("paciente-1"));
        assertTrue(servicioAuditoria.consultarTodos().stream()
                .anyMatch(registro ->
                        "CONSULTAR_AUDITORIA".equals(registro.operacion())
                                && registro.exito()));
    }

    private String iniciarSesion(String username, String password)
            throws Exception {
        String cuerpo = "{\"username\":\"" + username
                + "\",\"password\":\"" + password + "\"}";
        HttpResponse<String> respuesta = enviar(
                "POST", RUTA_LOGIN, null, cuerpo);

        assertEquals(200, respuesta.statusCode());
        return JsonUtil.parsearObjetoPlano(respuesta.body()).get("token");
    }

    private HttpResponse<String> consultarAuditoria(String token)
            throws Exception {
        return enviar("GET", RUTA_AUDITORIA, token, null);
    }

    private HttpResponse<String> enviar(
            String metodo, String ruta, String token, String cuerpo)
            throws Exception {
        HttpRequest.Builder solicitud =
                HttpRequest.newBuilder(URI.create(baseUrl + ruta))
                        .header("Accept", "application/json");

        if (token != null) {
            solicitud.header("Authorization", "Bearer " + token);
        }
        if (cuerpo != null) {
            solicitud.header(
                    "Content-Type", "application/json; charset=utf-8");
        }

        HttpRequest.BodyPublisher contenido = cuerpo == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(
                        cuerpo, StandardCharsets.UTF_8);

        return clienteHttp.send(
                solicitud.method(metodo, contenido).build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
