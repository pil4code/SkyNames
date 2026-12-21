package com.yourname.levelcolors;

record DesignPreset(Scope scope, PersonalStyle design) {
    enum Scope { IGN, LEVEL, BOTH }

    DesignPreset {
        if (scope != null && design != null) {
            PersonalStyle name = scope == Scope.LEVEL ? PersonalStyle.DEFAULT : design;
            LevelAppearance level = scope == Scope.IGN ? LevelAppearance.DEFAULT : design.levelAppearance();
            design = combine(name, level, DisplaySurfaces.ALL, scope == Scope.IGN ? Lettering.NONE : design.levelLook());
        }
    }

    PersonalStyle applyTo(PersonalStyle current) {
        PersonalStyle name = scope == Scope.LEVEL ? current : design;
        LevelAppearance level = scope == Scope.IGN ? current.levelAppearance() : design.levelAppearance();
        return combine(name, level, current.surfaces(), scope == Scope.IGN ? current.levelLook() : design.levelLook());
    }

    private static PersonalStyle combine(PersonalStyle name, LevelAppearance level, DisplaySurfaces surfaces, Lettering look) {
        return new PersonalStyle(name.alias(), name.color(), name.chroma(), name.bold(), name.italic(),
                name.underline(), name.strikethrough(), level, name.nameGradient(), name.nameCharacters(), surfaces,name.ignLook(),look,java.util.Map.of());
    }
}
