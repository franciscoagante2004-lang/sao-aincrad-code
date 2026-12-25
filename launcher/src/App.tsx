import React, { useCallback, useEffect, useState } from 'react';
import { ConsoleView } from './components/ConsoleView';
import { LinkStartOverlay } from './components/LinkStartOverlay';
import { ModsView } from './components/ModsView';
import { PlayView } from './components/PlayView';
import { SettingsView } from './components/SettingsView';
import { ActiveTab, Sidebar } from './components/Sidebar';
import { TitleBar } from './components/TitleBar';
import {
  AccountProfile,
  JavaInstallation,
  LaunchStatusEvent,
  LauncherSettings,
  LocalModState,
  ModpackManifest,
  ServerStatusResult,
  SyncProgressEvent,
} from './types/launcher';

export const App: React.FC = () => {
  const [activeTab, setActiveTab] = useState<ActiveTab>('play');
  const [profile, setProfile] = useState<AccountProfile | null>(null);
  const [authBusy, setAuthBusy] = useState(false);

  const [settings, setSettings] = useState<LauncherSettings | null>(null);
  const [totalRamMb, setTotalRamMb] = useState(8192);
  const [instanceDir, setInstanceDir] = useState('');

  const [javaList, setJavaList] = useState<JavaInstallation[]>([]);
  const [manifest, setManifest] = useState<ModpackManifest | null>(null);
  const [manifestSource, setManifestSource] = useState<'remote' | 'local'>('local');
  const [mods, setMods] = useState<LocalModState[]>([]);

  const [serverStatus, setServerStatus] = useState<ServerStatusResult | null>(null);
  const [pinging, setPinging] = useState(false);

  const [syncing, setSyncing] = useState(false);
  const [syncProgress, setSyncProgress] = useState<SyncProgressEvent | null>(null);

  const [launchStatus, setLaunchStatus] = useState<LaunchStatusEvent>({
    stage: 'idle',
    message: '',
    percent: 0,
  });
  const [showLinkOverlay, setShowLinkOverlay] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [logs, setLogs] = useState<string[]>([]);

  const playSaoSound = useCallback((name: 'click' | 'tab' | 'link_start' | 'startup' | 'dismiss' | 'notify', vol = 0.45) => {
    try {
      const audio = new Audio(`./sounds/${name}.wav`);
      audio.volume = vol;
      audio.play().catch(() => {});
    } catch {
      // Ignore audio autoplay restrictions
    }
  }, []);

  const handleSelectTab = useCallback((tab: ActiveTab) => {
    playSaoSound('tab', 0.45);
    setActiveTab(tab);
  }, [playSaoSound]);

  const appendLog = useCallback((line: string) => {
    setLogs((prev) => {
      const next = [...prev, line];
      return next.length > 1500 ? next.slice(next.length - 1500) : next;
    });
  }, []);

  const refreshPing = useCallback(async (host?: string, port?: number) => {
    if (!window.saoLauncher) return;
    setPinging(true);
    try {
      const res = await window.saoLauncher.server.ping(host, port);
      setServerStatus(res);
    } finally {
      setPinging(false);
    }
  }, []);

  const refreshMods = useCallback(async () => {
    if (!window.saoLauncher) return;
    try {
      const res = await window.saoLauncher.mods.inspect();
      setManifest(res.manifest);
      setManifestSource(res.source);
      setMods(res.mods);
    } catch (err) {
      appendLog(`[ERRO] Falha ao ler manifest: ${err instanceof Error ? err.message : String(err)}`);
    }
  }, [appendLog]);

  const detectJava = useCallback(async () => {
    if (!window.saoLauncher) return;
    const found = await window.saoLauncher.java.detect();
    setJavaList(found);
  }, []);

  useEffect(() => {
    if (!window.saoLauncher) return;

    // Initial bootstrap
    (async () => {
      const cfg = await window.saoLauncher.settings.get();
      setSettings(cfg.settings);
      setTotalRamMb(cfg.totalRamMb);
      setInstanceDir(cfg.instanceDir);

      detectJava();
      refreshMods();
      refreshPing(cfg.settings.serverHost, cfg.settings.serverPort);

      // Try restoring saved Microsoft session silently
      try {
        const restored = await window.saoLauncher.auth.restore();
        if (restored) {
          setProfile(restored);
          appendLog(`[Launcher] Sessão Microsoft restaurada para ${restored.username}.`);
        }
      } catch {
        // Ignore silent restore failure
      }
    })();

    const unsubSync = window.saoLauncher.mods.onSyncProgress((evt) => {
      setSyncProgress(evt as SyncProgressEvent);
    });

    const unsubStatus = window.saoLauncher.game.onStatus((evt) => {
      const status = evt as LaunchStatusEvent;
      setLaunchStatus(status);
      if (status.stage === 'launching') {
        setShowLinkOverlay(true);
      } else if (status.stage === 'running' || status.stage === 'error' || status.stage === 'closed') {
        setTimeout(() => setShowLinkOverlay(false), 1200);
      }
    });

    const unsubLog = window.saoLauncher.game.onLog((line) => {
      appendLog(line);
    });

    return () => {
      unsubSync();
      unsubStatus();
      unsubLog();
    };
  }, [appendLog, detectJava, refreshMods, refreshPing]);

  const handleLogin = async () => {
    if (!window.saoLauncher) return;
    setAuthBusy(true);
    setErrorMessage(null);
    try {
      const prof = await window.saoLauncher.auth.login();
      setProfile(prof);
      appendLog(`[Launcher] Sessão iniciada como ${prof.username} (Microsoft Original).`);
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      setErrorMessage(msg);
      appendLog(`[ERRO] Login Microsoft: ${msg}`);
    } finally {
      setAuthBusy(false);
    }
  };

  const handleLogout = async () => {
    if (!window.saoLauncher) return;
    await window.saoLauncher.auth.logout();
    setProfile(null);
    appendLog('[Launcher] Sessão Microsoft encerrada.');
  };

  const handleSyncMods = async () => {
    if (!window.saoLauncher) return;
    setSyncing(true);
    setErrorMessage(null);
    try {
      const res = await window.saoLauncher.mods.sync();
      setManifest(res.manifest);
      setMods(res.mods);
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      setErrorMessage(msg);
      appendLog(`[ERRO] Sync: ${msg}`);
    } finally {
      setSyncing(false);
    }
  };

  const handleLaunch = async (loader: 'forge' | 'fabric' = 'forge') => {
    if (!window.saoLauncher) return;
    playSaoSound('link_start', 0.55);
    setErrorMessage(null);
    try {
      await window.saoLauncher.game.launch(loader);
      await refreshMods();
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err);
      setErrorMessage(msg);
      setShowLinkOverlay(false);
    }
  };

  const handleSaveSettings = async (partial: Partial<LauncherSettings>) => {
    if (!window.saoLauncher) return;
    const updated = await window.saoLauncher.settings.save(partial);
    setSettings(updated);
    refreshPing(updated.serverHost, updated.serverPort);
    refreshMods();
  };

  const handleBrowseJava = async () => {
    if (!window.saoLauncher) return;
    const picked = await window.saoLauncher.java.browse();
    if (picked?.path) {
      const updated = await window.saoLauncher.settings.save({ javaPath: picked.path });
      setSettings(updated);
      detectJava();
    }
  };

  return (
    <div className="app-shell">
      <TitleBar packVersion={manifest?.packVersion} />

      <div className="workspace">
        <Sidebar
          activeTab={activeTab}
          onSelectTab={handleSelectTab}
          profile={profile}
          authBusy={authBusy}
          onLogin={() => { playSaoSound('click', 0.45); handleLogin(); }}
          onLogout={() => { playSaoSound('dismiss', 0.45); handleLogout(); }}
          modCount={mods.length}
          logCount={logs.length}
        />

        <main className="content-area">
          <div key={activeTab} className="vr-stage">
          {activeTab === 'play' && (
            <PlayView
              profile={profile}
              manifest={manifest}
              settings={settings}
              serverStatus={serverStatus}
              pinging={pinging}
              onRefreshPing={() => refreshPing()}
              launchStatus={launchStatus}
              syncProgress={syncProgress}
              onLaunch={handleLaunch}
              onLogin={handleLogin}
              javaList={javaList}
              onOpenModsFolder={(loader) => window.saoLauncher?.fs.openModsDir(loader)}
              errorMessage={errorMessage}
            />
          )}

          {activeTab === 'mods' && (
            <ModsView
              manifest={manifest}
              manifestSource={manifestSource}
              mods={mods}
              syncing={syncing}
              syncProgress={syncProgress}
              onSync={handleSyncMods}
              onOpenModsFolder={() => window.saoLauncher?.fs.openModsDir()}
            />
          )}

          {activeTab === 'settings' && settings && (
            <SettingsView
              settings={settings}
              totalRamMb={totalRamMb}
              instanceDir={instanceDir}
              javaList={javaList}
              onSave={handleSaveSettings}
              onDetectJava={detectJava}
              onBrowseJava={handleBrowseJava}
              onOpenInstanceDir={() => window.saoLauncher?.fs.openInstanceDir()}
            />
          )}

          {activeTab === 'console' && (
            <ConsoleView logs={logs} onClear={() => setLogs([])} />
          )}
          </div>
        </main>
      </div>

      <LinkStartOverlay
        visible={showLinkOverlay}
        message={launchStatus.message || 'A ligar ao NerveGear — Aincrad 1.21.4 Fabric'}
      />
    </div>
  );
};
