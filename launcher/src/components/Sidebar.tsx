import React from 'react';
import {
  Cpu,
  LogIn,
  LogOut,
  Package,
  Settings,
  Swords,
  Terminal,
} from 'lucide-react';
import { AccountProfile } from '../types/launcher';

export type ActiveTab = 'play' | 'mods' | 'settings' | 'console';

interface SidebarProps {
  activeTab: ActiveTab;
  onSelectTab: (tab: ActiveTab) => void;
  profile: AccountProfile | null;
  authBusy: boolean;
  onLogin: () => void;
  onLogout: () => void;
  modCount: number;
  logCount: number;
}

export const Sidebar: React.FC<SidebarProps> = ({
  activeTab,
  onSelectTab,
  profile,
  authBusy,
  onLogin,
  onLogout,
  modCount,
  logCount,
}) => {
  return (
    <aside className="sidebar">
      <div>
        <div className="sidebar-logo-block">
          <div className="sidebar-title">AINCRAD</div>
          <div className="sidebar-sub">Aincrad RPG Edition</div>
        </div>

        <nav className="nav-list">
          <button
            className={`nav-item ${activeTab === 'play' ? 'active' : ''}`}
            onClick={() => onSelectTab('play')}
          >
            <Swords size={18} />
            <span>Link Start</span>
          </button>

          <button
            className={`nav-item ${activeTab === 'mods' ? 'active' : ''}`}
            onClick={() => onSelectTab('mods')}
          >
            <Package size={18} />
            <span>Mods Próprios</span>
            <span className="nav-badge">{modCount}</span>
          </button>

          <button
            className={`nav-item ${activeTab === 'settings' ? 'active' : ''}`}
            onClick={() => onSelectTab('settings')}
          >
            <Settings size={18} />
            <span>NerveGear Config</span>
          </button>

          <button
            className={`nav-item ${activeTab === 'console' ? 'active' : ''}`}
            onClick={() => onSelectTab('console')}
          >
            <Terminal size={18} />
            <span>Consola</span>
            {logCount > 0 && <span className="nav-badge">{logCount}</span>}
          </button>
        </nav>
      </div>

      <div className="account-card">
        {profile ? (
          <div>
            <div className="account-row">
              <img
                className="account-avatar"
                src={`https://mc-heads.net/avatar/${profile.uuid}/64`}
                alt={profile.username}
              />
              <div className="account-meta">
                <div className="account-name">{profile.username}</div>
                <div className="account-status">
                  <span className="status-dot" />
                  <span>Microsoft Original</span>
                </div>
              </div>
            </div>
            <button
              className="btn-secondary btn-danger"
              style={{ width: '100%', marginTop: 10, padding: '7px 10px', fontSize: 12 }}
              onClick={onLogout}
              disabled={authBusy}
            >
              <LogOut size={14} />
              <span>Terminar Sessão</span>
            </button>
          </div>
        ) : (
          <div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 10 }}>
              <Cpu size={18} color="#38d6ff" />
              <div>
                <div style={{ fontSize: 13, fontWeight: 700 }}>CONTA MICROSOFT</div>
                <div style={{ fontSize: 11, color: '#9ab0cc' }}>Obrigatória para entrar</div>
              </div>
            </div>
            <button
              className="btn-secondary"
              style={{
                width: '100%',
                borderColor: 'rgba(56, 214, 255, 0.5)',
                color: '#38d6ff',
              }}
              onClick={onLogin}
              disabled={authBusy}
            >
              <LogIn size={15} />
              <span>{authBusy ? 'A autenticar...' : 'Entrar com Microsoft'}</span>
            </button>
          </div>
        )}
      </div>
    </aside>
  );
};
