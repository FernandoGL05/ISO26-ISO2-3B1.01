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
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutenticacion;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAutorizacionPermisos;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioGestionRoles;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RolesHttpHandlerIntegracionTest {

    private static final String RUTA_ROLES = "/api/roles";
    private static final String RUTA_LOGIN = "/api/auth/login";

    private final HttpClient clienteHttp = HttpClient.newHttpClient();
    private ServidorHTTP servidor;
    private String baseUrl;
    private ServicioAuditoria servicioAuditoria;

    @BeforeEach
    void iniciarServidor() throws IOException {
        GestorContrasenas gestorContrasenas = new GestorContrasenas();
        RepositorioUsuariosMemoria usuarios =
                RepositorioUsuariosMemoria.conUsuariosPorDefecto(
                        gestorContrasenas);
        RepositorioRolesMemoria roles =
                RepositorioRolesMemoria.conRolesPorDefecto();
        RepositorioSesionesMemoria sesiones =
                new RepositorioSesionesMemoria();

        RepositorioAuditoriaAccesoMemoria repositorioAuditoria = new RepositorioAuditoriaAccesoMemoria();
                servicioAuditoria = new ServicioAuditoria(repositorioAuditoria);

        ServicioAutenticacion autenticacion = new ServicioAutenticacion(
                usuarios,
                sesiones,
                repositorioAuditoria,
                gestorContrasenas,
                new GeneradorTokens(),
                new ProveedorSSOSimulado());

        AutenticadorSesion autenticadorSesion =
                new AutenticadorSesion(autenticacion);
        ServicioAutorizacionPermisos autorizacionPermisos =
                new ServicioAutorizacionPermisos(usuarios, roles);
        ServicioGestionRoles gestionRoles =
                new ServicioGestionRoles(roles, usuarios, sesiones);

        servidor = new ServidorHTTP(0, autenticacion);
        servidor.registrarGestionRoles(gestionRoles, autenticadorSesion,
                autorizacionPermisos, servicioAuditoria);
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
    void administradorPuedeCrearListarActualizarYEliminarRoles()
            throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String datosIniciales =
                "{\"nombre\":\"Radiologo\","
                + "\"permisos\":[\"PRESCRIBIR_PRUEBAS\"]}";

        HttpResponse<String> creada =
                enviar("POST", RUTA_ROLES, tokenAdmin, datosIniciales);

        assertEquals(201, creada.statusCode());
        String rolId = JsonUtil.parsearObjetoPlano(creada.body()).get("id");
        assertTrue(rolId != null && !rolId.isBlank());

        HttpResponse<String> listado =
                enviar("GET", RUTA_ROLES, tokenAdmin, null);
        assertEquals(200, listado.statusCode());
        assertTrue(listado.body().contains("Radiologo"));

        HttpResponse<String> actualizada = enviar(
                "PUT",
                RUTA_ROLES + "/" + rolId,
                tokenAdmin,
                "{\"nombre\":\"Radiologo\","
                        + "\"permisos\":[\"CONSULTAR_HISTORIAL\"]}");
        assertEquals(200, actualizada.statusCode());
        assertTrue(actualizada.body().contains("CONSULTAR_HISTORIAL"));

        assertEquals(
                204,
                enviar("DELETE", RUTA_ROLES + "/" + rolId,
                        tokenAdmin, null).statusCode());

        assertTrue(servicioAuditoria.consultarTodos().stream()
                .anyMatch(registro ->
                        "CREAR_ROL".equals(registro.operacion())
                                && rolId.equals(registro.recursoId())));
        assertTrue(servicioAuditoria.consultarTodos().stream()
                .anyMatch(registro ->
                        "CONSULTAR_ROLES".equals(registro.operacion())
                                && registro.exito()));
    }

    @Test
    void exigeAutenticacionYPermisoParaGestionarRoles() throws Exception {
        String tokenPaciente = iniciarSesion("paciente1", "paciente123");

        assertEquals(
                401,
                enviar("GET", RUTA_ROLES, null, null).statusCode());
        assertEquals(
                403,
                enviar("GET", RUTA_ROLES, tokenPaciente, null).statusCode());

        var rechazos = servicioAuditoria.consultarTodos().stream()
                .filter(registro ->
                        "CONSULTAR_ROLES".equals(registro.operacion()))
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
    void registraRechazoAlIntentarCrearUnRolDuplicado() throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String datos = "{\"nombre\":\"Rol duplicado\","
                + "\"permisos\":[\"CONSULTAR_CITAS\"]}";

        assertEquals(
                201,
                enviar("POST", RUTA_ROLES, tokenAdmin, datos).statusCode());
        assertEquals(
                400,
                enviar("POST", RUTA_ROLES, tokenAdmin, datos).statusCode());

        var rechazo = servicioAuditoria.consultarTodos().stream()
                .filter(registro ->
                        "CREAR_ROL".equals(registro.operacion())
                                && !registro.exito())
                .findFirst()
                .orElseThrow();
        assertEquals("SOLICITUD_INVALIDA", rechazo.motivo());
        assertEquals("NUEVO", rechazo.recursoId());
    }

    @ParameterizedTest(name = "Rechaza el permiso inválido {0}")
    @ValueSource(strings = {"NO_EXISTE", ""})
    void rechazaPermisosFueraDelCatalogo(String permiso) throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String datos = "{\"nombre\":\"Rol con permiso inválido\","
                + "\"permisos\":[\"" + permiso + "\"]}";

        assertEquals(
                400,
                enviar("POST", RUTA_ROLES, tokenAdmin, datos).statusCode());
        HttpResponse<String> listado =
                enviar("GET", RUTA_ROLES, tokenAdmin, null);
        assertEquals(200, listado.statusCode());
        assertFalse(listado.body().contains("Rol con permiso inválido"));
    }

    @Test
    void asignarRolInvalidaLaSesionAnteriorDelUsuario() throws Exception {
        String tokenAdmin = iniciarSesion("admin1", "admin123");
        String tokenPaciente = iniciarSesion("paciente1", "paciente123");

        HttpResponse<String> creada = enviar(
                "POST",
                RUTA_ROLES,
                tokenAdmin,
                "{\"nombre\":\"Paciente citas\","
                        + "\"permisos\":[\"CONSULTAR_CITAS\"]}");
        assertEquals(201, creada.statusCode());

        String rolId = JsonUtil.parsearObjetoPlano(creada.body()).get("id");
        HttpResponse<String> asignada = enviar(
                "POST",
                "/api/usuarios/USR-001/rol",
                tokenAdmin,
                "{\"rolId\":\"" + rolId + "\"}");

        assertEquals(200, asignada.statusCode());
        assertEquals(
                401,
                enviar("GET", "/api/auth/session", tokenPaciente, null)
                        .statusCode());
    }

    private String iniciarSesion(String username, String password)
            throws Exception {
        String cuerpo = "{\"username\":\"" + username
                + "\",\"password\":\"" + password + "\"}";
        HttpResponse<String> respuesta =
                enviar("POST", RUTA_LOGIN, null, cuerpo);

        assertEquals(200, respuesta.statusCode());
        return JsonUtil.parsearObjetoPlano(respuesta.body()).get("token");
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
