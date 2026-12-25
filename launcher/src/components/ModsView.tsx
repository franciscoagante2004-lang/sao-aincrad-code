import React from 'react';
import { FolderOpen, Package, RefreshCw } from 'lucide-react';
import { LocalModState, ModpackManifest, SyncProgressEvent } from '../types/launcher';

interface ModsViewProps {
  manifest: ModpackManifest | null;
  manifestSource: 'remote' | 'local';
  mods: LocalModState[];
  syncing: boolean;
  syncProgress: SyncProgressEvent | null;
  onSync: () => void;
  onOpenModsFolder: () => void;
}

const categoryLabels: Record<string, string> = {
  combat: 'Combate',
  pvp: 'PvP & Duelos',
  ui: 'HUD / UI',
  world: 'Andares & Bosses',
  'sao-core': 'SAO Core',
  'local-dev': 'Local Dev',
};

const statusLabels: Record<LocalModState['status'], string> = {
  synced: 'Sincronizado',
  missing: 'Em falta',
  outdated: 'Atualização pendente',
  'pending-release': 'Em Dev (sem URL)',
  'local-dev': 'Build Local (.jar)',
};

function formatBytes(bytes: number): string {
  if (!bytes) return '—';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export const ModsView: React.FC<ModsViewProps> = ({
  manifest,
  manifestSource,
  mods,
  syncing,
  syncProgress,
  onSync,
  onOpenModsFolder,
}) => {
  return (
    <div>
      <section className="sao-panel" style={{ marginBottom: 18 }}>
        <div className="section-heading" style={{ marginBottom: 8 }}>
          <div className="section-title">
            <Package size={17} color="#38d6ff" />
            <span>Ecossistema de Mods Próprios (1.20.1 Forge)</span>
          </div>
          <div style={{ display: 'flex', gap: 10 }}>
            <button className="btn-secondary" onClick={onOpenModsFolder}>
              <FolderOpen size={15} />
              <span>Abrir pasta mods/</span>
            </button>
            <button
              className="btn-secondary btn-amber"
              onClick={onSync}
              disabled={syncing}
            >
              <RefreshCw size={15} />
              <span>{syncing ? 'A sincronizar...' : 'Sincronizar Agora'}</span>
            </button>
          </div>
        </div>

        <p style={{ fontSize: 13.5, color: '#9ab0cc', lineHeight: 1.5 }}>
          Fonte do manifest:{' '}
          <strong style={{ color: '#38d6ff' }}>
            {manifestSource === 'remote' ? 'Remoto (HTTPS)' : 'Local embutido (default-manifest.json)'}
          </strong>
          {manifest ? ` • Pack v${manifest.packVersion} • Forge ${manifest.forgeVersion}` : ''}.
          <br />
          Enquanto desenvolvem os vossos próprios mods de combate e SAO, podem colocar os ficheiros{' '}
          <code>.jar</code> diretamente na pasta <code>mods/</code> (com <strong>Modo Dev</strong>{' '}
          ativo) ou publicar os links + hashes SHA-256 no <code>manifest.json</code> do servidor.
        </p>

        {syncing && syncProgress && (
          <div className="sao-progress-wrap">
            <div className="sao-progress-header">
              <span>{syncProgress.message}</span>
              <span>{syncProgress.percent}%</span>
            </div>
            <div className="sao-progress-track">
              <div className="sao-progress-fill" style={{ width: `${syncProgress.percent}%` }} />
            </div>
          </div>
        )}
      </section>

      <section>
        {mods.map((mod) => (
          <div key={`${mod.fileName}-${mod.managed}`} className="mod-card">
            <div style={{ flex: 1, minWidth: 0 }}>
              <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 4, flexWrap: 'wrap' }}>
                <strong style={{ fontSize: 16, color: '#eef6ff' }}>{mod.name}</strong>
                <span className={`mod-pill pill-${mod.category}`}>
                  {categoryLabels[mod.category] || mod.category}
                </span>
                <span style={{ fontFamily: 'var(--font-mono)', fontSize: 11.5, color: '#9ab0cc' }}>
                  v{mod.version}
                </span>
              </div>
              <div style={{ fontSize: 13.5, color: '#9ab0cc', marginBottom: 4 }}>
                {mod.description}
              </div>
              <div style={{ fontFamily: 'var(--font-mono)', fontSize: 11, color: '#5d7390' }}>
                {mod.fileName} • {formatBytes(mod.sizeBytes)}
              </div>
            </div>

            <span className={`status-chip chip-${mod.status}`}>
              {statusLabels[mod.status]}
            </span>
          </div>
        ))}
      </section>
    </div>
  );
};
