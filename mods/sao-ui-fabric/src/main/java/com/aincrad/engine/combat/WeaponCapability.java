package com.aincrad.engine.combat;

import java.util.List;

public final class WeaponCapability {
    public enum Category {
        SWORD, UCHIGATANA, SPEAR, GREATSWORD, DAGGER, AXE
    }

    public enum Style {
        ONE_HAND, TWO_HAND
    }

    public final String id;
    public final Category category;
    public final Style style;
    public final String idleAnim;
    public final String walkAnim;
    public final String runAnim;
    public final String blockAnim;
    public final List<AttackPhase> combo;
    public final AttackPhase dashAttack;
    public final AttackPhase airSlash;
    public final AttackPhase innateSkill;
    public final AttackPhase altInnateSkill;

    public WeaponCapability(
            String id,
            Category category,
            Style style,
            String idleAnim,
            String walkAnim,
            String runAnim,
            String blockAnim,
            List<AttackPhase> combo,
            AttackPhase dashAttack,
            AttackPhase airSlash,
            AttackPhase innateSkill
    ) {
        this(id, category, style, idleAnim, walkAnim, runAnim, blockAnim, combo, dashAttack, airSlash, innateSkill, null);
    }

    public WeaponCapability(
            String id,
            Category category,
            Style style,
            String idleAnim,
            String walkAnim,
            String runAnim,
            String blockAnim,
            List<AttackPhase> combo,
            AttackPhase dashAttack,
            AttackPhase airSlash,
            AttackPhase innateSkill,
            AttackPhase altInnateSkill
    ) {
        this.id = id;
        this.category = category;
        this.style = style;
        this.idleAnim = idleAnim;
        this.walkAnim = walkAnim;
        this.runAnim = runAnim;
        this.blockAnim = blockAnim;
        this.combo = combo;
        this.dashAttack = dashAttack;
        this.airSlash = airSlash;
        this.innateSkill = innateSkill;
        this.altInnateSkill = altInnateSkill;
    }

    public AttackPhase getInnate(boolean alt) {
        return (alt && altInnateSkill != null) ? altInnateSkill : innateSkill;
    }
}
