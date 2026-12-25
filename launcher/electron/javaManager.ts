import { execFile } from 'child_process';
import fs from 'fs';
import os from 'os';
import path from 'path';
import { promisify } from 'util';

const execFileAsync = promisify(execFile);

export interface JavaInstallation {
  path: string;
  version: string;
  major: number;
  vendor: string;
  isCompatible: boolean; // MC 1.20.1 Forge requires Java 17
}

function parseJavaVersionOutput(output: string): { version: string; major: number; vendor: string } {
  const versionMatch = output.match(/version\s+"([^"]+)"/i);
  const version = versionMatch ? versionMatch[1] : 'unknown';

  let major = 0;
  if (version.startsWith('1.')) {
    const parts = version.split('.');
    major = parseInt(parts[1] || '0', 10);
  } else {
    const parts = version.split(/[._-]/);
    major = parseInt(parts[0] || '0', 10);
  }

  let vendor = 'OpenJDK';
  if (/temurin|adoptium/i.test(output)) vendor = 'Eclipse Temurin';
  else if (/zulu/i.test(output)) vendor = 'Azul Zulu';
  else if (/microsoft/i.test(output)) vendor = 'Microsoft OpenJDK';
  else if (/oracle|hotspot/i.test(output)) vendor = 'Oracle / HotSpot';
  else if (/corretto/i.test(output)) vendor = 'Amazon Corretto';

  return { version, major, vendor };
}

export async function inspectJavaExecutable(javaExe: string): Promise<JavaInstallation | null> {
  try {
    if (!fs.existsSync(javaExe)) return null;
    const { stderr, stdout } = await execFileAsync(javaExe, ['-version'], { timeout: 5000 });
    const combined = `${stderr}\n${stdout}`;
    const { version, major, vendor } = parseJavaVersionOutput(combined);
    if (!major) return null;
    return {
      path: javaExe,
      version,
      major,
      vendor,
      isCompatible: major === 17,
    };
  } catch {
    return null;
  }
}

function scanDirectoryForJava(baseDir: string, exeName: string, results: Set<string>) {
  if (!baseDir || !fs.existsSync(baseDir)) return;
  try {
    const entries = fs.readdirSync(baseDir, { withFileTypes: true });
    for (const entry of entries) {
      if (!entry.isDirectory()) continue;
      const directBin = path.join(baseDir, entry.name, 'bin', exeName);
      if (fs.existsSync(directBin)) results.add(directBin);

      const nestedJre = path.join(baseDir, entry.name, 'jre', 'bin', exeName);
      if (fs.existsSync(nestedJre)) results.add(nestedJre);

      const macHome = path.join(baseDir, entry.name, 'Contents', 'Home', 'bin', exeName);
      if (fs.existsSync(macHome)) results.add(macHome);
    }
  } catch {
    // Ignore permission errors
  }
}

export async function detectJavaInstallations(): Promise<JavaInstallation[]> {
  const isWin = process.platform === 'win32';
  const exeName = isWin ? 'javaw.exe' : 'java';
  const candidates = new Set<string>();

  if (process.env.JAVA_HOME) {
    candidates.add(path.join(process.env.JAVA_HOME, 'bin', exeName));
  }

  if (isWin) {
    const programFiles = [
      process.env['ProgramFiles'] || 'C:\\Program Files',
      process.env['ProgramFiles(x86)'] || 'C:\\Program Files (x86)',
    ];
    const vendorDirs = ['Java', 'Eclipse Adoptium', 'AdoptOpenJDK', 'Zulu', 'Microsoft', 'BellSoft', 'Amazon Corretto'];
    for (const pf of programFiles) {
      for (const vd of vendorDirs) {
        scanDirectoryForJava(path.join(pf, vd), exeName, candidates);
      }
    }

    // Scan user .jdks and Triggers Client Java 21 runtime automatically!
    const appData = process.env.APPDATA || path.join(os.homedir(), 'AppData', 'Roaming');
    scanDirectoryForJava(path.join(os.homedir(), '.jdks'), exeName, candidates);
    scanDirectoryForJava(path.join(appData, '.Triggers Client', 'runtime'), exeName, candidates);

    // Minecraft Launcher bundled Java 21 (java-runtime-delta)
    const localAppData = process.env.LOCALAPPDATA || path.join(os.homedir(), 'AppData', 'Local');
    const mcDelta = path.join(
      localAppData,
      'Packages',
      'Microsoft.4297127D64EC6_8wekyb3d8bbwe',
      'LocalCache',
      'Local',
      'runtime',
      'java-runtime-delta',
      'windows-x64',
      'java-runtime-delta',
      'bin',
      exeName
    );
    if (fs.existsSync(mcDelta)) candidates.add(mcDelta);

    // Check PATH via where
    try {
      const { stdout } = await execFileAsync('where', ['java'], { timeout: 3000 });
      for (const line of stdout.split(/\r?\n/)) {
        const trimmed = line.trim();
        if (trimmed && fs.existsSync(trimmed)) {
          const javaw = trimmed.replace(/java\.exe$/i, 'javaw.exe');
          candidates.add(fs.existsSync(javaw) ? javaw : trimmed);
        }
      }
    } catch {
      // Ignore if not on PATH
    }
  } else {
    scanDirectoryForJava('/usr/lib/jvm', exeName, candidates);
    scanDirectoryForJava('/Library/Java/JavaVirtualMachines', exeName, candidates);
  }

  const inspected: JavaInstallation[] = [];
  for (const candidate of candidates) {
    const info = await inspectJavaExecutable(candidate);
    if (info) inspected.push(info);
  }

  // Sort Java 17 first, then higher versions
  inspected.sort((a, b) => {
    if (a.isCompatible && !b.isCompatible) return -1;
    if (!a.isCompatible && b.isCompatible) return 1;
    return b.major - a.major;
  });

  return inspected;
}
