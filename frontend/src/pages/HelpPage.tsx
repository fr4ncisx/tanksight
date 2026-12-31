import { ArrowLeft, Compass, FileText, MapPin, ShieldCheck } from 'lucide-react';
import { Link } from 'react-router-dom';

export function HelpPage() {
  return (
    <main id="main-content" tabIndex={-1} className="legal-shell">
      <div className="legal-header">
        <div className="legal-header-copy">
          <h1>Ayuda para usar el portal</h1>
          <p className="muted">
            Guía simple en tres pasos para consultar el estado del agua en Santo Tomé.
          </p>
        </div>
        <div className="legal-nav-row">
          <Link to="/" className="btn btn-secondary">
            <ArrowLeft size={16} aria-hidden="true" />
            <span>Volver al estado de red</span>
          </Link>
        </div>
      </div>

      <section className="legal-grid legal-grid-3" aria-label="Pasos para usar TankSight">
        <article className="card legal-card">
          <div className="legal-card-head">
            <MapPin size={20} aria-hidden="true" />
            <h2>1. Mirá tu barrio</h2>
          </div>
          <p className="legal-text">
            En <strong>Estado de red</strong> vas a ver arriba un resumen sencillo de cuántos barrios
            funcionan con normalidad. Tocá el nombre de tu barrio en la lista para resaltarlo en el
            mapa.
          </p>
          <p className="legal-text">
            Para acercar o alejar el mapa usá los botones grandes <strong>+</strong> y{' '}
            <strong>−</strong> ubicados arriba a la izquierda del mapa.
          </p>
        </article>

        <article className="card legal-card">
          <div className="legal-card-head">
            <Compass size={20} aria-hidden="true" />
            <h2>2. Revisá cortes y avisos</h2>
          </div>
          <p className="legal-text">
            En <strong>Cortes y alertas</strong> aparecen únicamente los avisos vigentes y los
            cortes programados activos o próximos, con fecha y posible horario de regreso.
          </p>
          <p className="legal-text">
            Los trabajos ya terminados se guardan aparte dentro de{' '}
            <strong>Cortes finalizados</strong> para evitar confusiones.
          </p>
        </article>

        <article className="card legal-card">
          <div className="legal-card-head">
            <FileText size={20} aria-hidden="true" />
            <h2>3. Creá tu cuenta o reclamá</h2>
          </div>
          <p className="legal-text">
            Para enviar un reclamo necesitás ingresar. Si es tu primera vez, entrá a{' '}
            <strong>Crear cuenta</strong> e ingresá tu número de cliente (solo números).
          </p>
          <p className="legal-text">
            Si no tenés la factura a mano, elegí{' '}
            <strong>¿No tenés número de cliente?</strong> y te damos un código provisorio.
          </p>
        </article>
      </section>

      <section className="card legal-card" aria-label="Preguntas frecuentes">
        <div className="legal-card-head">
          <ShieldCheck size={20} aria-hidden="true" />
          <h2>Preguntas frecuentes</h2>
        </div>
        <ul className="legal-list">
          <li>
            <strong>No encuentro el número en mi factura:</strong> tocá la imagen de la factura en{' '}
            <Link to="/accounts">Crear cuenta</Link> para ampliarla y ver el recuadro rojo.
          </li>
          <li>
            <strong>Olvidé mi contraseña:</strong> entrá a{' '}
            <Link to="/recovery">Recuperar tu cuenta</Link> y escribí tu correo o DNI.
          </li>
          <li>
            <strong>Veo la letra chica:</strong> podés agrandar toda la pantalla desde tu navegador
            o usar el botón de tema claro u oscuro arriba a la derecha.
          </li>
        </ul>
      </section>

      <article className="card legal-strip">
        <strong>Aviso importante:</strong> TankSight es un proyecto independiente de demostración y
        no oficial. Ante una emergencia real o para trámites sobre el servicio, utilizá los canales
        oficiales locales.
      </article>
    </main>
  );
}
