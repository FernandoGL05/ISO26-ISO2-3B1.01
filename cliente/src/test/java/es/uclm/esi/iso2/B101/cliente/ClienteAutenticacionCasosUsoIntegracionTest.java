package es.uclm.esi.iso2.B101.cliente;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import es.uclm.esi.iso2.B101.cliente.comunicacion.ClienteAutenticacion;
import es.uclm.esi.iso2.B101.cliente.cu02.ClienteCitasHttp;
import es.uclm.esi.iso2.B101.cliente.cu08.ClientePrescripcionesHttp;
import es.uclm.esi.iso2.B101.cliente.cu08.ClientePrescripcionesHttp.DatosPrescripcion;
import es.uclm.esi.iso2.B101.servidor.api.AplicacionServidor;
import es.uclm.esi.iso2.B101.servidor.api.ServidorHTTP;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

class ClienteAutenticacionCasosUsoIntegracionTest {
    private ServidorHTTP servidor;

    @AfterEach
    void detenerServidor() {
        if (servidor != null) {
            servidor.detener();
        }
    }

    @Test
    @DisplayName("CP-CU08-119,125: login real reutilizado en CU02 y CU08")
    void reutilizaElTokenDeCu01ParaAccederACu02YCu08() throws IOException, InterruptedException {
        servidor = AplicacionServidor.crearServidor(0);
        servidor.iniciar();
        String baseUrl = "http://127.0.0.1:" + servidor.getPuerto();
        ClienteAutenticacion autenticacion = new ClienteAutenticacion(baseUrl);

        var respuestaPaciente = autenticacion.iniciarSesion("paciente1", "paciente123");
        assertTrue(respuestaPaciente.exito());
        String tokenPaciente = respuestaPaciente.obtenerSesion().orElseThrow().token();
        var citas = new ClienteCitasHttp(baseUrl, tokenPaciente).consultarCitas();
        assertEquals(200, citas.codigoHttp());

        var respuestaMedico = autenticacion.iniciarSesion("medico1", "medico123");
        assertTrue(respuestaMedico.exito());
        String tokenMedico = respuestaMedico.obtenerSesion().orElseThrow().token();
        ClientePrescripcionesHttp clientePrescripciones = new ClientePrescripcionesHttp(baseUrl, tokenMedico);
        var creada = clientePrescripciones.prescribir(new DatosPrescripcion(
                "paciente-1", "TAC", "Dolor", "Descartar lesión", "URGENTE"));
        assertEquals(201, creada.codigoHttp());
        var prescripciones = clientePrescripciones.consultarSolicitudes();
        assertEquals(200, prescripciones.codigoHttp());
        assertTrue(prescripciones.cuerpoJson().contains("\"medicoId\":\"medico-1\""));
    }

