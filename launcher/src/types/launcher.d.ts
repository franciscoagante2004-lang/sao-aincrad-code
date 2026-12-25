export interface LauncherSettings {
  minRamMb: number;
  maxRamMb: number;
  javaPath: string;
  windowWidth: number;
  windowHeight: number;
  fullscreen: boolean;
  autoConnect: boolean;
  closeOnLaunch: boolean;
  devModeKeepLocalMods: boolean;
  manifestUrl: string;
  serverHost: string;
  serverPort: number;
  jvmArgs: string;
}

export interface SettingsPayload {
  settings: LauncherSettings;
  totalRamMb: number;
  instanceDir: string;
  modsDir: string;
}

export interface JavaInstallation {
  path: string;
  version: string;
  major: number;
  vendor: string;
  isCompatible: boolean;
}

export interface AccountProfile {
  uuid: string;
  username: string;
  loggedInAt: string;
}

export interface ServerStatusResult {
  online: boolean;
  host: string;
  port: number;
  latencyMs: number;
  playersOnline: number;
  playersMax: number;
  motd: string;
  version: string;
  samplePlayers: string[];
  error?: string;
}

export type ModCategory = 'combat' | 'sao-core' | 'pvp' | 'world' | 'ui';

export interface ModManifestEntry {
  id: string;
  name: string;
  version: string;
  fileName: string;
  category: ModCategory;
  description: string;
  required: boolean;
  url: string;
  sha256?: string;
  sizeBytes?: number;
}

export interface ServerNewsItem {
  id: string;
  date: string;
  tag: string;
  title: string;
  summary: string;
}

export interface ModpackManifest {
  packName: string;
  packVersion: string;
  minecraftVersion: string;
  forgeVersion: string;
  currentFloor: string;
  serverHost: string;
  serverPort: number;
  mods: ModManifestEntry[];
  news: ServerNewsItem[];
}

export interface LocalModState {
  fileName: string;
  managed: boolean;
  modId?: string;
  name: string;
  version: string;
  category: ModCategory | 'local-dev';
  description: string;
  status: 'synced' | 'missing' | 'outdated' | 'pending-release' | 'local-dev';
  sizeBytes: number;
}

export interface SyncProgressEvent {
  phase: 'manifest' | 'checking' | 'downloading' | 'cleaning' | 'complete';
  message: string;
  current: number;
  total: number;
  percent: number;
}

export interface LaunchStatusEvent {
  stage: 'idle' | 'syncing' | 'forge' | 'downloading' | 'launching' | 'running' | 'closed' | 'error';
  message: string;
  percent: number;
}

export interface SaoLauncherBridge {
  window: {
    minimize: () => Promise<void>;
    maximize: () => Promise<void>;
    close: () => Promise<void>;
  };
  settings: {
    get: () => Promise<SettingsPayload>;
    save: (partial: Partial<LauncherSettings>) => Promise<LauncherSettings>;
  };
  java: {
    detect: () => Promise<JavaInstallation[]>;
    browse: () => Promise<{ path: string; info: JavaInstallation | null } | null>;
  };
  fs: {
    openModsDir: (loader?: 'forge' | 'fabric') => Promise<string>;
    openInstanceDir: () => Promise<string>;
  };
  auth: {
    restore: () => Promise<AccountProfile | null>;
    login: () => Promise<AccountProfile>;
    logout: () => Promise<boolean>;
    profile: () => Promise<AccountProfile | null>;
  };
  server: {
    ping: (host?: string, port?: number) => Promise<ServerStatusResult>;
  };
  mods: {
    inspect: () => Promise<{ manifest: ModpackManifest; source: 'remote' | 'local'; mods: LocalModState[] }>;
    sync: () => Promise<{
      manifest: ModpackManifest;
      downloaded: number;
      removed: number;
      skippedPending: number;
      mods: LocalModState[];
    }>;
    onSyncProgress: (callback: (event: SyncProgressEvent) => void) => () => void;
  };
  game: {
    isActive: () => Promise<boolean>;
    launch: (loader?: 'forge' | 'fabric') => Promise<boolean>;
    onStatus: (callback: (event: LaunchStatusEvent) => void) => () => void;
    onLog: (callback: (line: string) => void) => () => void;
  };
}

declare global {
  interface Window {
    saoLauncher: SaoLauncherBridge;
  }
}
