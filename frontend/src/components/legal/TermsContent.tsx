export function TermsContent() {
  return (
    <>
      <div className="legal-grid legal-grid-2">
        <article className="card legal-card">
          <h2>1. Alcance del proyecto</h2>
          <p className="legal-text">
            TankSight es una plataforma independiente creada con fines de demostración técnica y
            visualización. Permite consultar ubicaciones públicas de cisternas y tanques de Santo
            Tomé, sectores de cobertura, cortes programados y un flujo de reclamos de ejemplo.
          </p>
          <h2>2. Uso responsable</h2>
          <ul className="legal-list">
            <li>Usar únicamente cuentas y datos de prueba; no ingresar datos personales reales.</li>
            <li>No intentar acceder a cuentas o secciones sin autorización.</li>
            <li>
              No enviar contenido malicioso, reportes falsos reiterados ni tráfico automatizado
              abusivo.
            </li>
          </ul>
        </article>

        <article className="card legal-card">
          <h2>3. Carácter informativo</h2>
          <p className="legal-text">
            Los estados de servicio publicados (presión normal, baja presión, cortes o fallas) se
            muestran con fines informativos y de demostración. No reemplazan comunicados oficiales,
            planos ni certificaciones técnicas.
          </p>
          <h2>4. Disponibilidad</h2>
          <ul className="legal-list">
            <li>
              El sistema puede reiniciarse o actualizarse periódicamente como entorno de pruebas.
            </li>
            <li>
              Las funciones de operación, equipo de campo y administración están reservadas a
              cuentas autorizadas.
            </li>
          </ul>
        </article>
      </div>

      <article className="card legal-strip">
        <strong>No oficial:</strong> Para consultas reales sobre el servicio de agua potable o
        trámites vecinales, utilizá exclusivamente los canales oficiales locales.
      </article>
    </>
  );
}
