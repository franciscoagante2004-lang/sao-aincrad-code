# HANDOFF — SAO: Aincrad (Minecraft RPG)

**Última atualização:** 2026-12-14  
**Commit atual (`origin/main`):** `7d4ff85`  
**Repositório:** `https://github.com/franciscoagante2004-lang/sao-aincrad-project`

---

## 1. Objetivo do Projeto
Construir um modpack/RPG completo de **Sword Art Online (SAO): Aincrad** para Minecraft, com:
- **Sistema de Combate Estilo NightfallCraft / Anime** (`aincrad-combat-mod`): 14 classes de armas dinâmicas (One-Handed Sword, Dual Swords, Rapier, Greatsword, Katana, Greataxe, Axe, Two-Handed Shield, Spear, Halberd, Mace, Dagger, Dual Daggers, Scythe), cada uma com animações de combo 4-hit, velocidade/cadência de ataque própria, 2 Sword Skills dedicadas (`X` e `C`), trilhos VFX de lâmina (*ribbon trails*), *guard/parry*, *dash* e *sheathing* (costas/cintura).
- **Movimentação & Parkour** (`ParCool` + animações personalizadas preferidas pelo utilizador): corrida/salto/aterragem/corrida na parede/slide/dash com as animações fluídas escolhidas pelo utilizador (mantidas intactas).
- **UI & Experiência VR estilo SAO** (`sao-ui-mod`): barra de vida/stamina/XP estilo SAO, barra de vida 3D por cima dos mobs, menu de pausa radial/VR com *gaze parallax* (movimento com o rato), inventário/equipamento com filtro e ordenação por classe, minimapa 3D VR atrás da personagem, ecrã de morte "YOU ARE DEAD" estilizado, hologramas 3D de XP/drops ao matar mobs e partículas triangulares de morte.
- **Bosses & Conteúdo de Andares** (`aincrad-bosses-mod`) e **Launcher Portátil** (`SAO-Aincrad-Launcher.exe`).

---

## 2. Estado Atual
- **Plataforma Ativa:** **Fabric 1.21.4** (Java 21 em `C:\Users\franc\.jdks\jdk-21.0.13.1+2`).
- **Build & Deploy:** Tudo a compilar sem erros e instalado na instância ativa do launcher.
- **Estado do Git:** Árvore limpa e sincronizada com `origin/main` (`7d4ff85`).
- **Nota:** O trabalho experimental feito em Forge 1.20.1 (`mods/sao-ui-forge` e `instance-1.20.1-forge`) está preservado no repositório caso seja necessário consultar assets ou referências, mas o projeto ativo voltou para **Fabric 1.21.4**.

---

## 3. Onde Está o Trabalho
| Componente | Caminho |
|---|---|
| Repositório do Projeto | `C:\Users\franc\.gemini\antigravity\scratch\sao-aincrad-project` |
| Mod de Combate (Fabric 1.21.4) | `C:\Users\franc\.gemini\antigravity\scratch\sao-aincrad-project\mods\aincrad-combat-mod` |
| Mod de UI SAO (Fabric 1.21.4) | `C:\Users\franc\.gemini\antigravity\scratch\sao-aincrad-project\mods\sao-ui-mod` |
| Mod de Bosses (Fabric 1.21.4) | `C:\Users\franc\.gemini\antigravity\scratch\sao-aincrad-project\mods\aincrad-bosses-mod` |
| Launcher (código-fonte) | `C:\Users\franc\.gemini\antigravity\scratch\sao-aincrad-project\launcher` |
| Launcher Portátil (.exe) | `C:\Users\franc\Documents\SAO-Aincrad-Launcher.exe` |
| Pasta `mods/` da Instância Ativa | `C:\Users\franc\AppData\Roaming\sao-aincrad-launcher\instance-1.21.4-fabric\mods` |

---

## 4. Ficheiros Principais Trabalhados Nesta Sessão
### Combate (`mods/aincrad-combat-mod`)
- `src/main/java/com/aincrad/combat/item/SaoWeaponStyle.java` — Definição das 14 classes, clips de combo, Sword Skills, posições de *sheathe* e novo `attackDurationScale`.
- `src/main/java/com/aincrad/combat/combat/CombatState.java` — Estado de combate do jogador (`playAnim` com duração personalizada).
- `src/main/java/com/aincrad/combat/combat/CombatServerHandler.java` — Lógica servidor de combos leves, Heavy Attack, Dash Attack, cooldowns e *hit-frames* escalados por classe.
- `src/main/java/com/aincrad/combat/network/S2CSyncCombatStatePacket.java` — Sincronização de `animDuration` e estado de combate para o cliente.
- `src/main/java/com/aincrad/combat/client/BladeRibbonTrailManager.java` — Gestão dos VFX de trilho das armas (incluindo textura `efn_nds_trail.png` das Ancient Sculk Twinblades).
- `src/main/resources/assets/aincradcombat/textures/vfx/nf/efn_nds_trail.png` — Textura de trilho extraída do NightfallCraft para `DUAL_BLADE`.

