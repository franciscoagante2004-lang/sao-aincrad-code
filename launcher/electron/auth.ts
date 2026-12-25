import { app, safeStorage } from 'electron';
import fs from 'fs';
import path from 'path';
import { Auth } from 'msmc';

export interface AccountProfile {
  uuid: string;
  username: string;
  loggedInAt: string;
}

export interface MclcAuthPayload {
  access_token: string;
  client_token: string;
  uuid: string;
  name: string;
  user_properties: Record<string, unknown>;
  meta: {
    type: 'msa';
    xuid?: string;
    demo?: boolean;
  };
}

interface StoredSession {
  refreshToken: string;
  uuid: string;
  username: string;
  loggedInAt: string;
}

let activeMclcToken: MclcAuthPayload | null = null;
let activeProfile: AccountProfile | null = null;

function getSessionFilePath(): string {
  return path.join(app.getPath('userData'), 'msa-session.dat');
}

function saveSession(session: StoredSession): void {
  const filePath = getSessionFilePath();
  const json = JSON.stringify(session);
  if (safeStorage.isEncryptionAvailable()) {
    const encrypted = safeStorage.encryptString(json);
    fs.writeFileSync(filePath, encrypted);
  } else {
    fs.writeFileSync(filePath, Buffer.from(json, 'utf-8'));
  }
}

function loadSession(): StoredSession | null {
  const filePath = getSessionFilePath();
  if (!fs.existsSync(filePath)) return null;
  try {
    const raw = fs.readFileSync(filePath);
    const json = safeStorage.isEncryptionAvailable()
      ? safeStorage.decryptString(raw)
      : raw.toString('utf-8');
    return JSON.parse(json) as StoredSession;
  } catch {
    return null;
  }
}

export function clearSession(): void {
  activeMclcToken = null;
  activeProfile = null;
  const filePath = getSessionFilePath();
  if (fs.existsSync(filePath)) {
    fs.unlinkSync(filePath);
  }
}

export function getActiveProfile(): AccountProfile | null {
  return activeProfile;
}

export function getActiveMclcToken(): MclcAuthPayload | null {
  return activeMclcToken;
}

export async function loginWithMicrosoft(): Promise<AccountProfile> {
  const authManager = new Auth('select_account');
  const xboxManager = await authManager.launch('electron', {
    width: 520,
    height: 680,
    resizable: false,
    title: 'NerveGear Auth — Conta Microsoft',
  });

  const mcToken = await xboxManager.getMinecraft();
  const mclc = mcToken.mclc() as unknown as MclcAuthPayload;

  if (!mclc || !mclc.uuid || !mclc.name) {
    throw new Error('Esta conta Microsoft não possui licença de Minecraft: Java Edition.');
  }

  activeMclcToken = mclc;
  activeProfile = {
    uuid: mclc.uuid,
    username: mclc.name,
    loggedInAt: new Date().toISOString(),
  };

  const refreshToken = xboxManager.save();
  saveSession({
    refreshToken,
    uuid: activeProfile.uuid,
    username: activeProfile.username,
    loggedInAt: activeProfile.loggedInAt,
  });

  return activeProfile;
}

export async function restoreMicrosoftSession(): Promise<AccountProfile | null> {
  const stored = loadSession();
  if (!stored?.refreshToken) return null;

  try {
    const authManager = new Auth('select_account');
    const xboxManager = await authManager.refresh(stored.refreshToken);
    const mcToken = await xboxManager.getMinecraft();
    const mclc = mcToken.mclc() as unknown as MclcAuthPayload;

    activeMclcToken = mclc;
    activeProfile = {
      uuid: mclc.uuid,
      username: mclc.name,
      loggedInAt: new Date().toISOString(),
    };

    // Update persisted refresh token
    saveSession({
      refreshToken: xboxManager.save(),
      uuid: activeProfile.uuid,
      username: activeProfile.username,
      loggedInAt: activeProfile.loggedInAt,
    });

    return activeProfile;
  } catch {
    // Session expired or revoked; user will need to sign in again
    clearSession();
    return null;
  }
}
