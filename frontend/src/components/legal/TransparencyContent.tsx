export function TransparencyContent() {
  return (
    <div className="legal-grid legal-grid-2">
      <article className="card legal-card">
        <h2>Qué se publica y qué se reserva</h2>
        <div className="table-scroll">
          <table className="legal-table responsive-table">
            <thead>
              <tr>
                <th>Tipo de dato</th>
                <th>Alcance</th>
                <th>Motivo</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td data-label="Tipo de dato">Ubicación, nombre y sector de cisternas y tanques</td>
                <td data-label="Alcance">
                  <span className="status-badge status-normal">Público</span>
                </td>
                <td data-label="Motivo">Referencia geográfica del mapa</td>
              </tr>
              <tr>
                <td data-label="Tipo de dato">Estado por sector, alertas y cortes programados</td>
                <td data-label="Alcance">
                  <span className="status-badge status-normal">Público</span>
                </td>
                <td data-label="Motivo">Información preventiva de servicio</td>
              </tr>
              <tr>
                <td data-label="Tipo de dato">Caudal agregado de ingreso y salida</td>
                <td data-label="Alcance">
                  <span className="status-badge status-normal">Público</span>
                </td>
                <td data-label="Motivo">Seguimiento general de la red</td>
              </tr>
              <tr>
                <td data-label="Tipo de dato">Niveles internos y tiempos estimados por tanque</td>
                <td data-label="Alcance">
                  <span className="status-badge status-at-risk">Operación</span>
                </td>
                <td data-label="Motivo">Control técnico interno</td>
              </tr>
              <tr>
                <td data-label="Tipo de dato">Datos de cuenta y reclamos individuales</td>
                <td data-label="Alcance">
                  <span className="status-badge status-out">Privado</span>
                </td>
                <td data-label="Motivo">Resguardo de la privacidad</td>
              </tr>
            </tbody>
          </table>
        </div>
      </article>

      <article className="card legal-card">
        <h2>Fuentes geográficas</h2>
        <ul className="legal-list">
          <li>
            <strong>Confirmado:</strong> Tanque Central y Cisterna Norte (J. J. Paso y 7 de
            Marzo, 4.200 m³), Cisterna Sur (Maciá y Zavalla al 4100, 7.000 m³), Tanque Monseñor
            Zazpe (H. Yrigoyen 3900) y Cisterna Luján Oeste (sistema independiente con planta
            propia, operativa desde el 24 de diciembre de 2026), contrastados con información
            pública y OpenStreetMap.
          </li>
          <li>
            <strong>Estimado:</strong> Tanque Elevado General Paz presenta una diferencia de
            unos 400 m entre referencias públicas (Iriondo y Arenales) y la torre visible en
            OpenStreetMap (Centenario y A. del Valle). Cisterna Adelina Centro Oeste (150 m³) se
            ubica sobre la intersección exacta de Vélez Sarsfield y Chapeaurouge en
            OpenStreetMap.
          </li>
          <li>
            <strong>Límites de sectores:</strong> los seis sectores de cobertura representan
            límites referenciales trazados sobre arterias principales de la Ordenanza Nº 2662/08,
            comunicados públicos y red vial de OpenStreetMap (sin solapamientos y excluyendo el
            predio de Ejército Argentino), al no existir planos hidráulicos oficiales calle por
            calle publicados.
          </li>
          <li>
            <strong>Pendientes de geolocalización:</strong> Tanque Adelina Este y Tanque Libertad
            (abastecidos por perforaciones locales independientes) no figuran aún en el mapa
            hasta confirmar sus coordenadas exactas.
          </li>
          <li>
            <strong>Acueducto Desvío Arijón:</strong> el indicador de caudal refleja el ingreso
            general al sistema para detectar reducciones o interrupciones.
          </li>
        </ul>
        <h2>Consultas públicas disponibles</h2>
        <ul className="legal-list">
          <li>Resumen general de estado de la red y caudales agregados.</li>
          <li>Listado de sectores y su situación operativa actual.</li>
          <li>Alertas activas y cortes programados sin datos personales.</li>
          <li>Histórico agregado de caudales por rango de tiempo.</li>
        </ul>
      </article>
    </div>
  );
}
