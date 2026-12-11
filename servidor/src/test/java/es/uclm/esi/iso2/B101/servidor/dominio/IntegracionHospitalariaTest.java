package es.uclm.esi.iso2.B101.servidor.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IntegracionHospitalariaTest {
    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 11, 10, 0);

    private static IntegracionHospitalaria pacs() {
        return new IntegracionHospitalaria("int-1", "PACS", SistemaExterno.RIS_PACS, ProtocoloIntegracion.DICOM,
                "https://pacs.sescam.es", 30, false, 1, "admin-1", AHORA);
    }

    @Test
    void cadaSistemaPublicaSusProtocolosAdmitidos() {
        assertEquals(Set.of(ProtocoloIntegracion.OIDC, ProtocoloIntegracion.SAML),
                SistemaExterno.SSO.getProtocolosAdmitidos());
        assertFalse(SistemaExterno.HCE.admite(null));
        assertTrue(SistemaExterno.RIS_PACS.admite(ProtocoloIntegracion.HL7));
    }

    @Test
    void activarYDesactivarCambianElEstadoYLaVersionSinTocarElOriginal() {
        IntegracionHospitalaria original = pacs();
        IntegracionHospitalaria activa = original.activar("admin-2", AHORA.plusHours(1));

        assertTrue(activa.isActiva());
        assertEquals(2, activa.getVersion());
        assertEquals("admin-2", activa.getActualizadaPor());
        assertFalse(original.isActiva());
        assertThrows(IllegalStateException.class, () -> activa.activar("admin-2", AHORA));
        assertFalse(activa.desactivar("admin-3", AHORA).isActiva());
        assertThrows(IllegalStateException.class, () -> original.desactivar("admin-2", AHORA));
    }

    @Test
    void rechazaVersionUsuarioYFechaIncorrectos() {
        assertThrows(IllegalArgumentException.class, () -> new IntegracionHospitalaria("int-1", "PACS",
                SistemaExterno.RIS_PACS, ProtocoloIntegracion.DICOM, "https://pacs.sescam.es", 30, false, 0,
                "admin-1", AHORA));
        assertThrows(IllegalArgumentException.class, () -> new IntegracionHospitalaria("int-1", "PACS",
                SistemaExterno.RIS_PACS, ProtocoloIntegracion.DICOM, "https://pacs.sescam.es", 30, false, 1,
                " ", AHORA));
        assertThrows(NullPointerException.class, () -> new IntegracionHospitalaria("int-1", "PACS",
                SistemaExterno.RIS_PACS, ProtocoloIntegracion.DICOM, "https://pacs.sescam.es", 30, false, 1,
                "admin-1", null));
        assertThrows(IllegalArgumentException.class, () -> new IntegracionHospitalaria(null, "PACS",
                SistemaExterno.RIS_PACS, ProtocoloIntegracion.DICOM, "https://pacs.sescam.es", 30, false, 1,
                "admin-1", AHORA));
    }
}
