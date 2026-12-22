package io.github.pil4code.skynames;

enum EditorTheme {
    DARK("Dark", 0xFF111B25, 0xFF192A36, 0xFF101D29, 0xFF9DEBCF, 0xFFF1F8FE, 0xFFABC1CE,
            0xFF263B4D, 0xFF375166, 0xFFBFF8E4, 0xFF142D29, 0xFFFF8A9B),
    LIGHT("Light", 0xFFB1BAC3, 0xFFDCE1E6, 0xFFC2CCD5, 0xFF8BCDB9, 0xFF122635, 0xFF314A5A,
            0xFFC0CCD6, 0xFFA6B8C6, 0xFFA0DBCA, 0xFF102C27, 0xFF8C192E),
    HIGH_CONTRAST("High Contrast", 0xFF080808, 0xFF171717, 0xFF222222, 0xFFFFDC58, 0xFFFFFFFF, 0xFFE3E3E3,
            0xFF373737, 0xFF555555, 0xFFFFE98D, 0xFF171000, 0xFFFFA2A8);

    final String label;
    final int shell, panel, input, accent, text, muted, button, hover, selectedHover, selectedText, error;

    EditorTheme(String label, int shell, int panel, int input, int accent, int text, int muted,
                int button, int hover, int selectedHover, int selectedText, int error) {
        this.label = label;
        this.shell = shell;
        this.panel = panel;
        this.input = input;
        this.accent = accent;
        this.text = text;
        this.muted = muted;
        this.button = button;
        this.hover = hover;
        this.selectedHover = selectedHover;
        this.selectedText = selectedText;
        this.error = error;
    }

    static int gap() { return LevelColorsConfig.compactEditor() ? 3 : 5; }
    static int padding() { return gap() * 2; }

    EditorTheme next() {
        return switch (this) {
            case DARK -> LIGHT;
            case LIGHT -> HIGH_CONTRAST;
            case HIGH_CONTRAST -> DARK;
        };
    }
}
