# SAO: Aincrad Project (Minecraft 1.20.1 Forge)

Monorepo completo do projeto **Sword Art Online — Nightfall Combat Edition**, contendo o **Launcher Desktop** (Electron + React + TypeScript) e os **Mods Próprios** em Minecraft 1.20.1 Forge.

## Estrutura do Repositório

```
sao-aincrad-project/
├── launcher/                   # SAO: Aincrad Launcher (Electron + React + MCLC + Microsoft Auth)
└── mods/
    └── aincrad-combat-mod/     # Mod 1.20.1 Forge (Animações 3ª/1ª pessoa, VFX 3D, 9 armas SAO, HUD NerveGear, /duel)
```

## Como Trabalhar Noutro PC

### Pré-requisitos
- **Node.js 20+** (para o Launcher)
- **JDK 17** (Eclipse Temurin 17 — para compilar o mod e correr Minecraft 1.20.1 Forge)
- **Git**

### 1. Clonar o Repositório
```bash
git clone https://github.com/franciscoagante2004-lang/sao-aincrad-project.git
cd sao-aincrad-project
```

### 2. Executar ou Gerar o `.exe` do Launcher
```bash
cd launcher
npm install

# Abrir em desenvolvimento
npm run dev

# Gerar executável portátil Windows (.exe em launcher/release/)
npm run dist
```

### 3. Compilar o Mod SAO (`aincradcombat-0.1.0.jar`)
```bash
cd mods/aincrad-combat-mod

# Windows (usa o Gradle Wrapper incluído — não precisa instalar Gradle!)
.\gradlew.bat build

# Linux / macOS
./gradlew build
```
O ficheiro `.jar` compilado é gerado em `mods/aincrad-combat-mod/build/libs/aincradcombat-0.1.0.jar`.

Para gerar o hash SHA-256 para o `manifest.json`:
```bash
node launcher/scripts/hash-mod.mjs mods/aincrad-combat-mod/build/libs/aincradcombat-0.1.0.jar
```
