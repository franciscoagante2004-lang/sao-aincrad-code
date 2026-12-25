import { app } from 'electron';
import crypto from 'crypto';
import fs from 'fs';
import path from 'path';
import { getLauncherDataDir, LauncherSettings } from './configStore';

export type ModCategory = 'combat' | 'sao-core' | 'pvp' | 'world' | 'ui';

export interface ModManifestEntry {
  id: string;
  name: string;
  version: string;
  fileName: string;
  category: ModCategory;
  description: string;
  required: boolean;
  /** Direct HTTPS download URL to your compiled .jar (e.g. GitHub Release or VPS). Leave empty if local-only during dev. */
  url: string;
  /** Optional SHA-256 hex digest for integrity verification */
  sha256?: string;
  /** Size in bytes (optional, for UI display) */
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

function getDefaultManifestPath(): string {
  const candidates = [
    path.join(app.getAppPath(), 'dist', 'default-manifest.json'),
    path.join(app.getAppPath(), 'public', 'default-manifest.json'),
    path.join(process.cwd(), 'public', 'default-manifest.json'),
  ];
  for (const p of candidates) {
    if (fs.existsSync(p)) return p;
  }
  return candidates[0];
}

export function getModsDir(): string {
  const modsDir = path.join(getLauncherDataDir(), 'mods');
  fs.mkdirSync(modsDir, { recursive: true });
  return modsDir;
}

export async function sha256File(filePath: string): Promise<string> {
  return new Promise((resolve, reject) => {
    const hash = crypto.createHash('sha256');
    const stream = fs.createReadStream(filePath);
    stream.on('data', (chunk) => hash.update(chunk));
    stream.on('end', () => resolve(hash.digest('hex').toLowerCase()));
    stream.on('error', reject);
  });
}

export async function fetchManifest(settings: LauncherSettings): Promise<{ manifest: ModpackManifest; source: 'remote' | 'local' }> {
  const remoteUrl = settings.manifestUrl?.trim();
  if (remoteUrl && /^https?:\/\//i.test(remoteUrl)) {
    const response = await fetch(remoteUrl, { cache: 'no-store' });
    if (!response.ok) {
      throw new Error(`Falha ao obter manifest remoto (${response.status} ${response.statusText})`);
    }
    const manifest = (await response.json()) as ModpackManifest;
    return { manifest, source: 'remote' };
  }

  const localPath = getDefaultManifestPath();
  const raw = fs.readFileSync(localPath, 'utf-8');
  const manifest = JSON.parse(raw) as ModpackManifest;
  return { manifest, source: 'local' };
}

export async function inspectInstalledMods(manifest: ModpackManifest): Promise<LocalModState[]> {
  const modsDir = getModsDir();
  const diskFiles = fs.existsSync(modsDir)
    ? fs.readdirSync(modsDir).filter((f) => f.toLowerCase().endsWith('.jar'))
    : [];
  const diskSet = new Set(diskFiles);
  const states: LocalModState[] = [];

  for (const mod of manifest.mods) {
    const filePath = path.join(modsDir, mod.fileName);
    const exists = diskSet.has(mod.fileName);
    diskSet.delete(mod.fileName);

    let status: LocalModState['status'] = 'missing';
    let sizeBytes = mod.sizeBytes ?? 0;

    if (exists) {
      const stat = fs.statSync(filePath);
      sizeBytes = stat.size;
      if (mod.sha256 && mod.sha256.trim().length === 64) {
        const localHash = await sha256File(filePath);
        status = localHash === mod.sha256.toLowerCase() ? 'synced' : 'outdated';
      } else {
        status = 'synced';
      }
    } else if (!mod.url || !mod.url.trim()) {
      status = 'pending-release';
    }

    states.push({
      fileName: mod.fileName,
      managed: true,
      modId: mod.id,
      name: mod.name,
      version: mod.version,
      category: mod.category,
      description: mod.description,
      status,
      sizeBytes,
    });
  }

  // Remaining .jar files on disk are custom local dev builds dropped by the team
  for (const extraFile of diskSet) {
    const filePath = path.join(modsDir, extraFile);
    const stat = fs.statSync(filePath);
    states.push({
      fileName: extraFile,
      managed: false,
      name: extraFile.replace(/\.jar$/i, ''),
      version: 'LOCAL DEV',
      category: 'local-dev',
      description: 'Build local personalizada encontrada na pasta mods/ (não gerida pelo manifest).',
      status: 'local-dev',
      sizeBytes: stat.size,
    });
  }

  return states;
}

async function downloadFile(url: string, destination: string): Promise<void> {
  const response = await fetch(url);
  if (!response.ok) {
    throw new Error(`HTTP ${response.status} ao transferir ${path.basename(destination)}`);
  }
  const arrayBuffer = await response.arrayBuffer();
  const tempPath = `${destination}.tmp`;
  fs.writeFileSync(tempPath, Buffer.from(arrayBuffer));
  fs.renameSync(tempPath, destination);
}

export async function syncModsFromManifest(
  settings: LauncherSettings,
  onProgress: (event: SyncProgressEvent) => void,
  onLog: (line: string) => void
): Promise<{ manifest: ModpackManifest; downloaded: number; removed: number; skippedPending: number }> {
  onProgress({ phase: 'manifest', message: 'A carregar manifest do servidor...', current: 0, total: 1, percent: 5 });
  const { manifest, source } = await fetchManifest(settings);
  onLog(`[ModSync] Manifest "${manifest.packName}" v${manifest.packVersion} carregado (${source}).`);

  const modsDir = getModsDir();
  const managedFileNames = new Set(manifest.mods.map((m) => m.fileName));
  const toDownload: ModManifestEntry[] = [];
  let skippedPending = 0;

  onProgress({ phase: 'checking', message: 'A verificar integridade SHA-256 dos mods...', current: 0, total: manifest.mods.length, percent: 15 });

  for (let i = 0; i < manifest.mods.length; i++) {
    const mod = manifest.mods[i];
    const dest = path.join(modsDir, mod.fileName);

    if (!mod.url || !mod.url.trim()) {
      if (!fs.existsSync(dest)) {
        skippedPending++;
        onLog(`[ModSync] Mod "${mod.name}" ainda sem URL publicada (modo desenvolvimento local).`);
      }
      continue;
    }

    if (!fs.existsSync(dest)) {
      toDownload.push(mod);
    } else if (mod.sha256 && mod.sha256.trim().length === 64) {
      const localHash = await sha256File(dest);
      if (localHash !== mod.sha256.toLowerCase()) {
        onLog(`[ModSync] Hash diferente para ${mod.fileName} — a atualizar.`);
        toDownload.push(mod);
      }
    }
  }

  let downloaded = 0;
  for (let i = 0; i < toDownload.length; i++) {
    const mod = toDownload[i];
    const dest = path.join(modsDir, mod.fileName);
    const pct = 20 + Math.round(((i + 1) / Math.max(1, toDownload.length)) * 65);
    onProgress({
      phase: 'downloading',
      message: `A transferir ${mod.name} (${mod.version})...`,
      current: i + 1,
      total: toDownload.length,
      percent: pct,
    });
    onLog(`[ModSync] Transferindo ${mod.fileName} de ${mod.url}`);
    await downloadFile(mod.url, dest);

    if (mod.sha256 && mod.sha256.trim().length === 64) {
      const downloadedHash = await sha256File(dest);
      if (downloadedHash !== mod.sha256.toLowerCase()) {
        fs.unlinkSync(dest);
        throw new Error(`Falha de integridade SHA-256 em ${mod.fileName}`);
      }
    }
    downloaded++;
  }

  let removed = 0;
  if (!settings.devModeKeepLocalMods) {
    onProgress({ phase: 'cleaning', message: 'A limpar mods antigos não listados no manifest...', current: 0, total: 1, percent: 92 });
    const existing = fs.readdirSync(modsDir).filter((f) => f.toLowerCase().endsWith('.jar'));
    for (const file of existing) {
      if (!managedFileNames.has(file)) {
        fs.unlinkSync(path.join(modsDir, file));
        onLog(`[ModSync] Removido mod antigo: ${file}`);
        removed++;
      }
    }
  } else {
    onLog('[ModSync] Modo Dev ativo: mods .jar locais adicionais mantidos na pasta mods/.');
  }

  onProgress({
    phase: 'complete',
    message: `Sincronização concluída (${downloaded} atualizados, ${removed} removidos).`,
    current: 1,
    total: 1,
    percent: 100,
  });

  return { manifest, downloaded, removed, skippedPending };
}
