import { app } from 'electron';
import fs from 'fs';
import os from 'os';
import path from 'path';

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

export function getTotalSystemRamMb(): number {
  return Math.floor(os.totalmem() / (1024 * 1024));
}

export function getDefaultSettings(): LauncherSettings {
  const totalRam = getTotalSystemRamMb();
  const recommendedMax = Math.min(8192, Math.max(4096, Math.floor(totalRam * 0.5 / 512) * 512));
  return {
    minRamMb: 2048,
    maxRamMb: recommendedMax,
    javaPath: '',
    windowWidth: 1280,
    windowHeight: 720,
    fullscreen: false,
    autoConnect: true,
    closeOnLaunch: false,
    devModeKeepLocalMods: true,
    manifestUrl: '', // Empty = uses bundled default-manifest.json; set HTTPS URL for live auto-sync
    serverHost: 'play.aincrad-sao.net',
    serverPort: 25565,
    jvmArgs: '-XX:+UseG1GC -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:+UnlockExperimentalVMOptions',
  };
}

export function getLauncherDataDir(): string {
  const dir = path.join(app.getPath('userData'), 'instance-1.20.1-forge');
  fs.mkdirSync(dir, { recursive: true });
  return dir;
}

export function getFabricLauncherDataDir(): string {
  const dir = path.join(app.getPath('userData'), 'instance-1.21.4-fabric');
  fs.mkdirSync(dir, { recursive: true });
  return dir;
}

function getConfigPath(): string {
  return path.join(app.getPath('userData'), 'launcher-config.json');
}

export function loadSettings(): LauncherSettings {
  const defaults = getDefaultSettings();
  const configPath = getConfigPath();
  try {
    if (fs.existsSync(configPath)) {
      const raw = fs.readFileSync(configPath, 'utf-8');
      const parsed = JSON.parse(raw) as Partial<LauncherSettings>;
      return { ...defaults, ...parsed };
    }
  } catch {
    // Fallback to defaults if config is corrupted
  }
  return defaults;
}

export function saveSettings(partial: Partial<LauncherSettings>): LauncherSettings {
  const current = loadSettings();
  const merged: LauncherSettings = { ...current, ...partial };
  const configPath = getConfigPath();
  fs.mkdirSync(path.dirname(configPath), { recursive: true });
  fs.writeFileSync(configPath, JSON.stringify(merged, null, 2), 'utf-8');
  return merged;
}