### UI (`mods/sao-ui-mod`)
- `src/main/java/com/aincrad/combat/client/SaoPauseScreen.java` — Menu de pausa SAO com *gaze parallax*.
- `src/main/java/com/aincrad/combat/client/SaoMinimapRenderer.java` — Minimapa 3D VR.

### Launcher (`launcher/`)
- Restaurado para a versão Fabric 1.21.4 (`dd717ca`) e recompilado com `npm run dist`.

---

## 5. O Que Mudou Nesta Sessão
1. **Regresso ao Fabric 1.21.4 (`eeee722`)**:
   - Launcher restaurado para Fabric 1.21.4 e `SAO-Aincrad-Launcher.exe` recompilado e copiado para `Documents`.
   - Extraída a textura de trilho das *Ancient Sculk Twinblades* (`efn_nds_trail.png`) do NightfallCraft e aplicada à classe `DUAL_BLADE` em `BladeRibbonTrailManager.java`.
2. **Correção do Texto Desfocado no UI + Posição do Minimapa VR (`461447f`)**:
   - Em `SaoPauseScreen.java`: `smoothGazeX/Y` arredondados para píxeis inteiros (`Math.round(...)`) antes da translação para que o texto deixe de ficar tremido/ilegível ao mexer o rato.
   - Em `SaoMinimapRenderer.java`: minimapa 3D VR em 3.ª pessoa movido para **atrás** da personagem (`fwdDist = -0.78`) em vez de à frente.
3. **Tempos de Ataque por Classe Estilo NightfallCraft (`7d4ff85`)**:
   - Auditadas todas as 14 classes: todas já tinham animações de combo próprias, mas usavam durações/cooldowns fixos.
   - Adicionado `attackDurationScale` a todas as 14 classes (de `0.66x` em Dual Daggers até `1.40x` em Greataxe), escalando duração da animação, cooldown de combo, Heavy Attack, Dash Attack e *hit-frame*.

---

## 6. Tentativas Falhadas / O Que Não Resultou
1. **Migração temporária para Forge 1.20.1 com mods do NightfallCraft (Epic Fight + ParCool)**:
   - Embora os ataques/VFX nativos do NightfallCraft funcionassem no Forge 1.20.1, tentar misturar as animações personalizadas do utilizador com o rig/esqueleto do Epic Fight causou corpos tortos, capa a flutuar e armas "soltas" nas mãos.
   - Além disso, o ParCool 4.0.2.0 exigia Forge 47.4.23+ (vs 47.4.4) e o UI do Forge perdeu funcionalidades em relação ao mod Fabric.
   - **Decisão tomada:** Voltar ao **Fabric 1.21.4**, onde todas as animações do utilizador e o UI SAO já funcionavam perfeitamente, e trazer os VFX, armas e tempos de ataque do NightfallCraft diretamente para o nosso mod Fabric.
2. **Erro de compilação menor em `BladeRibbonTrailManager.java`**:
   - Label `case DUAL_BLADE` duplicada ao mapear texturas → corrigida para `case RAPIER -> TEX_TRAIL_SPACE;`.
3. **Bloqueio de ficheiro ao copiar `SAO-Aincrad-Launcher.exe`**:
   - O `.exe` estava aberto durante a cópia; resolvido após fechar o launcher.
4. **Script de build do launcher**:
   - O script correto no `launcher/package.json` é `npm run dist` (e não `build:win`).

---

## 7. Próximos Passos
1. **Testar in-game (Fabric 1.21.4)**:
   - Validar a sensação e velocidade de ataque das 14 classes (rápidas vs médias vs pesadas) e confirmar se o *hit-frame* coincide bem com o arco visual da arma.
   - Confirmar a nitidez do texto no menu de pausa com *gaze parallax* e a posição do minimapa 3D VR atrás da personagem.
2. **Afinar animações e VFX por classe** (se necessário após teste):
   - Ajustar valores de `attackDurationScale` ou *hit-frames* de classes específicas que pareçam demasiado rápidas ou lentas.
   - Expandir VFX/trilhos específicos do NightfallCraft para mais classes/armas além de `DUAL_BLADE`.
3. **Continuar conteúdo SAO / Aincrad**:
   - Opção de configuração para escolher *sheathe* nas costas vs cintura (`SaoWeaponStyle.userSheatheOverride`).
   - Continuar bosses, armas e progressão dos andares de Aincrad.
