package io.github.pil4code.skynames;

/** Parts of a style that came after names and levels: the rank tag and the color of the level's brackets. */
record Extras(Look rank, boolean hideRank, Look brackets) {
    static final Extras NONE = new Extras(null, false, null);

    /** Leaves the plain value out of the file, because every saved look has one. */
    static final com.google.gson.TypeAdapterFactory COMPACT = new com.google.gson.TypeAdapterFactory() {
        @Override public <T> com.google.gson.TypeAdapter<T> create(com.google.gson.Gson gson, com.google.gson.reflect.TypeToken<T> type) {
            if (type.getRawType() != Extras.class) return null;
            var normal = gson.getDelegateAdapter(this, type);
            return new com.google.gson.TypeAdapter<T>() {
                @Override public void write(com.google.gson.stream.JsonWriter out, T value) throws java.io.IOException {
                    normal.write(out, NONE.equals(value) ? null : value);
                }
                @Override public T read(com.google.gson.stream.JsonReader in) throws java.io.IOException { return normal.read(in); }
            };
        }
    };

    Extras {
        rank = rank == null ? Look.PLAIN : rank;
        brackets = brackets == null ? Look.PLAIN : brackets;
    }
}
