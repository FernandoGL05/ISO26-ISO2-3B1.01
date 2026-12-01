package es.uclm.esi.iso2.B101.servidor.dominio;

public enum Permiso {
    CONSULTAR_CITAS("citas.consultar"),
    CONSULTAR_HISTORIAL("historial.consultar"),
    PRESCRIBIR_PRUEBAS("pruebas.prescribir"),
    GESTIONAR_LISTA_ESPERA("lista_espera.gestionar"),
    GESTIONAR_ROLES("roles.gestionar"),
    ASIGNAR_ROL_A_USUARIO("usuarios.asignar_rol"),
    CONSULTAR_AUDITORIA("auditoria.consultar");

    private final String codigo;

    Permiso(String codigo) {
        this.codigo = codigo;
    }

    public String getCodigo() {
        return codigo;
    }
}
