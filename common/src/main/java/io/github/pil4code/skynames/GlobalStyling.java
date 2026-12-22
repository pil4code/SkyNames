package io.github.pil4code.skynames;

record GlobalStyling(boolean paused, DisplaySurfaces surfaces, ChromaScope chroma) {
    static final GlobalStyling DEFAULT = new GlobalStyling(false, DisplaySurfaces.ALL, ChromaScope.EVERYONE);

    GlobalStyling {
        surfaces = surfaces == null ? DisplaySurfaces.ALL : surfaces;
        chroma = chroma == null ? ChromaScope.EVERYONE : chroma;
    }

    boolean allows(DisplaySurfaces.Surface surface) {
        return !paused && surfaces.allows(surface);
    }

    enum ChromaScope {
        EVERYONE("Everyone"), SAVED("Me + saved players"), SELF("Me only"), NONE("Nobody");

        final String label;

        ChromaScope(String label) {
            this.label = label;
        }

        ChromaScope next() {
            return switch (this) {
                case EVERYONE -> SAVED;
                case SAVED -> SELF;
                case SELF -> NONE;
                case NONE -> EVERYONE;
            };
        }

        boolean animates(boolean own, boolean saved) {
            return switch (this) {
                case EVERYONE -> true;
                case SAVED -> own || saved;
                case SELF -> own;
                case NONE -> false;
            };
        }
    }
}
