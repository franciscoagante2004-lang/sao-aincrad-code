package com.aincrad.engine.combat;

import com.aincrad.ui.item.SaoClassWeapons;
import net.minecraft.world.item.Item;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exact animation-analyzed collider, dual-hand, and multi-hit window bindings for all SAO weapon classes.
 */
public final class SaoWeaponCapabilities {
    private static final Map<Item, WeaponCapability> REGISTRY = new HashMap<>();
    private static WeaponCapability DUAL_SWORDS_CAP;
    private static WeaponCapability DUAL_DAGGERS_CAP;

    private SaoWeaponCapabilities() {}

    public static void init() {
        REGISTRY.clear();

        // 1. One-Handed Sword (Elucidator — Nightfall Sword)
        WeaponCapability sword = new WeaponCapability(
                "sao_one_handed_sword",
                WeaponCapability.Category.SWORD,
                WeaponCapability.Style.ONE_HAND,
                "nf_sword/nf_sword_idle", "nf_sword/nf_sword_walk", "nf_sword/nf_sword_run", "nf_sword/nf_sword_guard",
                List.of(
                        AttackPhase.basic("nf_sword/nf_sword_auto1", MultiOBBCollider.SWORD, 1.05F, 1.0F, AttackPhase.StunType.SHORT, false, 0.05F, 0.22F),
                        AttackPhase.basic("nf_sword/nf_sword_auto2", MultiOBBCollider.SWORD, 1.05F, 1.05F, AttackPhase.StunType.SHORT, false, 0.14F, 0.32F),
                        AttackPhase.basic("nf_sword/nf_sword_auto3", MultiOBBCollider.SWORD, 1.05F, 1.15F, AttackPhase.StunType.SHORT, false, 0.12F, 0.30F),
                        AttackPhase.basic("nf_sword/nf_sword_auto4", MultiOBBCollider.SWORD, 1.05F, 1.25F, AttackPhase.StunType.LONG, false, 0.16F, 0.32F)
                ),
                AttackPhase.basic("nf_sword/nf_sword_dash", MultiOBBCollider.SWORD, 1.15F, 1.3F, AttackPhase.StunType.LONG, false, 0.18F, 0.36F),
                AttackPhase.basic("nf_sword/nf_sword_airslash", MultiOBBCollider.SWORD, 1.15F, 1.2F, AttackPhase.StunType.SHORT, false, 0.10F, 0.30F),
                AttackPhase.skill("nf_sword/nf_sword_skill", MultiOBBCollider.SKILL_WIDE, 1.2F, 2.2F, AttackPhase.StunType.KNOCKDOWN, false, 0.10F, 0.26F, 0.30F, 0.44F)
        );
        REGISTRY.put(SaoClassWeapons.SAO_ONE_HANDED_SWORD, sword);
        REGISTRY.put(SaoClassWeapons.SAO_DARK_REPULSER, sword);

        // 2. Dual Swords (Elucidator + Dark Repulser; Skill 1: Stormatk 6-hit, Skill 2: Dancing Edge 4-hit)
        DUAL_SWORDS_CAP = new WeaponCapability(
                "sao_dual_swords",
                WeaponCapability.Category.SWORD,
                WeaponCapability.Style.TWO_HAND,
                "nf_dual/nf_dual_idle", "nf_dual/nf_dual_walk", "nf_dual/nf_dual_run", "ef/skill/guard_dualsword",
                List.of(
                        AttackPhase.basic("nf_dual/nf_dual_auto1", MultiOBBCollider.SWORD, 1.15F, 1.0F, AttackPhase.StunType.SHORT, true, 0.06F, 0.20F, 0.22F, 0.36F),
                        AttackPhase.basic("nf_dual/nf_dual_auto2", MultiOBBCollider.SWORD, 1.15F, 1.05F, AttackPhase.StunType.SHORT, true, 0.16F, 0.34F),
                        AttackPhase.basic("nf_dual/nf_dual_auto3", MultiOBBCollider.SWORD, 1.15F, 1.15F, AttackPhase.StunType.SHORT, true, 0.14F, 0.30F),
                        AttackPhase.basic("nf_dual/nf_dual_auto4", MultiOBBCollider.SWORD, 1.15F, 1.30F, AttackPhase.StunType.LONG, true, 0.18F, 0.34F)
                ),
                AttackPhase.basic("nf_dual/nf_dual_dash", MultiOBBCollider.SWORD, 1.2F, 1.35F, AttackPhase.StunType.LONG, true, 0.14F, 0.32F),
                AttackPhase.basic("nf_dual/nf_dual_airslash", MultiOBBCollider.SWORD, 1.2F, 1.25F, AttackPhase.StunType.SHORT, true, 0.15F, 0.45F),
                AttackPhase.skill("nf_dual/nf_dual_stormatk", MultiOBBCollider.SKILL_WIDE, 1.35F, 3.2F, AttackPhase.StunType.KNOCKDOWN, true,
                        0.06F, 0.16F, 0.18F, 0.28F, 0.30F, 0.40F, 0.42F, 0.52F, 0.54F, 0.64F, 0.66F, 0.80F),
                AttackPhase.skill("efx/dancing_edge", MultiOBBCollider.SKILL_WIDE, 0.95F, 2.6F, AttackPhase.StunType.KNOCKDOWN, true,
                        0.06F, 0.20F, 0.24F, 0.40F, 0.44F, 0.58F, 0.60F, 0.74F)
        );

        // 3. Rapier (Lambent Light; Skill 1: Linear, Skill 2: Star Splash 5-hit)
        REGISTRY.put(SaoClassWeapons.SAO_RAPIER, new WeaponCapability(
                "sao_rapier",
                WeaponCapability.Category.SWORD,
                WeaponCapability.Style.ONE_HAND,
                "rapier/rapier_idle", "rapier/rapier_walk", "rapier/rapier_run", "nf_sword/nf_sword_guard",
                List.of(
                        AttackPhase.basic("rapier/rapier_auto1", MultiOBBCollider.RAPIER, 1.25F, 0.95F, AttackPhase.StunType.SHORT, false, 0.10F, 0.45F),
                        AttackPhase.basic("rapier/rapier_auto2", MultiOBBCollider.RAPIER, 1.25F, 1.0F, AttackPhase.StunType.SHORT, false, 0.06F, 0.30F),
                        AttackPhase.basic("rapier/rapier_auto3", MultiOBBCollider.RAPIER, 1.25F, 1.05F, AttackPhase.StunType.SHORT, false, 0.06F, 0.30F),
                        AttackPhase.basic("rapier/rapier_auto4", MultiOBBCollider.RAPIER, 1.25F, 1.15F, AttackPhase.StunType.SHORT, false, 0.16F, 0.55F),
                        AttackPhase.basic("rapier/rapier_auto5", MultiOBBCollider.RAPIER, 1.25F, 1.30F, AttackPhase.StunType.LONG, false, 0.08F, 0.32F)
                ),
                AttackPhase.basic("rapier/rapier_dash", MultiOBBCollider.RAPIER, 1.3F, 1.35F, AttackPhase.StunType.LONG, false, 0.28F, 0.65F),
                AttackPhase.basic("rapier/rapier_airslash", MultiOBBCollider.RAPIER, 1.25F, 1.2F, AttackPhase.StunType.SHORT, false, 0.28F, 0.60F),
                AttackPhase.skill("rapier/rapier_skill_linear", MultiOBBCollider.RAPIER, 1.35F, 1.85F, AttackPhase.StunType.LONG, false, 0.24F, 0.50F),
                AttackPhase.skill("rapier/rapier_skill_star_splash", MultiOBBCollider.RAPIER, 1.35F, 2.6F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.06F, 0.16F, 0.20F, 0.30F, 0.34F, 0.44F, 0.48F, 0.58F, 0.62F, 0.78F)
        ));

        // 4. Katana (Karakurenai; Innate: Sakura Dance 3-hit)
        REGISTRY.put(SaoClassWeapons.SAO_KATANA, new WeaponCapability(
                "sao_katana",
                WeaponCapability.Category.UCHIGATANA,
                WeaponCapability.Style.TWO_HAND,
                "nf_tachi/nf_tachi_idle", "nf_tachi/nf_tachi_walk", "nf_tachi/nf_tachi_run", "hf_murasama/living/hf_murasama_guard",
                List.of(
                        AttackPhase.basic("nf_tachi/nf_tachi_auto1", MultiOBBCollider.KATANA, 1.15F, 1.0F, AttackPhase.StunType.SHORT, false, 0.08F, 0.28F),
                        AttackPhase.basic("nf_tachi/nf_tachi_auto2", MultiOBBCollider.KATANA, 1.15F, 1.1F, AttackPhase.StunType.SHORT, false, 0.12F, 0.32F),
                        AttackPhase.basic("nf_tachi/nf_tachi_auto3", MultiOBBCollider.KATANA, 1.15F, 1.25F, AttackPhase.StunType.LONG, false, 0.16F, 0.36F),
                        AttackPhase.basic("nf_tachi/nf_tachi_auto4", MultiOBBCollider.KATANA, 1.15F, 1.35F, AttackPhase.StunType.LONG, false, 0.18F, 0.36F),
                        AttackPhase.basic("nf_tachi/nf_tachi_auto5", MultiOBBCollider.KATANA, 1.15F, 1.45F, AttackPhase.StunType.KNOCKDOWN, false, 0.16F, 0.30F)
                ),
                AttackPhase.basic("nf_tachi/nf_tachi_dash", MultiOBBCollider.KATANA, 1.25F, 1.35F, AttackPhase.StunType.LONG, false, 0.14F, 0.32F),
                AttackPhase.basic("nf_tachi/nf_tachi_airslash", MultiOBBCollider.KATANA, 1.2F, 1.2F, AttackPhase.StunType.SHORT, false, 0.16F, 0.32F),
                AttackPhase.skill("kusabimaru/sakura_dance", MultiOBBCollider.SKILL_WIDE, 1.25F, 2.5F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.06F, 0.18F, 0.24F, 0.38F, 0.42F, 0.56F)
        ));

        // 5. Greatsword (Tyrant Dragon — Nightfall Greatsword + Charge-Up Steel Whirlwind)
        REGISTRY.put(SaoClassWeapons.SAO_GREATSWORD, new WeaponCapability(
                "sao_greatsword",
                WeaponCapability.Category.GREATSWORD,
                WeaponCapability.Style.TWO_HAND,
                "ng_greatsword/ng_great_idle", "ng_greatsword/ng_great_walk", "ng_greatsword/ng_great_run", "ef/skill/guard_greatsword",
                List.of(
                        AttackPhase.basic("efx/greatsword_auto1", MultiOBBCollider.GREATSWORD, 0.90F, 1.15F, AttackPhase.StunType.SHORT, false, 0.10F, 0.28F),
                        AttackPhase.basic("efx/greatsword_auto2", MultiOBBCollider.GREATSWORD, 0.90F, 1.20F, AttackPhase.StunType.SHORT, false, 0.14F, 0.36F),
                        AttackPhase.basic("efx/greatsword_auto3", MultiOBBCollider.GREATSWORD, 0.90F, 1.25F, AttackPhase.StunType.LONG, false, 0.12F, 0.32F),
                        AttackPhase.basic("efx/greatsword_auto4", MultiOBBCollider.GREATSWORD, 0.90F, 1.35F, AttackPhase.StunType.LONG, false, 0.14F, 0.30F),
                        AttackPhase.basic("efx/greatsword_auto5", MultiOBBCollider.GREATSWORD, 0.90F, 1.50F, AttackPhase.StunType.KNOCKDOWN, false, 0.20F, 0.38F)
                ),
                AttackPhase.basic("efx/greatsword_dash", MultiOBBCollider.GREATSWORD, 0.95F, 1.55F, AttackPhase.StunType.KNOCKDOWN, false, 0.20F, 0.38F),
                AttackPhase.basic("efx/greatsword_airslash", MultiOBBCollider.GREATSWORD, 0.95F, 1.4F, AttackPhase.StunType.LONG, false, 0.16F, 0.34F),
                AttackPhase.skill("ng_greatsword/ng_great_chargeskill", MultiOBBCollider.SKILL_SLAM, 1.05F, 2.7F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.22F, 0.38F, 0.42F, 0.56F, 0.60F, 0.76F),
                AttackPhase.skill("ef/skill/steel_whirlwind", MultiOBBCollider.SKILL_WIDE, 1.05F, 2.6F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.14F, 0.32F, 0.38F, 0.56F, 0.62F, 0.84F)
        ));

        // 7. Battleaxe (Stout Brand — Same Greatsword moveset + Charge-Up Steel Whirlwind)
        REGISTRY.put(SaoClassWeapons.SAO_GREATAXE, new WeaponCapability(
                "sao_greataxe", WeaponCapability.Category.AXE, WeaponCapability.Style.TWO_HAND,
                "ng_greatsword/ng_great_idle", "ng_greatsword/ng_great_walk", "ng_greatsword/ng_great_run", "ef/skill/guard_greatsword",
                List.of(
                        AttackPhase.basic("efx/greatsword_auto1", MultiOBBCollider.GREATAXE, 0.90F, 1.15F, AttackPhase.StunType.SHORT, false, 0.10F, 0.28F),
                        AttackPhase.basic("efx/greatsword_auto2", MultiOBBCollider.GREATAXE, 0.90F, 1.20F, AttackPhase.StunType.SHORT, false, 0.14F, 0.36F),
                        AttackPhase.basic("efx/greatsword_auto3", MultiOBBCollider.GREATAXE, 0.90F, 1.25F, AttackPhase.StunType.LONG, false, 0.12F, 0.32F),
                        AttackPhase.basic("efx/greatsword_auto4", MultiOBBCollider.GREATAXE, 0.90F, 1.35F, AttackPhase.StunType.LONG, false, 0.14F, 0.30F),
                        AttackPhase.basic("efx/greatsword_auto5", MultiOBBCollider.GREATAXE, 0.90F, 1.50F, AttackPhase.StunType.KNOCKDOWN, false, 0.20F, 0.38F)
                ),
                AttackPhase.basic("efx/greatsword_dash", MultiOBBCollider.GREATAXE, 0.95F, 1.55F, AttackPhase.StunType.KNOCKDOWN, false, 0.20F, 0.38F),
                AttackPhase.basic("efx/greatsword_airslash", MultiOBBCollider.GREATAXE, 0.95F, 1.4F, AttackPhase.StunType.LONG, false, 0.16F, 0.34F),
                AttackPhase.skill("ng_greatsword/ng_great_chargeskill", MultiOBBCollider.SKILL_SLAM, 1.05F, 2.7F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.22F, 0.38F, 0.42F, 0.56F, 0.60F, 0.76F),
                AttackPhase.skill("ef/skill/steel_whirlwind", MultiOBBCollider.SKILL_WIDE, 1.05F, 2.6F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.14F, 0.32F, 0.38F, 0.56F, 0.62F, 0.84F)
        ));

        // 8. Spear (Sachi's Spear; Skill 1: Rising Eagle 2-hit, Skill 2: Heartpiercer 3-hit)
        WeaponCapability spear = new WeaponCapability(
                "sao_spear", WeaponCapability.Category.SPEAR, WeaponCapability.Style.TWO_HAND,
                "agony/agony_idle", "agony/agony_walk", "agony/agony_run", "ef/skill/guard_spear",
                List.of(
                        AttackPhase.basic("agony/agony_auto_1", MultiOBBCollider.SPEAR, 1.05F, 1.0F, AttackPhase.StunType.SHORT, false, 0.06F, 0.20F),
                        AttackPhase.basic("agony/agony_auto_2", MultiOBBCollider.SPEAR, 1.05F, 1.05F, AttackPhase.StunType.SHORT, false, 0.06F, 0.24F),
                        AttackPhase.basic("agony/agony_auto_3", MultiOBBCollider.SPEAR, 1.05F, 1.15F, AttackPhase.StunType.SHORT, false, 0.10F, 0.26F),
                        AttackPhase.basic("agony/agony_auto_4", MultiOBBCollider.SPEAR, 1.05F, 1.30F, AttackPhase.StunType.LONG, false, 0.08F, 0.24F)
                ),
                AttackPhase.basic("agony/agony_clawstrike", MultiOBBCollider.SPEAR, 1.15F, 1.4F, AttackPhase.StunType.LONG, false, 0.16F, 0.32F),
                AttackPhase.basic("agony/agony_airslash", MultiOBBCollider.SPEAR, 1.1F, 1.25F, AttackPhase.StunType.SHORT, false, 0.18F, 0.30F),
                AttackPhase.skill("agony/agony_rising_eagle", MultiOBBCollider.SKILL_WIDE, 1.15F, 2.3F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.06F, 0.20F, 0.26F, 0.44F),
                AttackPhase.skill("ef/skill/heartpiercer", MultiOBBCollider.SPEAR, 1.2F, 2.5F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.20F, 0.32F, 0.36F, 0.50F, 0.54F, 0.68F)
        );
        REGISTRY.put(SaoClassWeapons.SAO_SPEAR, spear);

        // 10. Scythe (Fatal Scythe; Skill 1: Crimson Moon 2-hit, Skill 2: Eternal Night 2-hit)
        REGISTRY.put(SaoClassWeapons.SAO_SCYTHE, new WeaponCapability(
                "sao_scythe", WeaponCapability.Category.SPEAR, WeaponCapability.Style.TWO_HAND,
                "scythe/scythe_idle_combat", "scythe/scythe_walk_combat", "scythe/scythe_run_combat", "scythe/skill/scythe_block",
                List.of(
                        AttackPhase.basic("scythe/scythe_auto1", MultiOBBCollider.SCYTHE, 1.0F, 1.05F, AttackPhase.StunType.SHORT, false, 0.18F, 0.32F),
                        AttackPhase.basic("scythe/scythe_auto2", MultiOBBCollider.SCYTHE, 1.0F, 1.10F, AttackPhase.StunType.SHORT, false, 0.10F, 0.32F),
                        AttackPhase.basic("scythe/scythe_auto3", MultiOBBCollider.SCYTHE, 1.0F, 1.20F, AttackPhase.StunType.SHORT, false, 0.10F, 0.24F, 0.48F, 0.60F),
                        AttackPhase.basic("scythe/scythe_auto4", MultiOBBCollider.SCYTHE, 1.0F, 1.35F, AttackPhase.StunType.LONG, false, 0.08F, 0.34F)
                ),
                AttackPhase.basic("scythe/scythe_dash", MultiOBBCollider.SCYTHE, 1.1F, 1.35F, AttackPhase.StunType.LONG, false, 0.10F, 0.28F),
                AttackPhase.basic("scythe/scythe_airslash", MultiOBBCollider.SCYTHE, 1.1F, 1.25F, AttackPhase.StunType.SHORT, false, 0.12F, 0.34F),
                AttackPhase.skill("scythe/scythe_harvest", MultiOBBCollider.SKILL_WIDE, 1.15F, 2.4F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.12F, 0.26F, 0.28F, 0.42F),
                AttackPhase.skill("efx_scythe/scythe_skill_01_grab_behead", MultiOBBCollider.SKILL_WIDE, 1.15F, 2.6F, AttackPhase.StunType.KNOCKDOWN, false,
                        0.06F, 0.16F, 0.36F, 0.52F)
        ));

        // 11. One-Handed Dagger (Ebon Dagger — Eviscerate Skill 1 + Shortsword Skill 2)
        REGISTRY.put(SaoClassWeapons.SAO_ONE_HANDED_DAGGER, new WeaponCapability(
                "sao_dagger", WeaponCapability.Category.DAGGER, WeaponCapability.Style.ONE_HAND,
                "ef/living/idle", "ef/living/walk", "ef/living/run", "ef/skill/guard_sword",
                List.of(
                        AttackPhase.basic("efx/dagger_auto1", MultiOBBCollider.DAGGER, 1.00F, 0.85F, AttackPhase.StunType.SHORT, false, 0.06F, 0.24F),
                        AttackPhase.basic("efx/dagger_auto2", MultiOBBCollider.DAGGER, 1.00F, 0.90F, AttackPhase.StunType.SHORT, false, 0.06F, 0.24F),
                        AttackPhase.basic("efx/dagger_auto3", MultiOBBCollider.DAGGER, 1.00F, 0.95F, AttackPhase.StunType.SHORT, false, 0.12F, 0.24F, 0.26F, 0.40F),
                        AttackPhase.basic("efx/dagger_auto4", MultiOBBCollider.DAGGER, 1.00F, 1.05F, AttackPhase.StunType.SHORT, false, 0.08F, 0.38F),
                        AttackPhase.basic("efx/dagger_auto5", MultiOBBCollider.DAGGER, 1.00F, 1.15F, AttackPhase.StunType.LONG, false, 0.10F, 0.34F)
                ),
                AttackPhase.basic("efx/dagger_dash", MultiOBBCollider.DAGGER, 1.05F, 1.2F, AttackPhase.StunType.LONG, false, 0.10F, 0.34F),
                AttackPhase.basic("efx/dagger_airslash", MultiOBBCollider.DAGGER, 1.05F, 1.1F, AttackPhase.StunType.SHORT, false, 0.16F, 0.32F),
                AttackPhase.skill("ef/skill/eviscerate_first", MultiOBBCollider.DAGGER, 1.05F, 2.1F, AttackPhase.StunType.LONG, false, 0.10F, 0.36F),
                AttackPhase.skill("nf_shortsword/nf_shortsword_skill", MultiOBBCollider.DAGGER, 1.05F, 2.3F, AttackPhase.StunType.KNOCKDOWN, false, 0.10F, 0.28F, 0.32F, 0.55F)
        ));

        // 12. Dual Daggers (Twin Daggers — Blade Rush Skill 1 + Execute Skill 2)
        DUAL_DAGGERS_CAP = new WeaponCapability(
                "sao_dual_daggers", WeaponCapability.Category.DAGGER, WeaponCapability.Style.TWO_HAND,
                "ef/living/hold_dual", "ef/living/walk", "ef/living/run_dual", "ef/skill/guard_dualsword",
                List.of(
                        AttackPhase.basic("efx/dagger_dual_auto1", MultiOBBCollider.DAGGER, 1.00F, 0.85F, AttackPhase.StunType.SHORT, true, 0.06F, 0.20F, 0.24F, 0.36F),
                        AttackPhase.basic("efx/dagger_dual_auto2", MultiOBBCollider.DAGGER, 1.00F, 0.90F, AttackPhase.StunType.SHORT, true, 0.08F, 0.18F, 0.20F, 0.32F),
                        AttackPhase.basic("efx/dagger_dual_auto3", MultiOBBCollider.DAGGER, 1.00F, 0.95F, AttackPhase.StunType.SHORT, true, 0.14F, 0.28F),
                        AttackPhase.basic("efx/dagger_dual_auto4", MultiOBBCollider.DAGGER, 1.00F, 1.05F, AttackPhase.StunType.SHORT, true, 0.06F, 0.16F, 0.18F, 0.30F),
                        AttackPhase.basic("efx/dagger_dual_auto5", MultiOBBCollider.DAGGER, 1.00F, 1.20F, AttackPhase.StunType.LONG, true, 0.12F, 0.30F)
                ),
                AttackPhase.basic("efx/dagger_dual_dash", MultiOBBCollider.DAGGER, 1.05F, 1.25F, AttackPhase.StunType.LONG, true, 0.10F, 0.30F),
                AttackPhase.basic("efx/dagger_dual_airslash", MultiOBBCollider.DAGGER, 1.05F, 1.1F, AttackPhase.StunType.SHORT, true, 0.26F, 0.44F),
                AttackPhase.skill("ef/skill/blade_rush_combo1", MultiOBBCollider.DAGGER, 1.05F, 2.2F, AttackPhase.StunType.LONG, true,
                        0.08F, 0.24F, 0.30F, 0.48F),
                AttackPhase.skill("nf_skill/biped_execute", MultiOBBCollider.DAGGER, 1.05F, 2.6F, AttackPhase.StunType.KNOCKDOWN, true,
                        0.10F, 0.28F, 0.36F, 0.58F)
        );
    }

    public static WeaponCapability get(Item item) {
        return REGISTRY.get(item);
    }

    public static WeaponCapability get(net.minecraft.world.entity.player.Player player) {
        if (player == null) return null;
        return get(player.getMainHandItem().getItem(), player.getOffhandItem().getItem());
    }

    public static WeaponCapability get(Item main, Item off) {
        if (SaoClassWeapons.isOneHandedSword(main) && SaoClassWeapons.isOneHandedSword(off)) {
            return DUAL_SWORDS_CAP;
        }
        if (main == SaoClassWeapons.SAO_ONE_HANDED_DAGGER && off == SaoClassWeapons.SAO_ONE_HANDED_DAGGER) {
            return DUAL_DAGGERS_CAP;
        }
        return REGISTRY.get(main);
    }
}
