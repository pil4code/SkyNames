package com.yourname.levelcolors;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

final class DesignShare {
    static final int NAME_LIMIT = 24;
    private static final int MAX_CODE_LENGTH = 16000;
    private static final String TYPE = "skynames-design";
    private static final Gson GSON = new Gson();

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
            if (!validText(style.alias(), 32) || !validText(style.levelAppearance().replacement(), 24)
                    || !style.hasValidColor() || !style.levelAppearance().hasValidColor()) {
                return null;
            }
            return code;
        } catch (JsonParseException | IllegalArgumentException exception) {
            return null;
        }
    }

    static boolean validName(String name) {
        return name != null && !name.isBlank() && validText(name, NAME_LIMIT);
    }

    private static boolean validText(String text, int limit) {
        return text.length() <= limit && text.codePoints().noneMatch(ch -> ch == '§' || Character.isISOControl(ch));
    }
}
