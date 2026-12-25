import { contextBridge, ipcRenderer } from 'electron';

const launcherApi = {
  window: {
    minimize: () => ipcRenderer.invoke('window:minimize'),
    maximize: () => ipcRenderer.invoke('window:maximize'),
    close: () => ipcRenderer.invoke('window:close'),
  },
  settings: {
    get: () => ipcRenderer.invoke('settings:get'),
    save: (partial: Record<string, unknown>) => ipcRenderer.invoke('settings:save', partial),
  },
  java: {
    detect: () => ipcRenderer.invoke('java:detect'),
    browse: () => ipcRenderer.invoke('java:browse'),
  },
  fs: {
    openModsDir: (loader?: 'forge' | 'fabric') => ipcRenderer.invoke('fs:openModsDir', loader),
    openInstanceDir: () => ipcRenderer.invoke('fs:openInstanceDir'),
  },
  auth: {
    restore: () => ipcRenderer.invoke('auth:restore'),
    login: () => ipcRenderer.invoke('auth:login'),
    logout: () => ipcRenderer.invoke('auth:logout'),
    profile: () => ipcRenderer.invoke('auth:profile'),
  },
  server: {
    ping: (host?: string, port?: number) => ipcRenderer.invoke('server:ping', host, port),
  },
  mods: {
    inspect: () => ipcRenderer.invoke('mods:inspect'),
    sync: () => ipcRenderer.invoke('mods:sync'),
    onSyncProgress: (callback: (event: unknown) => void) => {
      const listener = (_e: Electron.IpcRendererEvent, data: unknown) => callback(data);
      ipcRenderer.on('mods:syncProgress', listener);
      return () => ipcRenderer.removeListener('mods:syncProgress', listener);
    },
  },
  game: {
    isActive: () => ipcRenderer.invoke('game:isActive'),
    launch: (loader?: 'forge' | 'fabric') => ipcRenderer.invoke('game:launch', loader),
    onStatus: (callback: (event: unknown) => void) => {
      const listener = (_e: Electron.IpcRendererEvent, data: unknown) => callback(data);
      ipcRenderer.on('game:status', listener);
      return () => ipcRenderer.removeListener('game:status', listener);
    },
    onLog: (callback: (line: string) => void) => {
      const listener = (_e: Electron.IpcRendererEvent, line: string) => callback(line);
      ipcRenderer.on('game:log', listener);
      return () => ipcRenderer.removeListener('game:log', listener);
    },
  },
};

contextBridge.exposeInMainWorld('saoLauncher', launcherApi);
