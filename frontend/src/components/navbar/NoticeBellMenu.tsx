import { Bell, CheckCheck } from 'lucide-react';
import { messages } from '../../i18n/es-AR';
import type { OfficialNotice } from '../../utils/notices';

interface NoticeBellMenuProps {
  open: boolean;
  onToggle: () => void;
  zoneNotices: OfficialNotice[];
  seenIds: Set<string>;
  unreadCount: number;
  onMarkAllSeen: () => void;
}

export function NoticeBellMenu({
  open,
  onToggle,
  zoneNotices,
  seenIds,
  unreadCount,
  onMarkAllSeen
}: NoticeBellMenuProps) {
  return (
    <div className="notice-bell-wrap">
      <button
        type="button"
        className={`notice-trigger${open ? ' open' : ''}`}
        aria-label={
          unreadCount > 0 ? `Avisos oficiales (${unreadCount} sin leer)` : 'Avisos oficiales'
        }
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={onToggle}
      >
        <Bell size={18} aria-hidden="true" />
        <span className="notice-trigger-label desktop-only">{messages.nav.noticesLabel}</span>
        {unreadCount > 0 && (
          <span className="notice-badge mono" aria-hidden="true">
            {unreadCount > 9 ? '9+' : unreadCount}
          </span>
        )}
      </button>

      {open && (
        <div className="notice-panel" role="menu" aria-label="Avisos oficiales de tu domicilio">
          <div className="notice-panel-header">
            <span>Avisos oficiales de tu zona</span>
            {unreadCount > 0 && (
              <button type="button" className="notice-mark-btn" onClick={onMarkAllSeen}>
                <CheckCheck size={16} aria-hidden="true" />
                <span>Marcar leídos</span>
              </button>
            )}
          </div>
          {zoneNotices.length === 0 ? (
            <div className="notice-empty">
              Tu servicio funciona con normalidad. No hay avisos vigentes para tu domicilio.
            </div>
          ) : (
            <div className="notice-list">
              {zoneNotices.map((notice) => {
                const isUnread = !seenIds.has(notice.id);
                return (
                  <div
                    key={notice.id}
                    className={`notice-item notice-${notice.severity}${isUnread ? ' unread' : ''}`}
                  >
                    <div className="notice-item-head">
                      <strong>{notice.title}</strong>
                      {isUnread && <span className="notice-unread-dot" aria-label="Nuevo" />}
                    </div>
                    <span className="muted">{notice.detail}</span>
                    {notice.meta && <span className="muted">{notice.meta}</span>}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
