package com.yourname.levelcolors;

record DesignPreset(Scope scope, PersonalStyle design) {
    enum Scope { IGN, LEVEL, BOTH }

    DesignPreset {
        if (scope != null && design != null) {
            PersonalStyle name = scope == Scope.LEVEL ? PersonalStyle.DEFAULT : design;
            LevelAppearance level = scope == Scope.IGN ? LevelAppearance.DEFAULT : design.levelAppearance();
            design = combine(name, level, DisplaySurfaces.ALL);
        }
    }

    PersonalStyle applyTo(PersonalStyle current) {
        PersonalStyle name = scope == Scope.LEVEL ? current : design;
        LevelAppearance level = scope == Scope.IGN ? current.levelAppearance() : design.levelAppearance();
        return combine(name, level, current.surfaces());
    }

    private static PersonalStyle combine(PersonalStyle name, LevelAppearance level, DisplaySurfaces surfaces) {
        return new PersonalStyle(name.alias(), name.color(), name.chroma(), name.bold(), name.italic(),
                name.underline(), name.strikethrough(), level, name.nameGradient(), name.nameCharacters(), surfaces);
    }
}
