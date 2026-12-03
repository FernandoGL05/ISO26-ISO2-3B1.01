package es.uclm.esi.iso2.B101.servidor.servicio;

import es.uclm.esi.iso2.B101.servidor.dominio.Paciente;
import es.uclm.esi.iso2.B101.servidor.persistencia.RepositorioPacientes;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public final class ServicioGestionPacientes {
    private static final String LETRAS_DNI = "TRWAGMYFPDXBNJZSQVHLCKE";
    private static final Pattern CORREO =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern TELEFONO =
            Pattern.compile("^\\+?[0-9() .-]{7,25}$");

    private final RepositorioPacientes repositorio;
    private final Clock reloj;

    public ServicioGestionPacientes(RepositorioPacientes repositorio) {
        this(repositorio, Clock.systemDefaultZone());
    }

    public ServicioGestionPacientes(RepositorioPacientes repositorio, Clock reloj) {
        this.repositorio = Objects.requireNonNull(repositorio);
        this.reloj = Objects.requireNonNull(reloj);
    }

    public Paciente darDeAlta(DatosPaciente datos) {
        DatosPaciente validados = validar(datos);
        Paciente paciente = new Paciente(
                "PAC-" + UUID.randomUUID(),
                validados.dni(),
                validados.nombre(),
                validados.apellidos(),
                validados.fechaNacimiento(),
                validados.telefono(),
                validados.correo(),
                validados.direccion(),
                true);
        return repositorio.crear(paciente);
    }

    public Paciente modificar(String id, DatosPaciente datos) {
        exigirTexto(id, "id");
        DatosPaciente validados = validar(datos);
        return repositorio.actualizar(new Paciente(
                id,
                validados.dni(),
                validados.nombre(),
                validados.apellidos(),
                validados.fechaNacimiento(),
                validados.telefono(),
                validados.correo(),
                validados.direccion(),
                true));
    }

    public Paciente darDeBaja(String id) {
        exigirTexto(id, "id");
        return repositorio.darDeBaja(id);
    }

    public Paciente consultar(String id) {
        exigirTexto(id, "id");
        return repositorio.buscarPorId(id)
                .orElseThrow(() -> new java.util.NoSuchElementException(
                        "No existe el paciente"));
    }

    public List<Paciente> listar() {
        return repositorio.listar();
    }

    private DatosPaciente validar(DatosPaciente datos) {
        Objects.requireNonNull(datos, "Los datos del paciente son obligatorios");
        String dni = normalizarDni(datos.dni());
        validarDni(dni);
        String nombre = validarCampo(datos.nombre(), "nombre", 100);
        String apellidos = validarCampo(datos.apellidos(), "apellidos", 150);
        if (datos.fechaNacimiento() == null
                || datos.fechaNacimiento().isAfter(LocalDate.now(reloj))) {
            throw new IllegalArgumentException(
                    "fechaNacimiento debe ser una fecha válida y no futura");
        }

        String telefono = opcional(datos.telefono(), "telefono", 25);
        if (!telefono.isEmpty()) {
            if (!TELEFONO.matcher(telefono).matches()
                    || telefono.chars().filter(Character::isDigit).count() < 7
                    || telefono.chars().filter(Character::isDigit).count() > 15) {
                throw new IllegalArgumentException("telefono no tiene un formato válido");
            }
        }

        String correo = opcional(datos.correo(), "correo", 254);
        if (!correo.isEmpty() && !CORREO.matcher(correo).matches()) {
            throw new IllegalArgumentException("correo no tiene un formato válido");
        }
        String direccion = opcional(datos.direccion(), "direccion", 250);
        return new DatosPaciente(
                dni, nombre, apellidos, datos.fechaNacimiento(),
                telefono, correo, direccion);
    }

    private static void validarDni(String dni) {
        String numero;
        char letra;
        if (dni.matches("\\d{8}[A-Z]")) {
            numero = dni.substring(0, 8);
            letra = dni.charAt(8);
        } else if (dni.matches("[XYZ]\\d{7}[A-Z]")) {
            char prefijo = switch (dni.charAt(0)) {
                case 'X' -> '0';
                case 'Y' -> '1';
                default -> '2';
            };
            numero = prefijo + dni.substring(1, 8);
            letra = dni.charAt(8);
        } else {
            throw new IllegalArgumentException("dni no tiene un formato válido");
        }

        int valor = Integer.parseInt(numero);
        if (LETRAS_DNI.charAt(valor % LETRAS_DNI.length()) != letra) {
            throw new IllegalArgumentException("La letra de control del dni no es válida");
        }
    }

    private static String normalizarDni(String dni) {
        exigirTexto(dni, "dni");
        return dni.trim().toUpperCase(Locale.ROOT);
    }

    private static String validarCampo(String valor, String nombre, int maximo) {
        exigirTexto(valor, nombre);
        String resultado = valor.trim();
        if (resultado.length() > maximo || resultado.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(nombre + " supera el límite permitido");
        }
        return resultado;
    }

    private static String opcional(String valor, String nombre, int maximo) {
        String resultado = valor == null ? "" : valor.trim();
        if (resultado.length() > maximo || resultado.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(nombre + " supera el límite permitido");
        }
        return resultado;
    }

    private static void exigirTexto(String valor, String nombre) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(nombre + " es obligatorio");
        }
    }

    public record DatosPaciente(
            String dni,
            String nombre,
            String apellidos,
            LocalDate fechaNacimiento,
            String telefono,
            String correo,
            String direccion) {
    }
}
