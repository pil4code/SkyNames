package io.github.pil4code.skynames;

/** The pieces of a label that can each have their own look. */
enum Part {
    NAME("{name}"), LEVEL("{level}"), RANK("{rank}"), BRACKETS("");

    /** Typed into a look's text to stand for the real value. */
    final String token;
    Part(String token) { this.token = token; }
}
