import { app, BrowserWindow, dialog, ipcMain, shell } from 'electron';
import path from 'path';
import {
  clearSession,
  getActiveProfile,
  loginWithMicrosoft,
  restoreMicrosoftSession,
} from './auth';
import {
  getFabricLauncherDataDir,
  getLauncherDataDir,
  getTotalSystemRamMb,
  LauncherSettings,
  loadSettings,
  saveSettings,
} from './configStore';
import { detectJavaInstallations, inspectJavaExecutable } from './javaManager';
import { isGameActive, launchMinecraft, ModLoaderTarget } from './minecraft';
import {
  fetchManifest,
  getModsDir,
  inspectInstalledMods,
  syncModsFromManifest,
} from './modSync';
import { pingMinecraftServer } from './serverStatus';

let mainWindow: BrowserWindow | null = null;
const isDev = !app.isPackaged;

function sendToRenderer(channel: string, payload: unknown) {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send(channel, payload);
  }
}

function createWindow() {
  const iconPath = path.join(__dirname, '..', isDev ? 'public' : 'dist', 'icon.png');
  mainWindow = new BrowserWindow({
    width: 1180,
    height: 740,
    minWidth: 1020,
    minHeight: 650,
    frame: false,
    backgroundColor: '#070b14',
    title: 'SAO: Aincrad Launcher',
    icon: iconPath,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
    },
  });

  if (isDev) {
    mainWindow.loadURL('http://127.0.0.1:5173');
  } else {
    mainWindow.loadFile(path.join(__dirname, '..', 'dist', 'index.html'));
  }

  mainWindow.on('closed', () => {
    mainWindow = null;
  });
}

app.whenReady().then(() => {
  createWindow();

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});

// Window controls
ipcMain.handle('window:minimize', () => mainWindow?.minimize());
ipcMain.handle('window:maximize', () => {
  if (!mainWindow) return;
  if (mainWindow.isMaximized()) mainWindow.unmaximize();
  else mainWindow.maximize();
});
ipcMain.handle('window:close', () => mainWindow?.close());

// Settings & System info
ipcMain.handle('settings:get', () => ({
  settings: loadSettings(),
  totalRamMb: getTotalSystemRamMb(),
  instanceDir: getLauncherDataDir(),
  modsDir: getModsDir(),
}));

ipcMain.handle('settings:save', (_event, partial: Partial<LauncherSettings>) => {
  return saveSettings(partial);
});

// Java management
ipcMain.handle('java:detect', async () => {
  return detectJavaInstallations();
});

ipcMain.handle('java:browse', async () => {
  if (!mainWindow) return null;
  const result = await dialog.showOpenDialog(mainWindow, {
    title: 'Selecionar executável Java 17 (javaw.exe / java)',
    properties: ['openFile'],
    filters: process.platform === 'win32' ? [{ name: 'Java Executable', extensions: ['exe'] }] : [],
  });
  if (result.canceled || result.filePaths.length === 0) return null;
  const selected = result.filePaths[0];
  const info = await inspectJavaExecutable(selected);
  return { path: selected, info };
});

// Folder shortcuts
ipcMain.handle('fs:openModsDir', async (_event, loader?: ModLoaderTarget) => {
  const dir = loader === 'fabric' ? path.join(getFabricLauncherDataDir(), 'mods') : getModsDir();
  await shell.openPath(dir);
  return dir;
});

ipcMain.handle('fs:openInstanceDir', async () => {
  const dir = getLauncherDataDir();
  await shell.openPath(dir);
  return dir;
});

// Microsoft Authentication
ipcMain.handle('auth:restore', async () => {
  return restoreMicrosoftSession();
});

ipcMain.handle('auth:login', async () => {
  return loginWithMicrosoft();
});

ipcMain.handle('auth:logout', async () => {
  clearSession();
  return true;
});

ipcMain.handle('auth:profile', () => {
  return getActiveProfile();
});

// Server Status (Live SLP ping)
ipcMain.handle('server:ping', async (_event, host?: string, port?: number) => {
  const settings = loadSettings();
  const targetHost = host?.trim() || settings.serverHost;
  const targetPort = port || settings.serverPort || 25565;
  return pingMinecraftServer(targetHost, targetPort);
});

// Manifest & Mods
ipcMain.handle('mods:inspect', async () => {
  const settings = loadSettings();
  const { manifest, source } = await fetchManifest(settings);
  const mods = await inspectInstalledMods(manifest);
  return { manifest, source, mods };
});

ipcMain.handle('mods:sync', async () => {
  const settings = loadSettings();
  const result = await syncModsFromManifest(
    settings,
    (progress) => sendToRenderer('mods:syncProgress', progress),
    (line) => sendToRenderer('game:log', line)
  );
  const mods = await inspectInstalledMods(result.manifest);
  return { ...result, mods };
});

// Launch Minecraft (1.20.1 Forge or 1.21.4 Fabric)
ipcMain.handle('game:isActive', () => isGameActive());

ipcMain.handle('game:launch', async (_event, loader?: ModLoaderTarget) => {
  const settings = loadSettings();
  await launchMinecraft(
    settings,
    {
      onStatus: (status) => sendToRenderer('game:status', status),
      onSyncProgress: (progress) => sendToRenderer('mods:syncProgress', progress),
      onLog: (line) => sendToRenderer('game:log', line),
      onGameLaunched: () => {
        if (settings.closeOnLaunch) {
          mainWindow?.minimize();
        }
      },
    },
    loader === 'fabric' ? 'fabric' : 'forge'
  );
  return true;
});
