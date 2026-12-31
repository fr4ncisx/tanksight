import { Database, Lock, ShieldCheck } from 'lucide-react';

export function PrivacyContent() {
  return (
    <>
      <div className="legal-grid legal-grid-3">
        <article className="card legal-card">
          <div className="legal-card-head">
            <Database size={16} aria-hidden="true" />
            <h2>Qué datos se utilizan</h2>
          </div>
          <ul className="legal-list">
            <li>
              <strong>Proyecto de demostración:</strong> TankSight no pertenece a ningún organismo
              público y no solicita datos personales reales.
            </li>
            <li>
              <strong>Cuentas de prueba:</strong> nombre, apellido, correo, celular, domicilio,
              sector y número de cliente ficticios para mostrar el funcionamiento del portal.
            </li>
            <li>
              <strong>Claves protegidas:</strong> las contraseñas nunca se guardan como texto
              legible ni se muestran a terceros.
            </li>
            <li>
              <strong>Reclamos:</strong> categoría, descripción, sector asociado y estado de
              atención.
            </li>
          </ul>
        </article>

        <article className="card legal-card">
          <div className="legal-card-head">
            <Lock size={16} aria-hidden="true" />
            <h2>Protección de tu sesión</h2>
          </div>
          <ul className="legal-list">
            <li>
              <strong>Sesión segura:</strong> tu ingreso se mantiene protegido en el navegador sin
              guardar claves ni datos sensibles en tu dispositivo.
            </li>
            <li>
              <strong>Sin rastreo publicitario:</strong> no usamos seguimiento comercial, anuncios
              ni servicios externos de análisis de comportamiento.
            </li>
            <li>
              <strong>Avisos privados:</strong> las notificaciones y alertas generales nunca
              incluyen nombres, correos ni domicilios personales.
            </li>
            <li>
              <strong>Preferencias básicas:</strong> tu navegador solo recuerda el tema claro u
              oscuro y qué avisos ya marcaste como leídos.
            </li>
          </ul>
        </article>

        <article className="card legal-card">
          <div className="legal-card-head">
            <ShieldCheck size={16} aria-hidden="true" />
            <h2>Uso y eliminación</h2>
          </div>
          <ul className="legal-list">
            <li>
              <strong>Uso limitado:</strong> los datos de cada cuenta se usan únicamente para
              mostrar el estado de su sector y el seguimiento de reclamos dentro de la aplicación.
            </li>
            <li>
              <strong>Acceso restringido:</strong> cada persona ve solo su propia información y el
              equipo de operación gestiona el servicio.
            </li>
            <li>
              <strong>Control de tus datos:</strong> al tratarse de un entorno de demostración con
              datos ficticios, no compartimos información con terceros y los registros pueden
              depurarse periódicamente.
            </li>
          </ul>
        </article>
      </div>

      <article className="card legal-strip">
        <strong>Aviso importante:</strong> TankSight es un proyecto independiente y no oficial. No
        representa a la Municipalidad de Santo Tomé ni reemplaza sus canales oficiales de atención.
      </article>
    </>
  );
}
