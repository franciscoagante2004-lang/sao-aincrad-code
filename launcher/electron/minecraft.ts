import { execFile } from 'child_process';
import fs from 'fs';
import path from 'path';
import { promisify } from 'util';
import { Client } from 'minecraft-launcher-core';

const execFileAsync = promisify(execFile);
import { getActiveMclcToken } from './auth';
import { getFabricLauncherDataDir, getLauncherDataDir, LauncherSettings } from './configStore';
import { detectJavaInstallations } from './javaManager';
import { syncModsFromManifest, SyncProgressEvent } from './modSync';

export type ModLoaderTarget = 'forge' | 'fabric';

export interface LaunchStatusEvent {
  stage: 'idle' | 'syncing' | 'forge' | 'downloading' | 'launching' | 'running' | 'closed' | 'error';
  message: string;
  percent: number;
}

let isLaunchingOrRunning = false;

export function isGameActive(): boolean {
  return isLaunchingOrRunning;
}

async function ensureForgeProfile(
  mcVersion: string,
  forgeVersion: string,
  javaPath: string,
  onLog: (line: string) => void
): Promise<string> {
  const rootDir = getLauncherDataDir();
  const customId = `${mcVersion}-forge-${forgeVersion}`;
  const profileJson = path.join(rootDir, 'versions', customId, `${customId}.json`);

  if (fs.existsSync(profileJson) && fs.statSync(profileJson).size > 500) {
    onLog(`[Forge] Perfil oficial ${customId} já instalado.`);
    return customId;
  }

  const fileName = `forge-${mcVersion}-${forgeVersion}-installer.jar`;
  const installerPath = path.join(rootDir, fileName);
  if (!fs.existsSync(installerPath) || fs.statSync(installerPath).size < 1_000_000) {
    const url = `https://maven.minecraftforge.net/net/minecraftforge/forge/${mcVersion}-${forgeVersion}/${fileName}`;
    onLog(`[Forge] A transferir instalador oficial ${fileName}...`);
    const response = await fetch(url);
    if (!response.ok) {
      throw new Error(`Não foi possível transferir Forge ${mcVersion}-${forgeVersion} (HTTP ${response.status}).`);
    }
    fs.writeFileSync(installerPath, Buffer.from(await response.arrayBuffer()));
  }

  const profilesFile = path.join(rootDir, 'launcher_profiles.json');
  if (!fs.existsSync(profilesFile)) {
    fs.writeFileSync(profilesFile, '{"profiles":{}}', 'utf-8');
  }

  onLog(`[Forge] A instalar cliente oficial ${customId}...`);
  const javaCli = javaPath.replace(/javaw\.exe$/i, 'java.exe');
  await execFileAsync(javaCli, ['-jar', installerPath, '--installClient', rootDir], { timeout: 180_000 });
  if (!fs.existsSync(profileJson)) {
    throw new Error(`Falha ao instalar perfil Forge ${customId}.`);
  }
  // Expand Forge 47.x JVM placeholders (${library_directory}, ${classpath_separator}, ${version_name}) for MCLC
  const libsDir = path.join(rootDir, 'libraries').replace(/\\/g, '/');
  const rawJson = fs.readFileSync(profileJson, 'utf-8')
    .replace(/\$\{library_directory\}/g, libsDir)
    .replace(/\$\{classpath_separator\}/g, path.delimiter)
    .replace(/\$\{version_name\}/g, customId);
  fs.writeFileSync(profileJson, rawJson, 'utf-8');
  onLog(`[Forge] Perfil ${customId} instalado com sucesso.`);
  return customId;
}

