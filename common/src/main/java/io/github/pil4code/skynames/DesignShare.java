package io.github.pil4code.skynames;

import com.google.gson.Gson;

final class DesignShare {
    static final int NAME_LIMIT = 24;
    private static final int MAX_CODE_LENGTH = 100_000;
    private static final String TYPE = "skynames-design";
    private static final Gson GSON = new com.google.gson.GsonBuilder().registerTypeAdapterFactory(Extras.COMPACT).create();

    private DesignShare() {}

    record Code(String type, int version, String name, DesignPreset preset) {}

    static String exportCode(String name, DesignPreset preset) {
        return GSON.toJson(new Code(TYPE, 1, name, preset));
    }

    static Code importCode(String text) {
        if (text == null || text.length() > MAX_CODE_LENGTH) {
            return null;
        }
        try {
            Code code = GSON.fromJson(text, Code.class);
            if (code == null || !TYPE.equals(code.type()) || code.version() != 1 || !validName(code.name())
                    || code.preset() == null || code.preset().scope() == null || code.preset().design() == null) {
                return null;
            }
            PersonalStyle style = code.preset().design();
            if (!valid(style) || !style.variants().values().stream().allMatch(DesignShare::valid)) return null;
            return code;
        } catch (RuntimeException exception) {
            // Gson wraps anything a record rejects, and clipboard text can hold anything.
            return null;
        }
    }

    private static boolean valid(PersonalStyle style) {
        return validText(style.alias(), 32) && validText(style.levelAppearance().replacement(), 24)
                && validText(style.extras().rank().text(), 24) && validText(style.extras().brackets().text(), 24)
                && style.hasValidColor() && style.levelAppearance().hasValidColor();
    }

    static boolean validName(String name) {
        return name != null && !name.isBlank() && validText(name, NAME_LIMIT);
    }

    private static boolean validText(String text, int limit) {
        return text.length() <= limit && text.codePoints().noneMatch(ch -> ch == '§' || Character.isISOControl(ch) || ch >= 0xD800 && ch <= 0xDFFF);
    }
}
