import { Link } from 'react-router-dom';
import { messages } from '../../i18n/es-AR';

export function Footer() {
  return (
    <footer className="footer">
      <div className="footer-inner">
        <div className="footer-meta">
          <span className="footer-brand">{messages.footerAttribution}</span>
          <span className="footer-tiles">{messages.footerTiles}</span>
        </div>
        <nav className="footer-nav" aria-label="Enlaces legales y de ayuda">
          <div className="footer-group">
            <span className="footer-group-title">Portal</span>
            <div className="footer-group-links">
              <Link to="/help">Ayuda</Link>
              <Link to="/access">{messages.nav.internalAccess}</Link>
            </div>
          </div>
          <div className="footer-group">
            <span className="footer-group-title">Legal</span>
            <div className="footer-group-links">
              <Link to="/privacy">Privacidad</Link>
              <Link to="/terms">Condiciones</Link>
              <Link to="/transparency">Transparencia</Link>
            </div>
          </div>
        </nav>
      </div>
    </footer>
  );
}
