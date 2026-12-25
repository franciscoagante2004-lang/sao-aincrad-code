# SAO: Aincrad — Regras de Animação & Combate (State Machine)

Este documento guarda as regras oficiais de reprodução de animações `.saoanim.json` (60 FPS) no mod `aincradcombat`:

## 1. Block & Perfect Parry (`arpg_dual_xguard_parry.saoanim.json`)
- **Segurar Botão Direito (Block / Guard)**:
  - Reproduz entrada na guarda (`frames 0 → 12`) e **pausa/mantém** na postura de espadas cruzadas (`frames 12 ↔ 36` respiração subtil) enquanto o botão estiver premido.
- **Receber Ataque em Block normal (fora da janela de Parry)**:
  - Reproduz apenas o recuo de impacto até ~`1.0s` (`frames 36 → 62`) e **volta a pausar** na guarda (não executa o contra-ataque/riposte).
- **Perfect Parry (bloqueio no timing exato do golpe)**:
  - Cancela o dano, empurra/atordoa o atacante e reproduz a animação **até ao final** (`frames 44 → 120`, abertura explosiva de guard-break/riposte).

## 2. Combo 4-Hit (`arpg_dual_combo_4hit.saoanim.json`)
- **Deixar M1 (Botão Esquerdo) premido**:
  - Encadeia continuamente os 4 golpes (`Hit 1: 0–36`, `Hit 2: 36–72`, `Hit 3: 72–108`, `Hit 4 Finisher: 108–180`) enquanto o botão continuar premido.
- **Largar M1**:
  - Termina o golpe atual e regressa suavemente ao idle sem continuar o combo.
- **Clicar M1 várias vezes seguidas (Input Buffer)**:
  - Cada clique faz buffer do golpe seguinte (`10 ticks`) para encadear os ataques de forma fluida sem perder inputs.

## 3. Ataques Especiais & Locomoção
- **Shift + M1 (Heavy Attack)**: `arpg_dual_heavy_charged.saoanim.json` (`0–135`)
- **Sprint + M1 (Dash Slash)**: `arpg_dual_dash_slash.saoanim.json` (`0–90`)
- **Idle Normal / Low Stamina (< 30%) / Dual Wield**: `sao_idle_normal` / `sao_idle_breathing` / `sao_dual_idle_kiritostance`
- **Andar**: `sao_walk_kirito_tiktok`
- **Correr (1 Espada / Dual Wield)**: `sao_sprint_kirito_gif` / `sao_sprint_kirito_dual`
