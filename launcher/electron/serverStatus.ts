import net from 'net';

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

function writeVarInt(value: number): Buffer {
  const bytes: number[] = [];
  let val = value >>> 0;
  do {
    let temp = val & 0x7f;
    val >>>= 7;
    if (val !== 0) temp |= 0x80;
    bytes.push(temp);
  } while (val !== 0);
  return Buffer.from(bytes);
}

function readVarInt(buffer: Buffer, offset: number): { value: number; bytesRead: number } | null {
  let numRead = 0;
  let result = 0;
  let read = 0;
  do {
    if (offset + numRead >= buffer.length) return null;
    read = buffer[offset + numRead];
    const value = read & 0x7f;
    result |= value << (7 * numRead);
    numRead++;
    if (numRead > 5) throw new Error('VarInt too big');
  } while ((read & 0x80) !== 0);
  return { value: result, bytesRead: numRead };
}

function stripMinecraftFormatting(text: string): string {
  return text.replace(/§[0-9a-fk-or]/gi, '').trim();
}

function extractMotd(description: unknown): string {
  if (typeof description === 'string') return stripMinecraftFormatting(description);
  if (description && typeof description === 'object') {
    const obj = description as { text?: string; extra?: Array<{ text?: string }> };
    let combined = obj.text || '';
    if (Array.isArray(obj.extra)) {
      combined += obj.extra.map((e) => e.text || '').join('');
    }
    return stripMinecraftFormatting(combined);
  }
  return 'Aincrad SAO Server';
}

export function pingMinecraftServer(host: string, port = 25565, timeoutMs = 4500): Promise<ServerStatusResult> {
  return new Promise((resolve) => {
    const startTime = Date.now();
    let settled = false;
    let buffer = Buffer.alloc(0);

    const finish = (result: ServerStatusResult) => {
      if (settled) return;
      settled = true;
      socket.destroy();
      resolve(result);
    };

    const socket = net.createConnection({ host, port });
    socket.setTimeout(timeoutMs);

    socket.on('connect', () => {
      // Handshake packet (Protocol 763 = MC 1.20.1, Next State = 1 Status)
      const hostBuf = Buffer.from(host, 'utf-8');
      const portBuf = Buffer.alloc(2);
      portBuf.writeUInt16BE(port, 0);

      const handshakeData = Buffer.concat([
        writeVarInt(0x00), // Packet ID
        writeVarInt(763), // Protocol version 1.20.1
        writeVarInt(hostBuf.length),
        hostBuf,
        portBuf,
        writeVarInt(1), // Next state: status
      ]);

      const handshakePacket = Buffer.concat([writeVarInt(handshakeData.length), handshakeData]);
      const statusRequestPacket = Buffer.from([0x01, 0x00]);
      socket.write(Buffer.concat([handshakePacket, statusRequestPacket]));
    });

    socket.on('data', (chunk) => {
      buffer = Buffer.concat([buffer, chunk]);
      try {
        let offset = 0;
        const packetLen = readVarInt(buffer, offset);
        if (!packetLen) return;
        offset += packetLen.bytesRead;

        if (buffer.length < offset + packetLen.value) return;

        const packetId = readVarInt(buffer, offset);
        if (!packetId || packetId.value !== 0x00) return;
        offset += packetId.bytesRead;

        const jsonLen = readVarInt(buffer, offset);
        if (!jsonLen) return;
        offset += jsonLen.bytesRead;

        if (buffer.length < offset + jsonLen.value) return;

        const jsonStr = buffer.subarray(offset, offset + jsonLen.value).toString('utf-8');
        const payload = JSON.parse(jsonStr);
        const latencyMs = Date.now() - startTime;

        const sample = Array.isArray(payload?.players?.sample)
          ? payload.players.sample.map((p: { name?: string }) => p.name).filter(Boolean)
          : [];

        finish({
          online: true,
          host,
          port,
          latencyMs,
          playersOnline: payload?.players?.online ?? 0,
          playersMax: payload?.players?.max ?? 100,
          motd: extractMotd(payload?.description),
          version: payload?.version?.name || '1.20.1 Forge',
          samplePlayers: sample,
        });
      } catch {
        // Wait for more bytes or fail on timeout
      }
    });

    socket.on('timeout', () => {
      finish({
        online: false,
        host,
        port,
        latencyMs: 0,
        playersOnline: 0,
        playersMax: 0,
        motd: 'Servidor offline ou inacessível',
        version: '1.20.1 Forge',
        samplePlayers: [],
        error: 'Timeout ao contactar o servidor',
      });
    });

    socket.on('error', (err) => {
      finish({
        online: false,
        host,
        port,
        latencyMs: 0,
        playersOnline: 0,
        playersMax: 0,
        motd: 'Servidor offline',
        version: '1.20.1 Forge',
        samplePlayers: [],
        error: err.message,
      });
    });
  });
}
