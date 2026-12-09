package es.uclm.esi.iso2.B101.servidor.api;

import es.uclm.esi.iso2.B101.servidor.dominio.PrioridadPrueba;
import java.util.ArrayList;
import java.util.List;

public final class JsonPoliticasCitacion {

    private JsonPoliticasCitacion() {
    }

    public static List<PrioridadPrueba> parsearOrden(String json) {
        if (json == null) {
            throw new IllegalArgumentException("El JSON no puede ser nulo");
        }

        String texto = json.trim();
        if (texto.length() < 2
                || texto.charAt(0) != '['
                || texto.charAt(texto.length() - 1) != ']') {
            throw new IllegalArgumentException(
                    "Se esperaba un array JSON de prioridades");
        }

        String contenido = texto.substring(1, texto.length() - 1).trim();
        if (contenido.isEmpty()) {
            return List.of();
        }

        List<PrioridadPrueba> orden = new ArrayList<>();
        for (String elemento : contenido.split(",", -1)) {
            String valor = elemento.trim();
            if (valor.equals("null")
                    || valor.length() < 2
                    || valor.charAt(0) != '"'
                    || valor.charAt(valor.length() - 1) != '"') {
                throw new IllegalArgumentException(
                        "Cada prioridad debe ser una cadena JSON");
            }

            String nombre = valor.substring(1, valor.length() - 1);
            if (nombre.isBlank()
                    || nombre.indexOf('"') >= 0
                    || nombre.indexOf('\\') >= 0) {
                throw new IllegalArgumentException(
                        "La prioridad no es válida");
            }

            try {
                orden.add(PrioridadPrueba.valueOf(nombre));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(
                        "Prioridad desconocida: " + nombre, ex);
            }
        }

        return List.copyOf(orden);
    }

    public static String serializarOrden(List<PrioridadPrueba> orden) {
        if (orden == null) {
            throw new IllegalArgumentException("El orden no puede ser nulo");
        }

        StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < orden.size(); i++) {
            PrioridadPrueba prioridad = orden.get(i);
            if (prioridad == null) {
                throw new IllegalArgumentException(
                        "El orden no puede contener prioridades nulas");
            }
            if (i > 0) {
                json.append(',');
            }
            json.append('"').append(prioridad.name()).append('"');
        }
        return json.append(']').toString();
    }
}
