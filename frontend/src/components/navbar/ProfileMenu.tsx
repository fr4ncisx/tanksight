import { ChevronDown, LogOut } from 'lucide-react';
import { NavLink } from 'react-router-dom';
import { messages } from '../../i18n/es-AR';
import type { UserSummary } from '../../types/identity';
import { initialsOf, type ProfileNavItem } from './navHelpers';

interface ProfileMenuProps {
  user: UserSummary;
  primaryRole: string;
  items: ProfileNavItem[];
  open: boolean;
  onToggle: () => void;
  onClose: () => void;
  onLogout: () => Promise<void>;
}

export function ProfileMenu({
  user,
  primaryRole,
  items,
  open,
  onToggle,
  onClose,
  onLogout
}: ProfileMenuProps) {
  return (
    <div className="profile-menu-wrap desktop-only">
      <button
        type="button"
        className="profile-trigger"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={onToggle}
      >
        <span className="nav-avatar" aria-hidden="true">
          {initialsOf(user.fullName)}
        </span>
        <span className="profile-meta">
          <span className="profile-name">{user.fullName}</span>
          <span className="profile-role">{primaryRole}</span>
        </span>
        <ChevronDown
          size={16}
          aria-hidden="true"
          className={`nav-chevron${open ? ' rotated' : ''}`}
        />
      </button>

      {open && (
        <div className="profile-menu" role="menu" aria-label="Menú de cuenta">
          {items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              role="menuitem"
              className={({ isActive }) => `profile-menu-item${isActive ? ' active' : ''}`}
              onClick={onClose}
            >
              {item.icon}
              <span>{item.label}</span>
            </NavLink>
          ))}
          <div className="profile-menu-divider" role="separator" />
          <button
            type="button"
            role="menuitem"
            className="profile-menu-item profile-menu-danger"
            onClick={() => void onLogout()}
          >
            <LogOut size={16} aria-hidden="true" />
            <span>{messages.nav.logout}</span>
          </button>
        </div>
      )}
    </div>
  );
}
