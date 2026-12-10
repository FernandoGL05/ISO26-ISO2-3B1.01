package es.uclm.esi.iso2.B101.servidor.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioAuditoriaAccesoMemoria;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPrescripcionesDiagnosticasMemoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioAuditoria;
import es.uclm.esi.iso2.B101.servidor.servicio.ServicioPrescripcionesDiagnosticas;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PrescripcionesPruebasHttpHandlerTest {
    private static final String RUTA = "/api/prescripciones-pruebas";

    private HttpServer servidor;
    private HttpClient cliente;
    private AtomicInteger siguienteId;
    private ServicioAuditoria servicioAuditoria;

    @BeforeEach
    void iniciarServidorTemporal() throws IOException {
        siguienteId = new AtomicInteger();
        ServicioPrescripcionesDiagnosticas servicio = new ServicioPrescripcionesDiagnosticas(
                new RepositorioPrescripcionesDiagnosticasMemoria(),
                Clock.fixed(Instant.parse("2026-11-22T10:00:00Z"), ZoneOffset.UTC),
                (medico, paciente) -> !"denegado".equals(paciente),
                () -> "solicitud-" + siguienteId.getAndIncrement());
        servicioAuditoria = new ServicioAuditoria(
                new RepositorioAuditoriaAccesoMemoria());
        AutorizadorPrescripcionesDiagnosticas autorizador = cabecera -> switch (cabecera) {
            case "Bearer medico-1" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            true, "medico-1", "USR-002"));
            case "Bearer medico-2" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            true, "medico-2", "USR-006"));
            case "Bearer sin-rol" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            false, "usuario-1", "USR-003"));
            case "Bearer sin-asociacion" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            true, null, "USR-004"));
            case "Bearer medico-id-vacio" -> Optional.of(
                    new AutorizadorPrescripcionesDiagnosticas.IdentidadMedico(
                            true, "", "USR-005"));
            default -> Optional.empty();
        };
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        PrescripcionesPruebasHttpHandler.registrarEn(
                servidor, servicio, autorizador, servicioAuditoria);
        servidor.start();
        cliente = HttpClient.newHttpClient();
    }

    @AfterEach
    void detenerServidorTemporal() {
        servidor.stop(0);
    }

    @Test
    @DisplayName("CP-CU08-51, CP-CU08-72, CP-CU08-73, CP-CU08-74, CP-CU08-81, CP-CU08-83, CP-CU08-84: crea, consulta lista y detalle")
    void creaConPrioridadFechaEstadoYJsonEscapadoYPermiteConsultarla() throws Exception {
        String body = cuerpo("paciente-1", "TAC \"torácico\" \\ especial\n", "Dolor intenso", "Descartar lesión", "URGENTE");

        HttpResponse<String> creada = enviar("POST", RUTA, "Bearer medico-1", "application/json", body);

        assertEquals(201, creada.statusCode());
        assertTrue(creada.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertTrue(creada.body().contains("\"tipoPrueba\":\"TAC \\\"torácico\\\" \\\\ especial\\n\""));
        assertTrue(creada.body().contains("\"prioridad\":\"URGENTE\""));
        assertTrue(creada.body().contains("\"fecha\":\"2026-11-22T10:00\""));
        assertTrue(creada.body().contains("\"estado\":\"PENDIENTE\""));

        HttpResponse<String> lista = enviar("GET", RUTA, "Bearer medico-1", null, null);
        HttpResponse<String> detalle = enviar("GET", RUTA + "/solicitud-0", "Bearer medico-1", null, null);
        assertEquals(200, lista.statusCode());
        assertTrue(lista.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertTrue(lista.body().contains("\"id\":\"solicitud-0\""));
        assertEquals(200, detalle.statusCode());
        assertTrue(detalle.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertTrue(detalle.body().contains("\"pacienteId\":\"paciente-1\""));

        var registros = servicioAuditoria.consultarTodos();
        assertEquals(3, registros.size());
        var registroCreacion = registros.get(0);
        assertEquals("USR-002", registroCreacion.usuarioId());
        assertEquals("CREAR_PRESCRIPCION_PRUEBA", registroCreacion.operacion());
        assertEquals("PRESCRIPCION_PRUEBA", registroCreacion.tipoRecurso());
        assertEquals("solicitud-0", registroCreacion.recursoId());
        assertTrue(registroCreacion.exito());
        assertEquals("OK", registroCreacion.motivo());

        var registroLista = registros.get(1);
        assertEquals("USR-002", registroLista.usuarioId());
        assertEquals("CONSULTAR_PRESCRIPCIONES_PRUEBA", registroLista.operacion());
        assertEquals("PRESCRIPCION_PRUEBA", registroLista.tipoRecurso());
        assertEquals("medico-1", registroLista.recursoId());
        assertTrue(registroLista.exito());
        assertEquals("OK", registroLista.motivo());

        var registroDetalle = registros.get(2);
        assertEquals("USR-002", registroDetalle.usuarioId());
        assertEquals("CONSULTAR_PRESCRIPCION_PRUEBA", registroDetalle.operacion());
        assertEquals("PRESCRIPCION_PRUEBA", registroDetalle.tipoRecurso());
        assertEquals("solicitud-0", registroDetalle.recursoId());
        assertTrue(registroDetalle.exito());
        assertEquals("OK", registroDetalle.motivo());
    }

    @Test
    @DisplayName("CP-CU08-81: registra la creación correcta")
    void registraEnAuditoriaLaCreacionDeUnaPrescripcion() throws Exception {
        HttpResponse<String> respuesta = enviar(
                "POST",
                RUTA,
                "Bearer medico-1",
                "application/json",
                cuerpo("paciente-1", "RM", "Indicación", "Justificación", "URGENTE"));

        assertEquals(201, respuesta.statusCode());

        var registros = servicioAuditoria.consultarTodos();
        assertEquals(1, registros.size());
        assertEquals("USR-002", registros.get(0).usuarioId());
        assertEquals("CREAR_PRESCRIPCION_PRUEBA", registros.get(0).operacion());
        assertEquals("PRESCRIPCION_PRUEBA", registros.get(0).tipoRecurso());
        assertEquals("solicitud-0", registros.get(0).recursoId());
        assertTrue(registros.get(0).exito());
        assertEquals("OK", registros.get(0).motivo());
    }

    @Test
    @DisplayName("CP-CU08-52,53: soporta PREFERENTE y ORDINARIA")
    void soportaTodasLasPrioridadesDefinidas() throws Exception {
        for (String prioridad : new String[] {"URGENTE", "PREFERENTE", "ORDINARIA"}) {
            HttpResponse<String> respuesta =
                    enviar("POST", RUTA, "Bearer medico-1", "application/json",
                            cuerpo("p-1", "RM", "Indicación", "Justificación", prioridad));
            assertEquals(201, respuesta.statusCode());
            assertTrue(respuesta.body().contains("\"prioridad\":\"" + prioridad + "\""));
        }
    }

    @Test
    @DisplayName("CP-CU08-53: acepta ORDINARIA como prioridad válida")
    void aceptaPrioridadOrdinaria() throws Exception {
        HttpResponse<String> respuesta = enviar(
                "POST", RUTA, "Bearer medico-1", "application/json",
                cuerpo("paciente-1", "RM", "Indicación", "Justificación", "ORDINARIA"));

        assertEquals(201, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"prioridad\":\"ORDINARIA\""));
        assertTrue(respuesta.body().contains("\"estado\":\"PENDIENTE\""));
    }

    @Test
    @DisplayName("CP-CU08-26,49,85: aisla listas y detalles por médico")
    void aislaListasYDetallesPorMedicoSinConfirmarSolicitudesAjenas() throws Exception {
        enviar(
                "POST",
                RUTA,
                "Bearer medico-1",
                "application/json",
                cuerpo("paciente-secreto", "RM", "Indicación privada", "Justificación privada", "PREFERENTE"));

        HttpResponse<String> listaAjena = enviar("GET", RUTA, "Bearer medico-2", null, null);
        HttpResponse<String> detalleAjeno = enviar("GET", RUTA + "/solicitud-0", "Bearer medico-2", null, null);

        assertEquals("[]", listaAjena.body());
        assertEquals(404, detalleAjeno.statusCode());
        assertFalse(detalleAjeno.body().contains("paciente-secreto"));
        assertFalse(detalleAjeno.body().contains("Justificación privada"));
    }

    @Test
    @DisplayName("CP-CU08-88: los registros no contienen tokens ni datos clínicos innecesarios")
    void mantienePrivadosLosDatosClinicosEnLosRegistrosDeAuditoria() throws Exception {
        HttpResponse<String> creada = enviar(
                "POST",
                RUTA,
                "Bearer medico-1",
                "application/json",
                cuerpo("paciente-secreto",
                        "RM",
                        "Indicación privada",
                        "Justificación privada",
                        "URGENTE"));
        assertEquals(
                201,
                creada.statusCode());

        var registros = servicioAuditoria.consultarTodos();
        assertFalse(registros.isEmpty());
        assertEquals(1, registros.size());
        var registro = registros.get(0);
        assertEquals("USR-002", registro.usuarioId());
        assertEquals("CREAR_PRESCRIPCION_PRUEBA", registro.operacion());
        assertEquals("PRESCRIPCION_PRUEBA", registro.tipoRecurso());
        assertEquals("solicitud-0", registro.recursoId());
        assertTrue(registro.exito());
        assertEquals("OK", registro.motivo());

        String registrosTexto = registros.stream()
                .map(Object::toString)
                .reduce("", (acumulado, texto) -> acumulado + texto);

        assertFalse(registrosTexto.contains("Bearer"));
        assertFalse(registrosTexto.contains("medico-1"));
        assertFalse(registrosTexto.contains("paciente-secreto"));
        assertFalse(registrosTexto.contains("Indicación privada"));
        assertFalse(registrosTexto.contains("Justificación privada"));
    }

    @Test
    @DisplayName("CP-CU08-44: exige sesión")
    void exigeSesionVálida() throws Exception {
        assertEquals(401, enviar("GET", RUTA, null, null, null).statusCode());
        assertTrue(servicioAuditoria.consultarTodos().isEmpty());
    }

    @ParameterizedTest(name = "{0}: autorización={1} -> {2}")
    @CsvSource({
        "CP-CU08-45, Bearer token-invalido, NO_AUTENTICADO",
        "CP-CU08-46, Bearer sin-rol, ROL_MEDICO_REQUERIDO"
    })
    @DisplayName("CP-CU08-46, CP-CU08-86: rechaza token inválido o usuario sin rol médico")
    void rechazaSesionInvalidaOUsuarioSinRol(
            String caso, String autorizacion, String motivoEsperado) throws Exception {
        HttpResponse<String> respuesta =
                enviar("GET", RUTA, autorizacion, null, null);

        if ("CP-CU08-45".equals(caso)) {
            assertEquals(401, respuesta.statusCode(), caso);
            assertTrue(respuesta.body().contains("\"codigoError\":\"NO_AUTENTICADO\""), caso);
            assertTrue(servicioAuditoria.consultarTodos().isEmpty(), caso);
        } else {
            assertEquals(403, respuesta.statusCode(), caso);
            assertTrue(respuesta.body().contains("\"codigoError\":\"PROHIBIDO\""), caso);
            assertTrue(respuesta.body().contains("MEDICO"), caso);
            var registros = servicioAuditoria.consultarTodos();
            assertEquals(1, registros.size(), caso);
            assertEquals("USR-003", registros.get(0).usuarioId(), caso);
            assertEquals("CONSULTAR_PRESCRIPCIONES_PRUEBA", registros.get(0).operacion(), caso);
            assertEquals("PRESCRIPCION_PRUEBA", registros.get(0).tipoRecurso(), caso);
            assertEquals(RUTA, registros.get(0).recursoId(), caso);
            assertFalse(registros.get(0).exito(), caso);
            assertEquals(motivoEsperado, registros.get(0).motivo(), caso);
        }
    }

    @Test
    @DisplayName("CP-CU08-48, CP-CU08-82: rechaza paciente sin vínculo y audita el rechazo")
    void rechazaPacienteSinVinculoSinModificaciones() throws Exception {
        HttpResponse<String> sinPermiso = enviar(
                "POST",
                RUTA,
                "Bearer medico-1",
                "application/json",
                cuerpo("denegado", "RM", "Indicación", "Justificación", "URGENTE"));
        assertEquals(403, sinPermiso.statusCode());
        assertTrue(sinPermiso.body().contains("\"codigoError\":\"PROHIBIDO\""));
        var registros = servicioAuditoria.consultarTodos();
        assertEquals(1, registros.size());
        var registroRechazoPaciente = registros.get(0);
        assertEquals("USR-002", registroRechazoPaciente.usuarioId());
        assertEquals("CREAR_PRESCRIPCION_PRUEBA", registroRechazoPaciente.operacion());
        assertEquals("PRESCRIPCION_PRUEBA", registroRechazoPaciente.tipoRecurso());
        assertEquals("denegado", registroRechazoPaciente.recursoId());
        assertFalse(registroRechazoPaciente.exito());
        assertEquals("PACIENTE_NO_AUTORIZADO", registroRechazoPaciente.motivo());

        assertEquals("[]", enviar("GET", RUTA, "Bearer medico-1", null, null).body());
    }

    @Test
    @DisplayName("CP-CU08-50: consulta inexistente devuelve 404 y no modifica solicitudes")
    void rechazaConsultaDeSolicitudInexistente() throws Exception {
        HttpResponse<String> respuesta =
                enviar("GET", RUTA + "/solicitud-inexistente", "Bearer medico-1", null, null);

        assertEquals(404, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"exito\":false"));
        assertTrue(respuesta.body().contains("\"codigoError\":\"NO_ENCONTRADO\""));
        var registros = servicioAuditoria.consultarTodos();
        assertEquals(1, registros.size());
        assertEquals("USR-002", registros.get(0).usuarioId());
        assertEquals("CONSULTAR_PRESCRIPCION_PRUEBA", registros.get(0).operacion());
        assertEquals("solicitud-inexistente", registros.get(0).recursoId());
        assertFalse(registros.get(0).exito());
        assertEquals("NO_ENCONTRADO_O_NO_AUTORIZADO", registros.get(0).motivo());
        assertEquals("[]", enviar("GET", RUTA, "Bearer medico-1", null, null).body());
    }

    @Test
    @DisplayName("CP-CU08-49, CP-CU08-85: registra el rechazo al consultar detalle ajeno")
    void registraElRechazoAlConsultarUnaSolicitudDeOtroMedico() throws Exception {
        String solicitud = cuerpo(
                "paciente-1", "RM", "Indicación", "Justificación", "URGENTE");
        assertEquals(201, enviar(
                "POST", RUTA, "Bearer medico-1", "application/json", solicitud).statusCode());

        HttpResponse<String> respuesta =
                enviar("GET", RUTA + "/solicitud-0", "Bearer medico-2", null, null);

        assertEquals(404, respuesta.statusCode());
        var registros = servicioAuditoria.consultarTodos();
        assertEquals(2, registros.size());
        var rechazo = registros.get(1);
        assertEquals("USR-006", rechazo.usuarioId());
        assertEquals("CONSULTAR_PRESCRIPCION_PRUEBA", rechazo.operacion());
        assertEquals("PRESCRIPCION_PRUEBA", rechazo.tipoRecurso());
        assertEquals("solicitud-0", rechazo.recursoId());
        assertFalse(rechazo.exito());
        assertEquals("NO_ENCONTRADO_O_NO_AUTORIZADO", rechazo.motivo());
    }

    @Test
    @DisplayName("CP-CU08-54,55,56,57,58,59,60,61,62,63,64,65,66,67,68: rechaza JSON inválido")
    void rechazaJsonInvalidoCamposFaltantesPrioridadInvalidaYCuerposGrandes() throws Exception {
        assertEquals(400, enviar("POST", RUTA, "Bearer medico-1", "application/json", "{").statusCode());
        assertEquals(400, enviar(
                "POST", RUTA, "Bearer medico-1", "application/json",
                cuerpo("p", "RM", "I", "J", "URGENTÍSIMO")).statusCode());
        assertEquals(400, enviar(
                "POST", RUTA, "Bearer medico-1", "application/json", "{\"pacienteId\":\"p\"}").statusCode());
        assertEquals(400, enviar("POST", RUTA, "Bearer medico-1", null, "{}").statusCode());
        assertEquals(400, enviar(
                "POST", RUTA, "Bearer medico-1", "application/json", " ".repeat(16 * 1024 + 1)).statusCode());
    }

    @ParameterizedTest(name = "{0}: entrada inválida={1}")
    @CsvSource({
        "CP-CU08-55, JSON_MALFORMADO",
        "CP-CU08-56, MEDICO_ID_ADICIONAL",
        "CP-CU08-57, PACIENTE_ID_DUPLICADO",
        "CP-CU08-60, PACIENTE_ID_NULO",
        "CP-CU08-61, PACIENTE_ID_VACIO",
        "CP-CU08-62, PACIENTE_ID_ESPACIOS",
        "CP-CU08-63, TIPO_PRUEBA_VACIO",
        "CP-CU08-64, INDICACION_VACIA",
        "CP-CU08-65, JUSTIFICACION_VACIA",
        "CP-CU08-66, CONTENT_TYPE_AUSENTE",
        "CP-CU08-67, CONTENT_TYPE_TEXT_PLAIN"
    })
    @DisplayName("rechaza entradas inválidas individuales sin almacenarlas")
    void rechazaEntradasInvalidasIndividuales(String caso, String entrada) throws Exception {
        String json;
        String contentType = "application/json";

        switch (entrada) {
            case "JSON_MALFORMADO" -> json = "{";
            case "MEDICO_ID_ADICIONAL" -> json =
                    "{\"pacienteId\":\"paciente-1\",\"tipoPrueba\":\"RM\","
                            + "\"indicacionClinica\":\"Indicación\",\"justificacion\":\"Justificación\","
                            + "\"prioridad\":\"URGENTE\",\"medicoId\":\"medico-2\"}";
            case "PACIENTE_ID_DUPLICADO" -> json =
                    "{\"pacienteId\":\"paciente-1\",\"pacienteId\":\"paciente-1\","
                            + "\"tipoPrueba\":\"RM\",\"indicacionClinica\":\"Indicación\","
                            + "\"justificacion\":\"Justificación\",\"prioridad\":\"URGENTE\"}";
            case "PACIENTE_ID_NULO" -> json =
                    cuerpo(null, "RM", "Indicación", "Justificación", "URGENTE");
            case "PACIENTE_ID_VACIO" -> json =
                    cuerpo("", "RM", "Indicación", "Justificación", "URGENTE");
            case "PACIENTE_ID_ESPACIOS" -> json =
                    cuerpo("   ", "RM", "Indicación", "Justificación", "URGENTE");
            case "TIPO_PRUEBA_VACIO" -> json =
                    cuerpo("paciente-1", "", "Indicación", "Justificación", "URGENTE");
            case "INDICACION_VACIA" -> json =
                    cuerpo("paciente-1", "RM", "", "Justificación", "URGENTE");
            case "JUSTIFICACION_VACIA" -> json =
                    cuerpo("paciente-1", "RM", "Indicación", "", "URGENTE");
            case "CONTENT_TYPE_AUSENTE" -> {
                json = cuerpo("paciente-1", "RM", "Indicación", "Justificación", "URGENTE");
                contentType = null;
            }
            case "CONTENT_TYPE_TEXT_PLAIN" -> {
                json = cuerpo("paciente-1", "RM", "Indicación", "Justificación", "URGENTE");
                contentType = "text/plain";
            }
            default -> throw new IllegalArgumentException(entrada);
        }

        HttpResponse<String> respuesta =
                enviar("POST", RUTA, "Bearer medico-1", contentType, json);

        assertEquals(400, respuesta.statusCode(), caso);
        assertTrue(respuesta.body().contains("\"exito\":false"), caso);
        assertTrue(
                respuesta.body().contains("\"codigoError\":\"SOLICITUD_INVALIDA\""),
                caso);
        assertEquals(
                "[]",
                enviar("GET", RUTA, "Bearer medico-1", null, null).body(),
                caso);
    }

    @Test
    @DisplayName("CP-CU08-68: secuencia UTF-8 malformada devuelve SOLICITUD_INVALIDA")
    void rechazaSecuenciaUtf8Malformada() throws Exception {
        byte[] prefijo =
                ("{\"pacienteId\":\"paciente-1\",\"tipoPrueba\":\"RM\","
                        + "\"indicacionClinica\":\"Indicación\",\"justificacion\":\"")
                        .getBytes(StandardCharsets.UTF_8);
        byte[] campoMalformado = new byte[] {(byte) 0xC3, (byte) 0x28};
        byte[] sufijo =
                "\",\"prioridad\":\"URGENTE\"}".getBytes(StandardCharsets.UTF_8);
        byte[] malformado =
                java.nio.ByteBuffer.allocate(prefijo.length + campoMalformado.length + sufijo.length)
                        .put(prefijo)
                        .put(campoMalformado)
                        .put(sufijo)
                        .array();

        HttpResponse<String> respuesta =
                enviarBytes("POST", RUTA, "Bearer medico-1", "application/json", malformado);

        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("\"codigoError\":\"SOLICITUD_INVALIDA\""));
        assertEquals(
                "[]",
                enviar("GET", RUTA, "Bearer medico-1", null, null).body());
    }

    @Test
    @DisplayName("CP-CU08-75: rechaza método PUT en colección")
    void rechazaMetodoPutEnColeccion() throws Exception {
        HttpResponse<String> metodo = enviar("PUT", RUTA, "Bearer medico-1", null, null);
        assertEquals(405, metodo.statusCode());
        assertEquals("GET, POST", metodo.headers().firstValue("Allow").orElse(""));
        assertTrue(metodo.body().contains("\"codigoError\":\"METODO_NO_PERMITIDO\""));
    }

    @ParameterizedTest(name = "{0}: método={1}, ruta={2} -> {3}")
    @CsvSource({
        "CP-CU08-76, POST, /api/prescripciones-pruebas/id, 405",
        "CP-CU08-77, GET, /api/prescripciones-pruebas-extra, 404",
        "CP-CU08-78, GET, /api/prescripciones-pruebas?medicoId=otro, 400",
        "CP-CU08-79, GET, /api/prescripciones-pruebas/desconocida, 404"
    })
    @DisplayName("valida rutas, métodos y parámetros de consulta")
    void validaRutasMetodosYParametros(
            String caso, String metodo, String ruta, int estadoEsperado) throws Exception {
        HttpResponse<String> respuesta =
                enviar(metodo, ruta, "Bearer medico-1", null, null);

        assertEquals(estadoEsperado, respuesta.statusCode(), caso);
        assertTrue(respuesta.body().contains("\"exito\":false"), caso);
        if ("CP-CU08-76".equals(caso)) {
            assertEquals("GET", respuesta.headers().firstValue("Allow").orElse(""), caso);
            assertTrue(respuesta.body().contains("\"codigoError\":\"METODO_NO_PERMITIDO\""), caso);
        } else if ("CP-CU08-78".equals(caso)) {
            assertTrue(respuesta.body().contains("\"codigoError\":\"SOLICITUD_INVALIDA\""), caso);
        } else {
            assertTrue(respuesta.body().contains("\"codigoError\":\"NO_ENCONTRADO\""), caso);
        }
        assertEquals(
                "[]",
                enviar("GET", RUTA, "Bearer medico-1", null, null).body(),
                caso);
    }

    @Test
    @DisplayName("CP-CU08-80: colisión técnica conserva la solicitud original")
    void conservaSolicitudOriginalTrasColisionDeIdentificador() throws Exception {
        String solicitudOriginal =
                cuerpo("paciente-original", "RM", "Indicación original",
                        "Justificación original", "ORDINARIA");
        assertEquals(
                201,
                enviar("POST", RUTA, "Bearer medico-1", "application/json",
                        solicitudOriginal).statusCode());

        siguienteId.set(0);
        HttpResponse<String> duplicada = enviar(
                "POST", RUTA, "Bearer medico-1", "application/json",
                cuerpo("paciente-colision", "TAC", "Indicación nueva",
                        "Justificación nueva", "URGENTE"));

        assertEquals(409, duplicada.statusCode());
        assertTrue(duplicada.body().contains("\"codigoError\":\"CONFLICTO\""));
        assertTrue(duplicada.body().contains("\"exito\":false"));

        HttpResponse<String> conservada =
                enviar("GET", RUTA + "/solicitud-0", "Bearer medico-1", null, null);
        assertEquals(200, conservada.statusCode());
        assertTrue(conservada.body().contains("\"pacienteId\":\"paciente-original\""));
        assertTrue(conservada.body().contains("\"tipoPrueba\":\"RM\""));
        assertFalse(conservada.body().contains("paciente-colision"));
        assertFalse(conservada.body().contains("Indicación nueva"));

        HttpResponse<String> lista =
                enviar("GET", RUTA, "Bearer medico-1", null, null);
        assertEquals(1, contarOcurrencias(lista.body(), "\"id\":"));
    }

    @ParameterizedTest(name = "{0}: prioridad={1} -> 400")
    @CsvSource({
        "CP-CU08-58, URGENTÍSIMO",
        "CP-CU08-59, ''"
    })
    void rechazaPrioridadesVaciasODesconocidasPorHttp(
            String caso, String prioridad) throws Exception {
        HttpResponse<String> respuesta = enviar(
                "POST", RUTA, "Bearer medico-1", "application/json",
                cuerpo("paciente-1", "RM", "Indicación", "Justificación", prioridad));

        assertEquals(400, respuesta.statusCode(), caso);
        assertTrue(respuesta.body().contains("\"codigoError\":\"SOLICITUD_INVALIDA\""), caso);
    }

    @ParameterizedTest(name = "{0}: tamaño={1} -> {2}")
    @CsvSource({
        "CP-CU08-69, 16383, 201",
        "CP-CU08-70, 16384, 201",
        "CP-CU08-71, 16385, 400"
    })
    void validaLosLimitesExactosDelCuerpoHttp(
            String caso, int longitud, int estadoEsperado) throws Exception {
        String json = jsonConLongitud(longitud);
        assertEquals(longitud,
                json.getBytes(StandardCharsets.UTF_8).length, caso);

        HttpResponse<String> respuesta = enviar(
                "POST", RUTA, "Bearer medico-1", "application/json", json);

        assertEquals(estadoEsperado, respuesta.statusCode(), caso);
        if (estadoEsperado == 400) {
            assertTrue(respuesta.body().contains("\"codigoError\":\"SOLICITUD_INVALIDA\""), caso);
        }
    }

    @ParameterizedTest(name = "{0}: autorización={1} -> {2}")
    @CsvSource({
        "CP-CU08-131, Bearer medico-id-vacio, MEDICO_NO_ASOCIADO",
        "CP-CU08-47, Bearer sin-asociacion, MEDICO_NO_ASOCIADO",
        "CP-CU08-87, Bearer sin-asociacion, MEDICO_NO_ASOCIADO"
    })
    void rechazaMedicoSinAsociacionClinica(
            String caso, String autorizacion, String motivo) throws Exception {
        HttpResponse<String> respuesta =
                enviar("GET", RUTA, autorizacion, null, null);

        assertEquals(403, respuesta.statusCode(), caso);
        assertTrue(respuesta.body().contains("\"codigoError\":\"PROHIBIDO\""), caso);
        var registros = servicioAuditoria.consultarTodos();
        assertFalse(registros.isEmpty(), caso);
        var rechazo = registros.get(registros.size() - 1);
        assertEquals("CONSULTAR_PRESCRIPCIONES_PRUEBA", rechazo.operacion(), caso);
        assertEquals("PRESCRIPCION_PRUEBA", rechazo.tipoRecurso(), caso);
        assertEquals(RUTA, rechazo.recursoId(), caso);
        assertFalse(rechazo.exito(), caso);
        assertEquals(motivo, rechazo.motivo(), caso);
    }

    private static String jsonConLongitud(int longitud) {
        String prefijo = "{\"pacienteId\":\"paciente-1\",\"tipoPrueba\":\"TAC\",\"indicacionClinica\":\"";
        String sufijo = "\",\"justificacion\":\"Descartar lesión\",\"prioridad\":\"ORDINARIA\"}";
        int base = prefijo.getBytes(StandardCharsets.UTF_8).length
                + sufijo.getBytes(StandardCharsets.UTF_8).length;
        if (longitud < base) {
            throw new IllegalArgumentException("Longitud inferior al JSON base");
        }
        return prefijo + "a".repeat(longitud - base) + sufijo;
    }

    private static int contarOcurrencias(String texto, String fragmento) {
        int contador = 0;
        int desde = 0;
        while ((desde = texto.indexOf(fragmento, desde)) >= 0) {
            contador++;
            desde += fragmento.length();
        }
        return contador;
    }

    private HttpResponse<String> enviar(
            String metodo, String ruta, String autorizacion, String tipoContenido, String cuerpo) throws Exception {
        HttpRequest.Builder solicitud = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + ruta))
                .header("Accept", "application/json")
                .method(
                        metodo,
                        cuerpo == null
                                ? HttpRequest.BodyPublishers.noBody()
                                : HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8));
        if (autorizacion != null) {
            solicitud.header("Authorization", autorizacion);
        }
        if (tipoContenido != null) {
            solicitud.header("Content-Type", tipoContenido);
        }
        return cliente.send(solicitud.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> enviarBytes(
            String metodo, String ruta, String autorizacion,
            String tipoContenido, byte[] cuerpo) throws Exception {
        HttpRequest.Builder solicitud = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + ruta))
                .header("Accept", "application/json")
                .method(metodo, HttpRequest.BodyPublishers.ofByteArray(cuerpo));
        if (autorizacion != null) {
            solicitud.header("Authorization", autorizacion);
        }
        if (tipoContenido != null) {
            solicitud.header("Content-Type", tipoContenido);
        }
        return cliente.send(solicitud.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String cuerpo(
            String pacienteId, String tipo, String indicacion, String justificacion, String prioridad) {
        return "{\"pacienteId\":" + cadena(pacienteId)
                + ",\"tipoPrueba\":" + cadena(tipo)
                + ",\"indicacionClinica\":" + cadena(indicacion)
                + ",\"justificacion\":" + cadena(justificacion)
                + ",\"prioridad\":" + cadena(prioridad) + "}";
    }

    private static String cadena(String valor) {
        if (valor == null) {
            return "null";
        }
        return "\"" + valor.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r") + "\"";
    }
}