async function ensureFabricProfile(
  mcVersion: string,
  loaderVersion: string,
  onLog: (line: string) => void
): Promise<string> {
  const rootDir = getFabricLauncherDataDir();
  const versionsDir = path.join(rootDir, 'versions');
  if (fs.existsSync(versionsDir)) {
    const existing = fs.readdirSync(versionsDir).find((name) => name.startsWith('fabric-loader-') && name.endsWith(`-${mcVersion}`));
    if (existing) {
      const existingJson = path.join(versionsDir, existing, `${existing}.json`);
      if (fs.existsSync(existingJson) && fs.statSync(existingJson).size > 200) {
        onLog(`[Fabric] Perfil ${existing} já instalado.`);
        return existing;
      }
    }
  }

  const customId = `fabric-loader-${loaderVersion}-${mcVersion}`;
  const profileDir = path.join(versionsDir, customId);
  const profileJson = path.join(profileDir, `${customId}.json`);
  const url = `https://meta.fabricmc.net/v2/versions/loader/${mcVersion}/${loaderVersion}/profile/json`;
  onLog(`[Fabric] A transferir perfil ${customId}...`);
  const response = await fetch(url);
  if (!response.ok) {
    throw new Error(`Não foi possível transferir Fabric ${mcVersion}/${loaderVersion} (HTTP ${response.status}).`);
  }
  fs.mkdirSync(profileDir, { recursive: true });
  fs.writeFileSync(profileJson, await response.text(), 'utf-8');
  onLog(`[Fabric] Perfil ${customId} instalado com sucesso.`);
  return customId;
}

