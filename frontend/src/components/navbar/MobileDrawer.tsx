import { LogOut, Moon, Sun } from 'lucide-react';
import { Link, NavLink } from 'react-router-dom';
import { messages } from '../../i18n/es-AR';
import type { UserSummary } from '../../types/identity';
import type { NavEntry } from './navHelpers';

interface MobileDrawerProps {
  open: boolean;
  primaryLinks: NavEntry[];
  operationsItems: NavEntry[];
  user: UserSummary | null;
  darkMode?: boolean;
  showThemeToggle?: boolean;
  onToggleDarkMode?: () => void;
  onClose: () => void;
  onLogout: () => Promise<void>;
}

export function MobileDrawer({
  open,
  primaryLinks,
  operationsItems,
  user,
  darkMode,
  showThemeToggle,
  onToggleDarkMode,
  onClose,
  onLogout
}: MobileDrawerProps) {
  return (
    <div className={`mobile-drawer${open ? ' open' : ''}`}>
      <div className="mobile-group">
        {primaryLinks.map((item) => (
          <NavLink key={item.key} to={item.to} end={item.end} className="nav-link" onClick={onClose}>
            {item.icon}
            <span>{item.label}</span>
          </NavLink>
        ))}
      </div>

      {operationsItems.length > 0 && (
        <div className="mobile-group">
          <div className="nav-dropdown-heading">Operación</div>
          {operationsItems.map((item) => (
            <NavLink key={item.key} to={item.to} className="nav-link" onClick={onClose}>
              {item.icon}
              <span>{item.label}</span>
            </NavLink>
          ))}
        </div>
      )}

      {showThemeToggle && onToggleDarkMode && (
        <button
          type="button"
          className="btn btn-secondary"
          aria-label={messages.nav.toggleTheme}
          onClick={() => {
            onToggleDarkMode();
            onClose();
          }}
        >
          {darkMode ? <Sun size={18} /> : <Moon size={18} />}
          <span>{darkMode ? 'Modo claro' : 'Modo oscuro'}</span>
        </button>
      )}
      {user ? (
        <button type="button" className="btn btn-secondary" onClick={() => void onLogout()}>
          <LogOut size={18} aria-hidden="true" />
          <span>{messages.nav.logout}</span>
        </button>
      ) : (
        <div className="mobile-guest-actions">
          <Link to="/accounts" className="btn btn-secondary" onClick={onClose}>
            Crear cuenta
          </Link>
          <Link to="/access" className="btn btn-primary" onClick={onClose}>
            {messages.nav.login}
          </Link>
        </div>
      )}
    </div>
  );
}
