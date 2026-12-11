package es.uclm.esi.iso2.B101.servidor.dominio;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

/**
 * Configuración de la integración con un sistema hospitalario externo (CU26).
 *
 * <p>Solo guarda la configuración administrativa: el intercambio de datos con el sistema
 * externo queda fuera de este caso de uso. Es inmutable: cada cambio devuelve una nueva
 * versión de la configuración.
 */
public final class IntegracionHospitalaria {
    public static final int LONGITUD_MAXIMA_NOMBRE = 100;
    public static final int LONGITUD_MAXIMA_URL = 500;
    public static final int TIMEOUT_MINIMO_SEGUNDOS = 1;
    public static final int TIMEOUT_MAXIMO_SEGUNDOS = 120;

    private final String id;
    private final String nombre;
    private final SistemaExterno sistema;
    private final ProtocoloIntegracion protocolo;
    private final String urlEndpoint;
    private final int timeoutSegundos;
    private final boolean activa;
    private final int version;
    private final String actualizadaPor;
    private final LocalDateTime fechaActualizacion;

    public IntegracionHospitalaria(
            String id,
            String nombre,
            SistemaExterno sistema,
            ProtocoloIntegracion protocolo,
            String urlEndpoint,
            int timeoutSegundos,
            boolean activa,
            int version,
            String actualizadaPor,
            LocalDateTime fechaActualizacion) {
        this.id = textoObligatorio(id, "id");
        this.nombre = textoObligatorio(nombre, "nombre");
        if (this.nombre.length() > LONGITUD_MAXIMA_NOMBRE) {
            throw new IllegalArgumentException(
                    "El nombre no puede superar " + LONGITUD_MAXIMA_NOMBRE + " caracteres");
        }
        if (sistema == null) {
            throw new IllegalArgumentException("El sistema externo es obligatorio");
        }
        if (protocolo == null) {
            throw new IllegalArgumentException("El protocolo es obligatorio");
        }
        if (!sistema.admite(protocolo)) {
            throw new IllegalArgumentException(
                    "El sistema " + sistema + " no admite el protocolo " + protocolo
                            + "; admite " + sistema.getProtocolosAdmitidos());
        }
        this.sistema = sistema;
        this.protocolo = protocolo;
        this.urlEndpoint = validarUrl(urlEndpoint);
        if (timeoutSegundos < TIMEOUT_MINIMO_SEGUNDOS || timeoutSegundos > TIMEOUT_MAXIMO_SEGUNDOS) {
            throw new IllegalArgumentException("El tiempo de espera debe estar entre "
                    + TIMEOUT_MINIMO_SEGUNDOS + " y " + TIMEOUT_MAXIMO_SEGUNDOS + " segundos");
        }
        this.timeoutSegundos = timeoutSegundos;
        if (version < 1) {
            throw new IllegalArgumentException("La versión debe ser al menos 1");
        }
        this.activa = activa;
        this.version = version;
        this.actualizadaPor = textoObligatorio(actualizadaPor, "actualizadaPor");
        this.fechaActualizacion = Objects.requireNonNull(
                fechaActualizacion, "fechaActualizacion no puede ser nula");
    }

    /** Devuelve la configuración modificada, con la versión siguiente. El sistema no cambia. */
    public IntegracionHospitalaria actualizar(
            String nuevoNombre,
            ProtocoloIntegracion nuevoProtocolo,
            String nuevaUrl,
            int nuevoTimeout,
            String usuario,
            LocalDateTime fecha) {
        return new IntegracionHospitalaria(id, nuevoNombre, sistema, nuevoProtocolo, nuevaUrl,
                nuevoTimeout, activa, version + 1, usuario, fecha);
    }

    public IntegracionHospitalaria activar(String usuario, LocalDateTime fecha) {
        if (activa) {
            throw new IllegalStateException("La integración ya está activa");
        }
        return new IntegracionHospitalaria(id, nombre, sistema, protocolo, urlEndpoint,
                timeoutSegundos, true, version + 1, usuario, fecha);
    }

    public IntegracionHospitalaria desactivar(String usuario, LocalDateTime fecha) {
        if (!activa) {
            throw new IllegalStateException("La integración ya está inactiva");
        }
        return new IntegracionHospitalaria(id, nombre, sistema, protocolo, urlEndpoint,
                timeoutSegundos, false, version + 1, usuario, fecha);
    }

    private static String validarUrl(String url) {
        String valor = textoObligatorio(url, "urlEndpoint");
        if (valor.length() > LONGITUD_MAXIMA_URL) {
            throw new IllegalArgumentException(
                    "La URL no puede superar " + LONGITUD_MAXIMA_URL + " caracteres");
        }
        URI uri;
        try {
            uri = new URI(valor);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("La URL del punto de conexión no es válida");
        }
        if (uri.getScheme() == null || !"https".equals(uri.getScheme().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("La URL del punto de conexión debe usar https");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IllegalArgumentException("La URL del punto de conexión debe indicar un servidor");
        }
        if (uri.getRawUserInfo() != null) {
            throw new IllegalArgumentException("La URL no puede incluir usuario ni contraseña");
        }
        return valor;
    }

    private static String textoObligatorio(String valor, String campo) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("El campo " + campo + " es obligatorio");
        }
        return valor.trim();
    }

    public String getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public SistemaExterno getSistema() {
        return sistema;
    }

    public ProtocoloIntegracion getProtocolo() {
        return protocolo;
    }

    public String getUrlEndpoint() {
        return urlEndpoint;
    }

    public int getTimeoutSegundos() {
        return timeoutSegundos;
    }

    public boolean isActiva() {
        return activa;
    }

    public int getVersion() {
        return version;
    }

    public String getActualizadaPor() {
        return actualizadaPor;
    }

    public LocalDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }
}