export async function launchMinecraft(
  settings: LauncherSettings,
  callbacks: {
    onStatus: (status: LaunchStatusEvent) => void;
    onSyncProgress: (progress: SyncProgressEvent) => void;
    onLog: (line: string) => void;
    onGameLaunched?: () => void;
  },
  loaderTarget: ModLoaderTarget = 'forge'
): Promise<void> {
  if (isLaunchingOrRunning) {
    throw new Error('O Minecraft já está a iniciar ou em execução.');
  }

  const auth = getActiveMclcToken();
  if (!auth) {
    throw new Error('Inicia sessão com a tua Conta Microsoft antes de fazer LINK START.');
  }

  if (loaderTarget === 'fabric') {
    const detected = await detectJavaInstallations();
    const java21 = detected.find((j) => j.major === 21) || detected.find((j) => j.major >= 21);
    if (!java21) {
      throw new Error(
        'Java 21 não encontrado! Minecraft 1.21.4 Fabric requer Java 21.'
      );
    }
    const javaPath = java21.path;
    callbacks.onLog(`[Java] Selecionado para Fabric 1.21.4: ${java21.vendor} ${java21.version} (${java21.path})`);

    isLaunchingOrRunning = true;
    try {
      const mcVersion = '1.21.4';
      callbacks.onStatus({ stage: 'forge', message: 'A preparar Fabric 1.21.4...', percent: 30 });
      const fabricCustomId = await ensureFabricProfile(mcVersion, '0.16.10', callbacks.onLog);

      const rootDir = getFabricLauncherDataDir();
      const launcher = new Client();

      const customArgs = [
        '--add-opens', 'java.base/java.lang.invoke=ALL-UNNAMED',
        '--add-opens', 'java.base/java.lang.reflect=ALL-UNNAMED',
        ...(settings.jvmArgs ? settings.jvmArgs.split(/\s+/).filter(Boolean) : []),
      ];

      const opts: Record<string, unknown> = {
        authorization: auth,
        root: rootDir,
        version: {
          number: mcVersion,
          type: 'release',
          custom: fabricCustomId,
        },
        javaPath,
        memory: {
          max: `${settings.maxRamMb}M`,
          min: `${settings.minRamMb}M`,
        },
        window: {
          width: settings.windowWidth,
          height: settings.windowHeight,
          fullscreen: settings.fullscreen,
        },
        customArgs,
        overrides: {
          detached: false,
        },
      };

      if (settings.autoConnect && settings.serverHost?.trim()) {
        opts.quickPlay = {
          type: 'multiplayer',
          identifier: `${settings.serverHost.trim()}:${settings.serverPort || 25565}`,
        };
      }

      launcher.on('debug', (e: string) => callbacks.onLog(`[DEBUG] ${e}`));
      launcher.on('data', (e: string) => callbacks.onLog(e.trimEnd()));
      launcher.on('progress', (e: { type: string; task: number; total: number }) => {
        const pct = e.total > 0 ? Math.min(98, 40 + Math.round((e.task / e.total) * 55)) : 50;
        callbacks.onStatus({
          stage: 'downloading',
          message: `A transferir ${e.type} (${e.task}/${e.total})...`,
          percent: pct,
        });
      });
      launcher.on('close', (code: number) => {
        isLaunchingOrRunning = false;
        callbacks.onLog(`[Minecraft Fabric] Processo encerrado com código ${code}.`);
        callbacks.onStatus({
          stage: 'closed',
          message: code === 0 ? 'Sessão Fabric encerrada.' : `O jogo fechou com código ${code}. Verifica a Consola.`,
          percent: 0,
        });
      });

      callbacks.onStatus({ stage: 'launching', message: 'LINK START! A iniciar NerveGear (Fabric 1.21.4)...', percent: 95 });
      callbacks.onLog(`[Launcher] A iniciar Minecraft ${mcVersion} (Fabric ${fabricCustomId}) com ${settings.maxRamMb}MB RAM.`);

      const childProcess = await launcher.launch(opts as never);
      if (childProcess) {
        callbacks.onStatus({ stage: 'running', message: 'Conectado a Aincrad (Fabric) — Jogo em execução!', percent: 100 });
        callbacks.onGameLaunched?.();
      } else {
        isLaunchingOrRunning = false;
        throw new Error('Falha ao iniciar o processo do Minecraft Fabric.');
      }
      return;
    } catch (err) {
      isLaunchingOrRunning = false;
      const message = err instanceof Error ? err.message : String(err);
      callbacks.onLog(`[ERRO] ${message}`);
      callbacks.onStatus({ stage: 'error', message, percent: 0 });
      throw err;
    }
  }

  // Resolve Java 17 (required by Minecraft 1.20.1 Forge)
  let javaPath = settings.javaPath?.trim();
  const detected = await detectJavaInstallations();
  const java17 = detected.find((j) => j.major === 17);
  if (!javaPath || !fs.existsSync(javaPath) || /jdk-21|java-21/i.test(javaPath)) {
    if (!java17) {
      throw new Error(
        'Java 17 não encontrado! Minecraft 1.20.1 Forge requer Java 17. Instala o Java 17 ou seleciona o caminho em Definições.'
      );
    }
    javaPath = java17.path;
    callbacks.onLog(`[Java] Selecionado automaticamente: ${java17.vendor} ${java17.version} (${java17.path})`);
  }

  isLaunchingOrRunning = true;

  try {
    // 1. Sync mods from manifest (devModeKeepLocalMods preserves all Forge 1.20.1 NightfallCraft mods!)
    callbacks.onStatus({ stage: 'syncing', message: 'A verificar mods de Aincrad (Forge 1.20.1)...', percent: 10 });
    const { manifest } = await syncModsFromManifest(settings, callbacks.onSyncProgress, callbacks.onLog);

    // 2. Ensure official Forge 1.20.1 client profile (avoids broken ForgeWrapper!)
    const forgeVer = manifest.forgeVersion || '47.4.4';
    callbacks.onStatus({ stage: 'forge', message: `A preparar Forge ${manifest.minecraftVersion} (${forgeVer})...`, percent: 35 });
    const forgeCustomId = await ensureForgeProfile(
      manifest.minecraftVersion,
      forgeVer,
      javaPath,
      callbacks.onLog
    );

    // 3. Configure MCLC using official installed Forge profile + inject Forge's arguments.jvm directly!
    const rootDir = getLauncherDataDir();
    const launcher = new Client();

    const serverHost = settings.serverHost?.trim() || manifest.serverHost;
    const serverPort = settings.serverPort || manifest.serverPort || 25565;

    // MCLC 3.18.2 ignores arguments.jvm in custom version JSONs, so we read and expand them explicitly!
    const forgeJsonPath = path.join(rootDir, 'versions', forgeCustomId, `${forgeCustomId}.json`);
    const libsDir = path.join(rootDir, 'libraries').replace(/\\/g, '/');
    const forgeJvmArgs: string[] = [];
    try {
      const parsedForge = JSON.parse(fs.readFileSync(forgeJsonPath, 'utf-8'));
      const rawJvm: unknown[] = parsedForge?.arguments?.jvm || [];
      for (const entry of rawJvm) {
        if (typeof entry === 'string') {
          forgeJvmArgs.push(
            entry
              .replace(/\$\{library_directory\}/g, libsDir)
              .replace(/\$\{classpath_separator\}/g, path.delimiter)
              .replace(/\$\{version_name\}/g, forgeCustomId)
          );
        }
      }
    } catch (e) {
      callbacks.onLog(`[Forge] Aviso ao ler arguments.jvm: ${String(e)}`);
    }

    const customArgs = [
      ...forgeJvmArgs,
      '--add-opens', 'java.base/java.lang.invoke=ALL-UNNAMED',
      '--add-opens', 'java.base/java.util.jar=ALL-UNNAMED',
      ...(settings.jvmArgs ? settings.jvmArgs.split(/\s+/).filter(Boolean) : []),
    ];

    const opts: Record<string, unknown> = {
      authorization: auth,
      root: rootDir,
      version: {
        number: manifest.minecraftVersion,
        type: 'release',
        custom: forgeCustomId,
      },
      javaPath,
      memory: {
        max: `${settings.maxRamMb}M`,
        min: `${settings.minRamMb}M`,
      },
      window: {
        width: settings.windowWidth,
        height: settings.windowHeight,
        fullscreen: settings.fullscreen,
      },
      customArgs,
      overrides: {
        detached: false,
      },
    };

    if (settings.autoConnect && serverHost) {
      // MC 1.20.1 supports QuickPlay multiplayer directly
      opts.quickPlay = {
        type: 'multiplayer',
        identifier: `${serverHost}:${serverPort}`,
      };
      callbacks.onLog(`[AutoConnect] Ligação direta configurada para ${serverHost}:${serverPort}`);
    }

    launcher.on('debug', (e: string) => {
      callbacks.onLog(`[DEBUG] ${e}`);
    });

    launcher.on('data', (e: string) => {
      callbacks.onLog(e.trimEnd());
    });

    launcher.on('progress', (e: { type: string; task: number; total: number }) => {
      const pct = e.total > 0 ? Math.min(98, 40 + Math.round((e.task / e.total) * 55)) : 50;
      callbacks.onStatus({
        stage: 'downloading',
        message: `A transferir ${e.type} (${e.task}/${e.total})...`,
        percent: pct,
      });
    });

    launcher.on('close', (code: number) => {
      isLaunchingOrRunning = false;
      callbacks.onLog(`[Minecraft] Processo encerrado com código ${code}.`);
      callbacks.onStatus({
        stage: 'closed',
        message: code === 0 ? 'Sessão encerrada.' : `O jogo fechou com código ${code}. Verifica a Consola.`,
        percent: 0,
      });
    });

    callbacks.onStatus({ stage: 'launching', message: 'LINK START! A iniciar NerveGear (Forge 1.20.1)...', percent: 95 });
    callbacks.onLog(`[Launcher] A iniciar Minecraft ${manifest.minecraftVersion} (Forge ${forgeVer}) com ${settings.maxRamMb}MB RAM.`);

    const childProcess = await launcher.launch(opts as never);
    if (childProcess) {
      callbacks.onStatus({ stage: 'running', message: 'Conectado a Aincrad — Jogo em execução!', percent: 100 });
      callbacks.onGameLaunched?.();
    } else {
      isLaunchingOrRunning = false;
      throw new Error('Falha ao iniciar o processo do Minecraft. Verifica os logs na Consola.');
    }
  } catch (err) {
    isLaunchingOrRunning = false;
    const message = err instanceof Error ? err.message : String(err);
    callbacks.onLog(`[ERRO] ${message}`);
    callbacks.onStatus({ stage: 'error', message, percent: 0 });
    throw err;
  }
}
