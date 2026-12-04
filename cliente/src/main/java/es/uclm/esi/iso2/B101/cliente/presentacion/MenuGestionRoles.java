package es.uclm.esi.iso2.B101.cliente.presentacion;

import es.uclm.esi.iso2.B101.cliente.comunicacion.ClienteRolesHttp;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Scanner;
import java.util.Set;

public final class MenuGestionRoles {

    private final ClienteRolesHttp cliente;

    public MenuGestionRoles(String urlServidor, String token) {
        cliente = new ClienteRolesHttp(urlServidor, token);
    }

    public void ejecutar(Scanner scanner) {
        boolean enMenu = true;

        while (enMenu) {
            System.out.println("\n=== Gestión de roles y permisos ===");
            System.out.println("1. Listar roles");
            System.out.println("2. Crear rol");
            System.out.println("3. Modificar rol");
            System.out.println("4. Eliminar rol");
            System.out.println("5. Asignar rol a usuario");
            System.out.println("0. Volver");
            System.out.print("Seleccione una opción: ");

            String opcion = scanner.nextLine().trim();
            try {
                switch (opcion) {
                    case "1" -> mostrar(cliente.listarRoles());
                    case "2" -> crearRol(scanner);
                    case "3" -> modificarRol(scanner);
                    case "4" -> eliminarRol(scanner);
                    case "5" -> asignarRol(scanner);
                    case "0" -> enMenu = false;
                    default -> System.out.println("Opción no válida.");
                }
            } catch (IOException error) {
                System.out.println("No se pudo conectar con el servidor.");
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                System.out.println("La petición fue interrumpida.");
                enMenu = false;
            } catch (IllegalArgumentException error) {
                System.out.println("Dato no válido: " + error.getMessage());
            }
        }
    }

    private void crearRol(Scanner scanner)
            throws IOException, InterruptedException {
        System.out.print("Nombre del rol: ");
        String nombre = scanner.nextLine().trim();
        Set<String> permisos = leerPermisos(scanner);
        mostrar(cliente.crearRol(nombre, permisos));
    }

    private void modificarRol(Scanner scanner)
            throws IOException, InterruptedException {
        System.out.print("ID del rol que quieres modificar: ");
        String id = scanner.nextLine().trim();
        System.out.print("Nuevo nombre del rol: ");
        String nombre = scanner.nextLine().trim();
        Set<String> permisos = leerPermisos(scanner);
        mostrar(cliente.actualizarRol(id, nombre, permisos));
    }

    private void eliminarRol(Scanner scanner)
            throws IOException, InterruptedException {
        System.out.print("ID del rol que quieres eliminar: ");
        String id = scanner.nextLine().trim();
        System.out.print("¿Confirmas la eliminación? (s/n): ");

        if ("s".equalsIgnoreCase(scanner.nextLine().trim())) {
            mostrar(cliente.eliminarRol(id));
        } else {
            System.out.println("Eliminación cancelada.");
        }
    }

    private void asignarRol(Scanner scanner)
            throws IOException, InterruptedException {
        System.out.print("ID del usuario: ");
        String usuarioId = scanner.nextLine().trim();
        System.out.print("ID del rol: ");
        String rolId = scanner.nextLine().trim();
        mostrar(cliente.asignarRol(usuarioId, rolId));
    }

    private Set<String> leerPermisos(Scanner scanner) {
        System.out.println(
                "Permisos disponibles: CONSULTAR_CITAS, CONSULTAR_HISTORIAL, "
                + "PRESCRIBIR_PRUEBAS, GESTIONAR_LISTA_ESPERA, "
                + "GESTIONAR_ROLES, ASIGNAR_ROL_A_USUARIO");
        System.out.print("Permisos separados por coma (vacío = ninguno): ");

        String entrada = scanner.nextLine().trim();
        Set<String> permisos = new LinkedHashSet<>();
        if (!entrada.isEmpty()) {
            for (String permiso : entrada.split(",")) {
                if (!permiso.isBlank()) {
                    permisos.add(permiso.trim());
                }
            }
        }
        return Set.copyOf(permisos);
    }

    private void mostrar(ClienteRolesHttp.ResultadoHttp respuesta) {
        System.out.println("HTTP " + respuesta.codigoHttp());
        if (!respuesta.cuerpoJson().isBlank()) {
            System.out.println(respuesta.cuerpoJson());
        }
    }
}
