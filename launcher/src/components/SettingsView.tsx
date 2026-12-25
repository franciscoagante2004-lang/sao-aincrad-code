import React, { useEffect, useState } from 'react';
import { Cpu, FolderOpen, HardDrive, RefreshCw, Save, Server } from 'lucide-react';
import { JavaInstallation, LauncherSettings } from '../types/launcher';

interface SettingsViewProps {
  settings: LauncherSettings;
  totalRamMb: number;
  instanceDir: string;
  javaList: JavaInstallation[];
  onSave: (partial: Partial<LauncherSettings>) => Promise<void>;
  onDetectJava: () => Promise<void>;
  onBrowseJava: () => Promise<void>;
  onOpenInstanceDir: () => void;
}

export const SettingsView: React.FC<SettingsViewProps> = ({
  settings,
  totalRamMb,
  instanceDir,
  javaList,
  onSave,
  onDetectJava,
  onBrowseJava,
  onOpenInstanceDir,
}) => {
  const [form, setForm] = useState<LauncherSettings>(settings);
  const [savedToast, setSavedToast] = useState(false);

  useEffect(() => {
    setForm(settings);
  }, [settings]);

  const maxAllowedRam = Math.min(16384, Math.max(4096, Math.floor((totalRamMb * 0.8) / 512) * 512));

  const handleSave = async () => {
    await onSave(form);
    setSavedToast(true);
    setTimeout(() => setSavedToast(false), 2200);
  };

  return (
    <div className="grid-2" style={{ gridTemplateColumns: '1fr 1fr' }}>
      {/* Left: RAM & Java */}
      <section className="sao-panel">
        <div className="section-heading">
          <div className="section-title">
            <Cpu size={16} color="#38d6ff" />
            <span>Memória RAM & Java 17</span>
          </div>
        </div>

        <div className="form-group">
          <label className="form-label">
            <span>RAM Máxima Alocada</span>
            <span style={{ color: '#38d6ff' }}>
              {(form.maxRamMb / 1024).toFixed(1)} GB ({form.maxRamMb} MB)
            </span>
          </label>
          <input
            type="range"
            className="range-slider"
            min={2048}
            max={maxAllowedRam}
            step={512}
            value={form.maxRamMb}
            onChange={(e) =>
              setForm((prev) => ({
                ...prev,
                maxRamMb: Number(e.target.value),
                minRamMb: Math.min(prev.minRamMb, Number(e.target.value)),
              }))
            }
          />
          <div style={{ fontSize: 12, color: '#5d7390', marginTop: 4 }}>
            RAM total do sistema: {(totalRamMb / 1024).toFixed(1)} GB (Recomendado: 4–8 GB para mods de combate).
          </div>
        </div>

        <div className="form-group">
          <label className="form-label">
            <span>Executável Java 17</span>
            <button
              className="btn-secondary"
              style={{ padding: '3px 8px', fontSize: 11 }}
              onClick={onDetectJava}
            >
              <RefreshCw size={12} />
              <span>Detetar</span>
            </button>
          </label>
          <div style={{ display: 'flex', gap: 8 }}>
            <input
              type="text"
              className="form-input"
              placeholder="Automático (Java 17 detetado)"
              value={form.javaPath}
              onChange={(e) => setForm((prev) => ({ ...prev, javaPath: e.target.value }))}
            />
            <button className="btn-secondary" style={{ whiteSpace: 'nowrap' }} onClick={onBrowseJava}>
              Procurar
            </button>
          </div>

          {javaList.length > 0 && (
            <div style={{ marginTop: 8, display: 'flex', flexDirection: 'column', gap: 6 }}>
              {javaList.map((j) => (
                <button
                  key={j.path}
                  className="btn-secondary"
                  style={{
                    justifyContent: 'space-between',
                    textTransform: 'none',
                    padding: '6px 10px',
                    fontSize: 12,
                    borderColor: j.isCompatible ? 'rgba(74, 222, 128, 0.4)' : 'rgba(255, 176, 46, 0.35)',
                  }}
                  onClick={() => setForm((prev) => ({ ...prev, javaPath: j.path }))}
                >
                  <span>
                    {j.vendor} <strong>Java {j.major}</strong> ({j.version})
                  </span>
                  <span style={{ color: j.isCompatible ? '#4ade80' : '#ffb02e', fontWeight: 700 }}>
                    {j.isCompatible ? '1.20.1 OK' : 'Incompatível'}
                  </span>
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="form-group">
          <label className="form-label">
            <span>Argumentos JVM (Otimização G1GC)</span>
          </label>
          <input
            type="text"
            className="form-input"
            value={form.jvmArgs}
            onChange={(e) => setForm((prev) => ({ ...prev, jvmArgs: e.target.value }))}
          />
        </div>

        <div className="form-group" style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
          <div>
            <label className="form-label"><span>Largura (px)</span></label>
            <input
              type="number"
              className="form-input"
              value={form.windowWidth}
              onChange={(e) => setForm((prev) => ({ ...prev, windowWidth: Number(e.target.value) || 1280 }))}
            />
          </div>
          <div>
            <label className="form-label"><span>Altura (px)</span></label>
            <input
              type="number"
              className="form-input"
              value={form.windowHeight}
              onChange={(e) => setForm((prev) => ({ ...prev, windowHeight: Number(e.target.value) || 720 }))}
            />
          </div>
        </div>
      </section>

      {/* Right: Server, Manifest & Dev Mode */}
      <section className="sao-panel">
        <div className="section-heading">
          <div className="section-title">
            <Server size={16} color="#ffb02e" />
            <span>Servidor, Auto-Sync & Dev</span>
          </div>
        </div>

        <div className="form-group" style={{ display: 'grid', gridTemplateColumns: '2fr 1fr', gap: 10 }}>
          <div>
            <label className="form-label"><span>IP / Domínio do Servidor</span></label>
            <input
              type="text"
              className="form-input"
              value={form.serverHost}
              onChange={(e) => setForm((prev) => ({ ...prev, serverHost: e.target.value }))}
            />
          </div>
          <div>
            <label className="form-label"><span>Porta</span></label>
            <input
              type="number"
              className="form-input"
              value={form.serverPort}
              onChange={(e) => setForm((prev) => ({ ...prev, serverPort: Number(e.target.value) || 25565 }))}
            />
          </div>
        </div>

        <div className="form-group">
          <label className="form-label">
            <span>URL do Manifest JSON Remoto (Auto-Sync)</span>
          </label>
          <input
            type="text"
            className="form-input"
            placeholder="Vazio = default-manifest.json local (ex: https://teusite.com/manifest.json)"
            value={form.manifestUrl}
            onChange={(e) => setForm((prev) => ({ ...prev, manifestUrl: e.target.value }))}
          />
        </div>

        <div className="toggle-row">
          <div>
            <div style={{ fontWeight: 700, fontSize: 14 }}>Auto-Connect ao Servidor</div>
            <div style={{ fontSize: 12, color: '#9ab0cc' }}>Entra direto no servidor ao clicar em LINK START</div>
          </div>
          <input
            type="checkbox"
            checked={form.autoConnect}
            onChange={(e) => setForm((prev) => ({ ...prev, autoConnect: e.target.checked }))}
          />
        </div>

        <div className="toggle-row">
          <div>
            <div style={{ fontWeight: 700, fontSize: 14 }}>Modo Dev: Manter Mods Locais (.jar)</div>
            <div style={{ fontSize: 12, color: '#9ab0cc' }}>
              Não apaga ficheiros .jar personalizados que coloques manualmente em mods/
            </div>
          </div>
          <input
            type="checkbox"
            checked={form.devModeKeepLocalMods}
            onChange={(e) => setForm((prev) => ({ ...prev, devModeKeepLocalMods: e.target.checked }))}
          />
        </div>

        <div className="toggle-row">
          <div>
            <div style={{ fontWeight: 700, fontSize: 14 }}>Ecrã Inteiro (Fullscreen)</div>
            <div style={{ fontSize: 12, color: '#9ab0cc' }}>Iniciar Minecraft em fullscreen</div>
          </div>
          <input
            type="checkbox"
            checked={form.fullscreen}
            onChange={(e) => setForm((prev) => ({ ...prev, fullscreen: e.target.checked }))}
          />
        </div>

        <div className="toggle-row">
          <div>
            <div style={{ fontWeight: 700, fontSize: 14 }}>Minimizar Launcher ao Iniciar</div>
            <div style={{ fontSize: 12, color: '#9ab0cc' }}>Recolhe a janela quando o jogo arranca</div>
          </div>
          <input
            type="checkbox"
            checked={form.closeOnLaunch}
            onChange={(e) => setForm((prev) => ({ ...prev, closeOnLaunch: e.target.checked }))}
          />
        </div>

        <div
          style={{
            marginTop: 14,
            padding: 10,
            borderRadius: 6,
            background: 'rgba(5, 9, 17, 0.65)',
            border: '1px solid var(--border-subtle)',
            fontSize: 11.5,
            color: '#9ab0cc',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 8,
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, overflow: 'hidden' }}>
            <HardDrive size={14} color="#38d6ff" />
            <span style={{ fontFamily: 'var(--font-mono)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {instanceDir}
            </span>
          </div>
          <button
            className="btn-secondary"
            style={{ padding: '4px 10px', fontSize: 11 }}
            onClick={onOpenInstanceDir}
          >
            <FolderOpen size={12} />
            <span>Abrir</span>
          </button>
        </div>

        <div style={{ marginTop: 18, display: 'flex', alignItems: 'center', gap: 12 }}>
          <button className="btn-link-start" style={{ padding: '10px 24px', fontSize: 13 }} onClick={handleSave}>
            <Save size={15} />
            <span>Guardar Definições</span>
          </button>
          {savedToast && (
            <span style={{ color: '#4ade80', fontWeight: 700, fontSize: 13 }}>
              Configurações guardadas!
            </span>
          )}
        </div>
      </section>
    </div>
  );
};
