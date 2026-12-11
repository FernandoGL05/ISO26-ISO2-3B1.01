package es.uclm.esi.iso2.B101.servidor.dominio;

import java.util.EnumSet;
import java.util.Set;

/**
 * Sistemas hospitalarios externos con los que se puede integrar el sistema (RT05, CU26).
 * Cada sistema admite solo los protocolos que le corresponden (RT06).
 */
public enum SistemaExterno {
    SSO(EnumSet.of(ProtocoloIntegracion.OIDC, ProtocoloIntegracion.SAML)),
    HCE(EnumSet.of(ProtocoloIntegracion.HL7, ProtocoloIntegracion.FHIR)),
    GESTION_PACIENTES(EnumSet.of(ProtocoloIntegracion.HL7, ProtocoloIntegracion.FHIR)),
    RIS_PACS(EnumSet.of(ProtocoloIntegracion.DICOM, ProtocoloIntegracion.HL7));

    private final Set<ProtocoloIntegracion> protocolosAdmitidos;

    SistemaExterno(Set<ProtocoloIntegracion> protocolosAdmitidos) {
        this.protocolosAdmitidos = protocolosAdmitidos;
    }

    public boolean admite(ProtocoloIntegracion protocolo) {
        return protocolo != null && protocolosAdmitidos.contains(protocolo);
    }

    public Set<ProtocoloIntegracion> getProtocolosAdmitidos() {
        return EnumSet.copyOf(protocolosAdmitidos);
    }
}
