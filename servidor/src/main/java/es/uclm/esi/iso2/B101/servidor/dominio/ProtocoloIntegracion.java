package es.uclm.esi.iso2.B101.servidor.dominio;

/**
 * Protocolos de interoperabilidad admitidos en las integraciones hospitalarias (RT06, CU26).
 */
public enum ProtocoloIntegracion {
    OIDC,
    SAML,
    HL7,
    FHIR,
    DICOM
}