    @Test
    @DisplayName("CP-CU08-120, CP-CU08-126, CP-CU08-127: integración real de CU08, auditoría CU25 y separación CU09")
    void cu08IntegraAislamientoPacienteAutorizacionAuditoriaYCU09() throws Exception {
        servidor = AplicacionServidor.crearServidor(0);
        servidor.iniciar();
        String baseUrl = "http://127.0.0.1:" + servidor.getPuerto();
        ClienteAutenticacion autenticacion = new ClienteAutenticacion(baseUrl);
        HttpClient clienteHttp = HttpClient.newHttpClient();

        var loginMedicoUno = autenticacion.iniciarSesion("medico1", "medico123");
        assertTrue(loginMedicoUno.exito());
        String tokenMedicoUno = loginMedicoUno.obtenerSesion().orElseThrow().token();
        ClientePrescripcionesHttp clienteUno =
                new ClientePrescripcionesHttp(baseUrl, tokenMedicoUno);

        String prescripcionCu09 = "{\"pacienteId\":\"paciente-1\","
                + "\"tipoPrueba\":\"TAC\",\"motivoClinico\":\"Seguimiento\","
                + "\"periodicidadMeses\":12,\"fechaPrimeraRevision\":\""
                + java.time.LocalDate.now().plusDays(7) + "\","
                + "\"prioridad\":\"ORDINARIA\"}";
        HttpResponse<String> cu09Previa = enviar(
                clienteHttp, "POST",
                baseUrl + "/api/prescripciones-seguimiento",
                tokenMedicoUno, prescripcionCu09);
        assertEquals(201, cu09Previa.statusCode());
        String cu09Id = cu09Previa.body().replaceFirst("^.*\"id\":\"([^\"]+)\".*$", "$1");
        HttpResponse<String> cu09Antes = enviarGet(
                clienteHttp, baseUrl + "/api/prescripciones-seguimiento",
                tokenMedicoUno);
        assertEquals(200, cu09Antes.statusCode());
        assertTrue(cu09Antes.body().contains(cu09Id));

        var creada = clienteUno.prescribir(new DatosPrescripcion(
                "paciente-1", "TAC", "Control", "Descartar lesión", "URGENTE"));
        assertEquals(201, creada.codigoHttp());
        String id = creada.cuerpoJson().replaceFirst("^.*\"id\":\"([^\"]+)\".*$", "$1");

        assertEquals(200, clienteUno.consultarSolicitudes().codigoHttp());
        assertEquals(200, clienteUno.consultarDetalle(id).codigoHttp());
        assertFalse(creada.cuerpoJson().contains("\"periodicidadMeses\""));

        var rechazado = clienteUno.prescribir(new DatosPrescripcion(
                "paciente-2", "TAC", "Control", "Justificación", "ORDINARIA"))
                ;
        assertEquals(403, rechazado.codigoHttp());
        assertTrue(rechazado.cuerpoJson().contains("\"codigoError\":\"PROHIBIDO\""));
        assertTrue(rechazado.cuerpoJson().contains("No se puede prescribir para este paciente"));

        var loginPaciente = autenticacion.iniciarSesion("paciente1", "paciente123");
        assertTrue(loginPaciente.exito());
        String tokenPaciente = loginPaciente.obtenerSesion().orElseThrow().token();
        ClientePrescripcionesHttp clientePaciente =
                new ClientePrescripcionesHttp(baseUrl, tokenPaciente);
        assertEquals(403, clientePaciente.consultarSolicitudes().codigoHttp());

        var loginAdmin = autenticacion.iniciarSesion("admin1", "admin123");
        assertTrue(loginAdmin.exito());
        String tokenAdmin = loginAdmin.obtenerSesion().orElseThrow().token();
        HttpResponse<String> auditoria = enviarGet(
                clienteHttp, baseUrl + "/api/auditoria", tokenAdmin);
        assertEquals(200, auditoria.statusCode());
        String registroCreacion = registro(
                auditoria.body(),
                "CREAR_PRESCRIPCION_PRUEBA",
                id);
        assertTrue(registroCreacion.contains("\"usuarioId\":\"USR-002\""));
        assertTrue(registroCreacion.contains("\"operacion\":\"CREAR_PRESCRIPCION_PRUEBA\""));
        assertTrue(registroCreacion.contains("\"tipoRecurso\":\"PRESCRIPCION_PRUEBA\""));
        assertTrue(registroCreacion.contains("\"recursoId\":\"" + id + "\""));
        assertTrue(registroCreacion.contains("\"exito\":true"));
        assertTrue(registroCreacion.contains("\"motivo\":\"OK\""));

        String registroRechazo = registro(
                auditoria.body(),
                "CREAR_PRESCRIPCION_PRUEBA",
                "paciente-2");
        assertTrue(registroRechazo.contains("\"usuarioId\":\"USR-002\""));
        assertTrue(registroRechazo.contains("\"operacion\":\"CREAR_PRESCRIPCION_PRUEBA\""));
        assertTrue(registroRechazo.contains("\"tipoRecurso\":\"PRESCRIPCION_PRUEBA\""));
        assertTrue(registroRechazo.contains("\"recursoId\":\"paciente-2\""));
        assertTrue(registroRechazo.contains("\"exito\":false"));
        assertTrue(registroRechazo.contains("\"motivo\":\"PACIENTE_NO_AUTORIZADO\""));

        HttpResponse<String> cu09Despues = enviarGet(
                clienteHttp, baseUrl + "/api/prescripciones-seguimiento",
                tokenMedicoUno);
        assertEquals(200, cu09Despues.statusCode());
        assertEquals(cu09Antes.body(), cu09Despues.body());
        assertTrue(cu09Despues.body().contains(cu09Id));
        assertFalse(cu09Despues.body().contains(id));
    }

    private static HttpResponse<String> enviarGet(
            HttpClient cliente, String url, String token) throws IOException, InterruptedException {
        HttpRequest.Builder solicitud = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/json")
                .GET();
        if (token != null) {
            solicitud.header("Authorization", "Bearer " + token);
        }
        return cliente.send(
                solicitud.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static HttpResponse<String> enviar(
            HttpClient cliente, String metodo, String url,
            String token, String cuerpo) throws IOException, InterruptedException {
        HttpRequest.Builder solicitud = HttpRequest.newBuilder(URI.create(url))
                .header("Accept", "application/json")
                .method(
                        metodo,
                        HttpRequest.BodyPublishers.ofString(
                                cuerpo, StandardCharsets.UTF_8));
        if (token != null) {
            solicitud.header("Authorization", "Bearer " + token);
        }
        solicitud.header("Content-Type", "application/json");
        return cliente.send(
                solicitud.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String registro(
            String auditoria, String operacion, String recursoFragmento) {
        int desde = 0;
        while (desde >= 0) {
            int inicio = auditoria.indexOf("{", desde);
            if (inicio < 0) {
                break;
            }
            int fin = auditoria.indexOf("}", inicio);
            if (fin < 0) {
                break;
            }
            String candidato = auditoria.substring(inicio, fin + 1);
           if (candidato.contains("\"operacion\":\"" + operacion + "\"")
                && candidato.contains("\"recursoId\":\"" + recursoFragmento + "\"")) {
                return candidato;
            }
            desde = fin + 1;
        }
        return "";
    }
}
