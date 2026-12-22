package io.github.pil4code.skynames;

record DesignPreset(Scope scope, PersonalStyle design) {
    enum Scope { IGN, LEVEL, BOTH }

    DesignPreset {
        if (scope != null && design != null) design = applyTo(scope, design, PersonalStyle.DEFAULT);
    }

    PersonalStyle applyTo(PersonalStyle current) { return applyTo(scope, design, current); }

    /** Ranks belong to the name, brackets to the level. Presets that don't style those, like all older ones, leave them alone. */
    private static PersonalStyle applyTo(Scope scope, PersonalStyle design, PersonalStyle current) {
        PersonalStyle result = current.variants(java.util.Map.of());
        Extras chosen = design.extras(), extras = result.extras();
        if (scope != Scope.LEVEL) {
            result = result.withLook(Part.NAME, design.look(Part.NAME));
            if (chosen.hideRank() || !chosen.rank().plain()) extras = new Extras(chosen.rank(), chosen.hideRank(), extras.brackets());
        }
        if (scope != Scope.IGN) {
            result = result.withLevelOf(design);
            if (!chosen.brackets().plain()) extras = new Extras(extras.rank(), extras.hideRank(), chosen.brackets());
        }
        return result.withExtras(extras);
    }
}
