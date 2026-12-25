# SAO: Aincrad Launcher (Minecraft 1.20.1 Forge)

Launcher desktop personalizado em **Electron + React + TypeScript** feito para um servidor de **Sword Art Online** com **mods próprios de combate de Aincrad** (esquiva, parry, postura, Sword Skills, Duelos PvP e Andares de Aincrad).

## Funcionalidades

- **Autenticação Microsoft Original** (via `msmc`, com sessão guardada de forma encriptada usando Electron `safeStorage`).
- **Auto-Sync dos vossos Mods Próprios** via `manifest.json` remoto (HTTPS) com verificação de integridade **SHA-256** e limpeza opcional de mods antigos.
- **Modo Dev para Criadores de Mods**: opção para manter `.jar` locais na pasta `mods/` enquanto testam os vossos mods recém-compilados antes de os publicar.
- **Instalação Automática de Forge 1.20.1** + arranque via `minecraft-launcher-core` com **Auto-Connect (`quickPlay`)** direto para o servidor.
- **Estado do Servidor ao Vivo** (ping TCP nativo 1.20.1: online/offline, jogadores, latência em ms e MOTD).
- **Gestão de RAM e Java 17** (deteção automática de instalações Java 17 compatíveis + seletor manual + flags G1GC).
- **Consola em Tempo Real** com todos os logs do Forge/Minecraft para depurar crashes durante o desenvolvimento dos mods.

## Como Executar em Desenvolvimento

```bash
npm install
npm run dev
```

## Como Gerar o Instalador Windows (`.exe`)

```bash
npm run dist
```

O instalador será criado na pasta `release/`.

## Como Publicar os Vossos Próprios Mods no Auto-Sync

1. Compilem o vosso mod Forge 1.20.1 (ex: `aincrad-combat-core-0.1.0.jar`).
2. Gerem o hash SHA-256 com o utilitário incluído:
   ```bash
   node scripts/hash-mod.mjs caminho/para/aincrad-combat-core-0.1.0.jar
   ```
3. Façam upload do `.jar` (por exemplo para **GitHub Releases**, Cloudflare R2 ou o vosso VPS).
4. Atualizem o vosso `manifest.json` (usando `public/default-manifest.json` como modelo) com o `url` direto do `.jar` e o `sha256`.
5. Coloquem o link do `manifest.json` em **NerveGear Config → URL do Manifest JSON Remoto** (ou definam-no como padrão em `electron/configStore.ts`).
