import { Link } from 'react-router-dom';
import { messages } from '../../i18n/es-AR';

export function DemoBar() {
  return (
    <div className="demo-bar" role="note">
      <div className="demo-bar-inner">
        <span>{messages.demoBannerText}</span>
        <Link to="/transparency">{messages.demoBannerLink}</Link>
      </div>
    </div>
  );
}
