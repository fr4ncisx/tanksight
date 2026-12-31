import { useEffect, useMemo, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  CalendarClock,
  ChevronDown,
  Droplets,
  FileText,
  HelpCircle,
  MapPin,
  Menu,
  Moon,
  Settings,
  Shield,
  Sun,
  Wrench,
  X
} from 'lucide-react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { useSlidingPill } from '../hooks/useSlidingPill';
import { messages } from '../i18n/es-AR';
import type { PublicOverview } from '../types/network';
import { navKeyForPath, type NavKey } from '../utils/navOrder';
import {
  buildZoneNotices,
  friendlyRoleLabel,
  readSeenNoticeIds,
  saveSeenNoticeIds
} from '../utils/notices';
import { MobileDrawer } from './navbar/MobileDrawer';
import type { DropdownKey, NavEntry } from './navbar/navHelpers';
import { NoticeBellMenu } from './navbar/NoticeBellMenu';
import { ProfileMenu } from './navbar/ProfileMenu';

interface NavbarProps {
  darkMode?: boolean;
  onToggleDarkMode?: () => void;
  showThemeToggle?: boolean;
}

export function Navbar({ darkMode, onToggleDarkMode, showThemeToggle }: NavbarProps) {
  const { user, hasRole, logout } = useAuth();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [openMenu, setOpenMenu] = useState<DropdownKey | null>(null);
  const [seenIds, setSeenIds] = useState<Set<string>>(new Set());
  const [scrolled, setScrolled] = useState(false);
  const headerRef = useRef<HTMLElement | null>(null);
  const navigate = useNavigate();
  const location = useLocation();

  const homeZoneCode = user?.zoneCode ?? null;

  useEffect(() => {
    setSeenIds(homeZoneCode ? readSeenNoticeIds(homeZoneCode) : new Set());
  }, [homeZoneCode]);

  const overviewQuery = useQuery({
    queryKey: ['public-overview'],
    enabled: Boolean(homeZoneCode),
    staleTime: 30_000,
    queryFn: () => apiFetch<PublicOverview>('/api/v1/public/overview')
  });

  const zoneNotices = useMemo(
    () => buildZoneNotices(overviewQuery.data, homeZoneCode),
    [overviewQuery.data, homeZoneCode]
  );

  const unreadCount = useMemo(
    () => zoneNotices.filter((n) => !seenIds.has(n.id)).length,
    [zoneNotices, seenIds]
  );

  const markAllSeen = () => {
    if (!homeZoneCode) return;
    const merged = new Set([...seenIds, ...zoneNotices.map((n) => n.id)]);
    setSeenIds(merged);
    saveSeenNoticeIds(homeZoneCode, Array.from(merged));
  };

  useEffect(() => {
    setOpenMenu(null);
    setDrawerOpen(false);
  }, [location.pathname, location.search]);

  useEffect(() => {
    const syncScroll = () => {
      const next = window.scrollY > 8;
      setScrolled((prev) => (prev === next ? prev : next));
    };
    syncScroll();
    window.addEventListener('scroll', syncScroll, { passive: true });
    return () => window.removeEventListener('scroll', syncScroll);
  }, []);

  useEffect(() => {
    if (!openMenu) return;
    const onPointerDown = (event: MouseEvent) => {
      if (headerRef.current && !headerRef.current.contains(event.target as Node)) {
        setOpenMenu(null);
      }
    };
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpenMenu(null);
      }
    };
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [openMenu]);

  const toggleMenu = (key: DropdownKey) => {
    setOpenMenu((prev) => (prev === key ? null : key));
  };

  const handleLogout = async () => {
    await logout();
    setDrawerOpen(false);
    setOpenMenu(null);
    navigate('/');
  };

  const primaryLinks: NavEntry[] = [
    {
      key: 'map',
      to: '/',
      end: true,
      label: messages.nav.publicPortal,
      icon: <MapPin size={16} aria-hidden="true" />
    },
    {
      key: 'cuts',
      to: '/cuts',
      label: messages.nav.cuts,
      icon: <CalendarClock size={16} aria-hidden="true" />
    },
    {
      key: 'help',
      to: '/help',
      label: messages.nav.help,
      icon: <HelpCircle size={16} aria-hidden="true" />
    }
  ];

  const roleOperationsItems: NavEntry[] = [];
  if (hasRole('OPERATOR') || hasRole('ADMIN')) {
    roleOperationsItems.push({
      key: 'operator',
      to: '/operator',
      label: 'Panel operativo',
      description: 'Cisternas, cobertura, alertas y despacho',
      icon: <Shield size={16} aria-hidden="true" />
    });
    roleOperationsItems.push({
      key: 'flows',
      to: '/operator/flows',
      label: messages.nav.flow,
      description: 'Caudales de ingreso, salida e histórico',
      icon: <Activity size={16} aria-hidden="true" />
    });
  }
  if (hasRole('CREW') || hasRole('ADMIN')) {
    roleOperationsItems.push({
      key: 'crew',
      to: '/crew',
      label: messages.nav.crew,
      description: 'Asignaciones de campo y cierre de órdenes',
      icon: <Wrench size={16} aria-hidden="true" />
    });
  }
  if (hasRole('ADMIN')) {
    roleOperationsItems.push({
      key: 'admin',
      to: '/admin',
      label: messages.nav.admin,
      description: 'Parámetros, reglas y simulación de red',
      icon: <Settings size={16} aria-hidden="true" />
    });
  }

  const internalProfileItems = [
    {
      to: '/citizen',
      label: messages.nav.citizen,
      icon: <FileText size={16} aria-hidden="true" />,
      show: true
    },
    {
      to: '/crew',
      label: messages.nav.crew,
      icon: <Wrench size={16} aria-hidden="true" />,
      show: hasRole('CREW') || hasRole('ADMIN')
    },
    {
      to: '/operator',
      label: 'Panel operativo',
      icon: <Shield size={16} aria-hidden="true" />,
      show: hasRole('OPERATOR') || hasRole('ADMIN')
    },
    {
      to: '/admin',
      label: messages.nav.admin,
      icon: <Settings size={16} aria-hidden="true" />,
      show: hasRole('ADMIN')
    }
  ].filter((item) => item.show);

  const primaryRole = user?.roles[0] ? friendlyRoleLabel(user.roles[0]) : '';
  const activeNavKey = navKeyForPath(location.pathname);
  const isOperationsActive = activeNavKey === 'operations';
  const showOperations = roleOperationsItems.length > 0;
  const effectivePillKey =
    activeNavKey && (activeNavKey !== 'operations' || showOperations) ? activeNavKey : null;
  const { containerRef: navLinksRef, registerItem, pill } = useSlidingPill<NavKey>(effectivePillKey);

  return (
    <header className={`navbar${scrolled ? ' is-scrolled' : ''}`} ref={headerRef}>
      <div className="navbar-inner">
        <div className="navbar-left">
          <Link to="/" className="brand-link" onClick={() => setDrawerOpen(false)}>
            <span className="brand-mark" aria-hidden="true">
              <Droplets size={18} />
            </span>
            <span className="brand-copy">
              <span className="brand-title">{messages.appName}</span>
              <span className="brand-subtitle">Gestión hídrica</span>
            </span>
          </Link>

          <nav
            ref={navLinksRef}
            className={`nav-links${pill.measured ? ' has-pill' : ''}`}
            aria-label="Navegación principal"
          >
            <span
              aria-hidden="true"
              className={`nav-active-pill${pill.visible ? ' is-visible' : ''}${pill.animate ? ' is-animated' : ''}`}
              style={{
                transform: `translate3d(${pill.left}px, -50%, 0)`,
                width: `${pill.width}px`
              }}
            />
            {primaryLinks.map((item) => (
              <NavLink
                key={item.key}
                ref={registerItem(item.key as NavKey)}
                to={item.to}
                end={item.end}
                className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
              >
                <span>{item.label}</span>
              </NavLink>
            ))}

            {roleOperationsItems.length > 0 && (
              <div className="nav-dropdown-wrap">
                <button
                  ref={registerItem('operations')}
                  type="button"
                  className={`nav-trigger${isOperationsActive ? ' active' : ''}${openMenu === 'operations' ? ' open' : ''}`}
                  aria-haspopup="menu"
                  aria-expanded={openMenu === 'operations'}
                  onClick={() => toggleMenu('operations')}
                >
                  <span>Operación</span>
                  <ChevronDown
                    size={16}
                    aria-hidden="true"
                    className={`nav-chevron${openMenu === 'operations' ? ' rotated' : ''}`}
                  />
                </button>

                {openMenu === 'operations' && (
                  <div className="nav-dropdown-panel" role="menu" aria-label="Operación">
                    <div className="nav-dropdown-heading">Gestión interna</div>
                    {roleOperationsItems.map((item) => (
                      <NavLink
                        key={item.key}
                        to={item.to}
                        role="menuitem"
                        className="nav-dropdown-item"
                        onClick={() => setOpenMenu(null)}
                      >
                        <span className="nav-dropdown-icon" aria-hidden="true">
                          {item.icon}
                        </span>
                        <span className="nav-dropdown-copy">
                          <span className="nav-dropdown-title">{item.label}</span>
                          {item.description && (
                            <span className="nav-dropdown-desc">{item.description}</span>
                          )}
                        </span>
                      </NavLink>
                    ))}
                  </div>
                )}
              </div>
            )}
          </nav>
        </div>

        <div className="nav-actions">
          {showThemeToggle && onToggleDarkMode && (
            <button
              type="button"
              className="theme-toggle-btn"
              aria-label={darkMode ? 'Activar modo claro' : 'Activar modo oscuro'}
              aria-pressed={Boolean(darkMode)}
              title={darkMode ? 'Modo claro' : 'Modo oscuro'}
              onClick={onToggleDarkMode}
            >
              {darkMode ? <Sun size={18} aria-hidden="true" /> : <Moon size={18} aria-hidden="true" />}
            </button>
          )}

          {homeZoneCode && (
            <NoticeBellMenu
              open={openMenu === 'notices'}
              onToggle={() => toggleMenu('notices')}
              zoneNotices={zoneNotices}
              seenIds={seenIds}
              unreadCount={unreadCount}
              onMarkAllSeen={markAllSeen}
            />
          )}

          {user ? (
            <ProfileMenu
              user={user}
              primaryRole={primaryRole}
              items={internalProfileItems}
              open={openMenu === 'profile'}
              onToggle={() => toggleMenu('profile')}
              onClose={() => setOpenMenu(null)}
              onLogout={handleLogout}
            />
          ) : (
            <div className="nav-guest-actions desktop-only">
              <Link to="/accounts" className="btn btn-secondary">
                Crear cuenta
              </Link>
              <Link to="/access" className="btn btn-primary">
                {messages.nav.login}
              </Link>
            </div>
          )}
          <button
            type="button"
            className="menu-toggle"
            aria-label={drawerOpen ? messages.nav.closeMenu : messages.nav.openMenu}
            aria-expanded={drawerOpen}
            onClick={() => setDrawerOpen((prev) => !prev)}
          >
            {drawerOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
        </div>
      </div>

      <MobileDrawer
        open={drawerOpen}
        primaryLinks={primaryLinks}
        operationsItems={roleOperationsItems}
        user={user}
        darkMode={darkMode}
        showThemeToggle={showThemeToggle}
        onToggleDarkMode={onToggleDarkMode}
        onClose={() => setDrawerOpen(false)}
        onLogout={handleLogout}
      />
    </header>
  );
}
