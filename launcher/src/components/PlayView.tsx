import React from 'react';
import {
  Activity,
  AlertTriangle,
  Flame,
  FolderOpen,
  Play,
  RefreshCw,
  Shield,
  Sparkles,
} from 'lucide-react';
import {
  AccountProfile,
  JavaInstallation,
  LaunchStatusEvent,
  LauncherSettings,
  ModpackManifest,
  ServerStatusResult,
  SyncProgressEvent,
} from '../types/launcher';

interface PlayViewProps {
  profile: AccountProfile | null;
  manifest: ModpackManifest | null;
  settings: LauncherSettings | null;
  serverStatus: ServerStatusResult | null;
  pinging: boolean;
  onRefreshPing: () => void;
  launchStatus: LaunchStatusEvent;
  syncProgress: SyncProgressEvent | null;
  onLaunch: (loader?: 'forge' | 'fabric') => void;
  onLogin: () => void;
  javaList: JavaInstallation[];
  onOpenModsFolder: (loader?: 'forge' | 'fabric') => void;
  errorMessage: string | null;
}

export const PlayView: React.FC<PlayViewProps> = ({
  profile,
  manifest,
  settings,
  serverStatus,
  pinging,
  onRefreshPing,
  launchStatus,
  syncProgress,
  onLaunch,
  onLogin,
  javaList,
  onOpenModsFolder,
  errorMessage,
}) => {
  const isBusy =
    launchStatus.stage === 'syncing' ||
    launchStatus.stage === 'forge' ||
    launchStatus.stage === 'downloading' ||
    launchStatus.stage === 'launching' ||
    launchStatus.stage === 'running';

  const hasJava17 =
    Boolean(settings?.javaPath) || javaList.some((j) => j.isCompatible);

  const activePercent =
    launchStatus.stage === 'syncing' && syncProgress
      ? syncProgress.percent
      : launchStatus.percent;

  const activeMessage =
    launchStatus.stage === 'syncing' && syncProgress
      ? syncProgress.message
      : launchStatus.message;

  return (
    <div>
      {/* Hero Banner */}
      <section className="hero-banner">
        <div className="floor-pill">
          <Sparkles size={13} />
          <span>{manifest?.currentFloor || 'Floor 1 — Town of Beginnings'}</span>
        </div>

        <h1 className="hero-title">
          {manifest?.packName || 'SAO: Aincrad'}
        </h1>

        <p className="hero-desc">
          Servidor de Sword Art Online construído com os nossos próprios mods originais de combate
          de Aincrad — animações de arma, esquiva, parry, gestão de postura, Sword Skills,
          Duelos PvP e Raids de Boss por Andar em Minecraft 1.20.1 Forge.
        </p>

        <div className="hero-actions" style={{ flexWrap: 'wrap', gap: 10 }}>
          {profile ? (
            <>
              <button
                className="btn-link-start"
                onClick={() => onLaunch('forge')}
                disabled={isBusy}
              >
                <Play size={18} fill="currentColor" />
                <span>
                  {launchStatus.stage === 'running'
                    ? 'EM AINCRAD...'
                    : isBusy
                      ? 'A SINCRONIZAR...'
                      : 'LINK START (FORGE)'}
                </span>
              </button>
              <button
                className="btn-link-start"
                style={{
                  background: 'linear-gradient(135deg, #22d3ee 0%, #0284c7 55%, #0369a1 100%)',
                  borderColor: '#0284c7',
                }}
                onClick={() => onLaunch('fabric')}
                disabled={isBusy}
              >
                <Play size={18} fill="currentColor" />
                <span>
                  {launchStatus.stage === 'running'
                    ? 'EM AINCRAD...'
                    : isBusy
                      ? 'A SINCRONIZAR...'
                      : 'LINK START (FABRIC)'}
                </span>
              </button>
            </>
          ) : (
            <button className="btn-link-start" onClick={onLogin}>
              <Shield size={18} />
              <span>AUTENTICAR MICROSOFT</span>
            </button>
          )}

          <button className="btn-secondary" onClick={() => onOpenModsFolder('forge')}>
            <FolderOpen size={16} />
            <span>mods/ Forge</span>
          </button>
          <button className="btn-secondary" onClick={() => onOpenModsFolder('fabric')}>
            <FolderOpen size={16} />
            <span>mods/ Fabric</span>
          </button>

          <div style={{ marginLeft: 'auto', fontSize: 13, color: '#9ab0cc' }}>
            <div>
              Auto-Connect:{' '}
              <strong style={{ color: settings?.autoConnect ? '#4ade80' : '#ffb02e' }}>
                {settings?.autoConnect ? 'ATIVO' : 'DESATIVADO'}
              </strong>
            </div>
            <div>
              RAM Alocada:{' '}
              <strong style={{ color: '#38d6ff' }}>
                {settings ? `${(settings.maxRamMb / 1024).toFixed(1)} GB` : '—'}
              </strong>
            </div>
          </div>
        </div>

        {!hasJava17 && (
          <div
            style={{
              marginTop: 14,
              padding: '10px 14px',
              borderRadius: 6,
              background: 'rgba(255, 176, 46, 0.12)',
              border: '1px solid rgba(255, 176, 46, 0.45)',
              color: '#ffd080',
              display: 'flex',
              alignItems: 'center',
              gap: 10,
              fontSize: 13,
            }}
          >
            <AlertTriangle size={16} />
            <span>
              Java 17 não detetado automaticamente. Minecraft 1.20.1 Forge requer Java 17 — instala
              Eclipse Temurin 17 ou configura o caminho em <strong>NerveGear Config</strong>.
            </span>
          </div>
        )}

        {errorMessage && (
          <div
            style={{
              marginTop: 14,
              padding: '10px 14px',
              borderRadius: 6,
              background: 'rgba(255, 77, 109, 0.14)',
              border: '1px solid rgba(255, 77, 109, 0.45)',
              color: '#ff9eb0',
              fontSize: 13,
            }}
          >
            <strong>Erro:</strong> {errorMessage}
          </div>
        )}

        {(isBusy || launchStatus.stage === 'closed') && (
          <div className="sao-progress-wrap">
            <div className="sao-progress-header">
              <span>{activeMessage}</span>
              <span>{activePercent}%</span>
            </div>
            <div className="sao-progress-track">
              <div
                className="sao-progress-fill"
                style={{ width: `${Math.max(4, activePercent)}%` }}
              />
            </div>
          </div>
        )}
      </section>

      {/* Bottom 2-Column Grid */}
      <div className="grid-2">
        {/* Live Server Status */}
        <section className="sao-panel">
          <div className="section-heading">
            <div className="section-title">
              <Activity size={16} color="#38d6ff" />
              <span>Estado do Servidor</span>
            </div>
            <button
              className="btn-secondary"
              style={{ padding: '5px 10px', fontSize: 12 }}
              onClick={onRefreshPing}
              disabled={pinging}
            >
              <RefreshCw size={13} />
              <span>{pinging ? 'Ping...' : 'Atualizar'}</span>
            </button>
          </div>

          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              padding: '10px 12px',
              borderRadius: 6,
              background: 'rgba(6, 11, 20, 0.65)',
              border: '1px solid var(--border-subtle)',
            }}
          >
            <div>
              <div style={{ fontSize: 12, color: '#9ab0cc' }}>ENDEREÇO DO SERVIDOR</div>
              <div style={{ fontFamily: 'var(--font-mono)', fontSize: 13, color: '#eef6ff' }}>
                {settings?.serverHost || manifest?.serverHost || 'play.aincrad-sao.net'}:
                {settings?.serverPort || manifest?.serverPort || 25565}
              </div>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontWeight: 700, fontSize: 13 }}>
              <span className={`status-dot ${serverStatus?.online ? '' : 'offline'}`} />
              <span style={{ color: serverStatus?.online ? '#4ade80' : '#ff4d6d' }}>
                {serverStatus?.online ? 'ONLINE' : 'OFFLINE'}
              </span>
            </div>
          </div>

          <div className="server-stats-row">
            <div className="stat-box">
              <div className="stat-label">Jogadores</div>
              <div className="stat-value">
                {serverStatus?.online
                  ? `${serverStatus.playersOnline}/${serverStatus.playersMax}`
                  : '0 / 100'}
              </div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Latência</div>
              <div className="stat-value" style={{ color: '#38d6ff' }}>
                {serverStatus?.online ? `${serverStatus.latencyMs} ms` : '—'}
              </div>
            </div>
            <div className="stat-box">
              <div className="stat-label">Loader</div>
              <div className="stat-value" style={{ fontSize: 13, color: '#ffb02e' }}>
                Forge {manifest?.forgeVersion || '47.3.0'}
              </div>
            </div>
          </div>

          <div style={{ fontSize: 13, color: '#9ab0cc' }}>
            <strong>MOTD:</strong>{' '}
            {serverStatus?.motd || 'A aguardar ligação ao servidor de Aincrad...'}
          </div>
        </section>

        {/* Dev Updates / Combat News */}
        <section className="sao-panel">
          <div className="section-heading">
            <div className="section-title">
              <Flame size={16} color="#ffb02e" />
              <span>Novidades & Devlog</span>
            </div>
          </div>

          {(manifest?.news || []).map((item) => (
            <div key={item.id} className="news-item">
              <div className="news-meta">
                <span className="news-tag">{item.tag}</span>
                <span>{item.date}</span>
              </div>
              <div className="news-title">{item.title}</div>
              <div className="news-summary">{item.summary}</div>
            </div>
          ))}
        </section>
      </div>
    </div>
  );
};
