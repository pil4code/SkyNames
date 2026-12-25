package io.github.pil4code.skynames;

import io.github.pil4code.skynames.DisplaySurfaces.Surface;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Unsaved edits, shared by every page of the editor. Knows nothing about screens.
 * Reading never changes anything: a profile or group design exists only once it has been edited.
 */
final class EditorSession {
    private static final int UNDO_LIMIT = 100;
    private static final long TYPING_PAUSE = 800_000_000L;

    private PersonalStyle own = LevelColorsConfig.getPersonalStyle();
    private final Map<String, PersonalStyle> players = new LinkedHashMap<>(LevelColorsConfig.individualStyles());
    private final Map<String, ArrivalPreference> arrivals = new LinkedHashMap<>(LevelColorsConfig.arrivalPreferences());
    private final Map<String, List<String>> groups = new LinkedHashMap<>(LevelColorsConfig.library().groups());
    private final Map<String, PersonalStyle> designs = new LinkedHashMap<>(LevelColorsConfig.library().designs());
    private final List<String> recentColors = new ArrayList<>(LevelColorsConfig.library().colors());
    private final List<TextGradient> recentGradients = new ArrayList<>(LevelColorsConfig.library().gradients());
    private final Map<Subject, History> histories = new HashMap<>();
    private final Map<Slot, TextGradient> lastGradients = new HashMap<>();
    private final Map<Slot, String> lastColors = new HashMap<>();
    private final List<String> symbols = new ArrayList<>(LevelColorsConfig.library().symbols());
    private final List<Outfit> outfits = new ArrayList<>(LevelColorsConfig.outfits());
    private int wearing = LevelColorsConfig.wearing();
    private record Slot(Subject subject, Surface place, Part part) {}
    private Subject subject = Subject.ME;
    private Surface place;

    /** Whose look is open. A null name means the player's own profile. */
    record Subject(String name, boolean group) {
        static final Subject ME = new Subject(null, false);
    }

    private static final class History {
        final ArrayDeque<PersonalStyle> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
        String gesture;
        long edited;
    }

    // What is being edited

    void openMe() { open(Subject.ME); }
    void openPlayer(String key) { open(key == null ? Subject.ME : new Subject(key, false)); }
    void openGroup(String name) { open(new Subject(name, true)); }
    private void open(Subject next) {
        endGesture();
        subject = next;
        place = null;
    }

    boolean isMe() { return subject.name() == null; }
    boolean isGroup() { return subject.group(); }
    /** The open player's key, or null for the own profile and groups. */
    String player() { return isGroup() ? null : subject.name(); }
    String group() { return isGroup() ? subject.name() : null; }
    /** Null while one look is used everywhere. */
    Surface place() { return place; }
    void place(Surface next) { endGesture(); place = next; }

    /** The open profile, with its separate looks for Tab, chat and nametags. */
    PersonalStyle profile() {
        return isGroup() ? designs.getOrDefault(subject.name(), PersonalStyle.DEFAULT) : source(subject.name());
    }
    PersonalStyle style() { return profile().variant(place); }
    PersonalStyle source(String key) { return key == null ? own : players.getOrDefault(key, PersonalStyle.DEFAULT); }

    // Editing

    void look(Part part, Look look, String gesture) { style(style().withLook(part, look), gesture); }

    void style(PersonalStyle next, String gesture) {
        PersonalStyle profile = profile();
        if (place == null) {
            replace(next.withSurfaces(profile.surfaces()).variants(profile.variants()), gesture);
        } else if (!next.equals(style())) {
            var variants = new HashMap<>(profile.variants());
            variants.put(place, next.variants(Map.of()));
            replace(profile.variants(variants), gesture);
        }
    }

    void surfaces(DisplaySurfaces surfaces) { replace(profile().withSurfaces(surfaces), null); }
    boolean isSeparate(Surface surface) { return profile().variants().containsKey(surface); }
    void shareLook(Surface surface) {
        var variants = new HashMap<>(profile().variants());
        variants.remove(surface);
        replace(profile().variants(variants), null);
    }

    /** Edits in the same gesture, such as one drag or a burst of typing, are undone together. */
    private void replace(PersonalStyle next, String gesture) {
        PersonalStyle before = profile();
        if (next.equals(before)) return;
        for (Part part : Part.values()) {
            Look look = before.variant(place).look(part);
            var slot = new Slot(subject, place, part);
            if (look.gradient() != null) lastGradients.putIfAbsent(slot, look.gradient());
            else if (!look.color().isEmpty()) lastColors.putIfAbsent(slot, look.color());
        }
        History history = history();
        long now = System.nanoTime();
        boolean continued = gesture != null && gesture.equals(history.gesture)
                && (!gesture.equals("text") || now - history.edited < TYPING_PAUSE);
        if (!continued) {
            history.undo.push(before);
            if (history.undo.size() > UNDO_LIMIT) history.undo.removeLast();
        }
        history.redo.clear();
        history.gesture = gesture;
        history.edited = now;
        store(next);
        for (Part part : Part.values()) {
            Look look = style().look(part);
            var slot = new Slot(subject, place, part);
            if (look.gradient() != null) lastGradients.put(slot, look.gradient());
            else if (!look.color().isEmpty()) lastColors.put(slot, look.color());
        }
    }

    /** What this exact look used before, so switching between color kinds brings its own colors back. */
    TextGradient lastGradient(Part part, TextGradient fallback) { return lastGradients.getOrDefault(new Slot(subject, place, part), fallback); }
    String lastColor(Part part, String fallback) { return lastColors.getOrDefault(new Slot(subject, place, part), fallback); }

    private void store(PersonalStyle next) {
        if (isGroup()) designs.put(subject.name(), next);
        else if (isMe()) {
            own = next;
        }
        else players.put(subject.name(), next);
    }

    private History history() { return histories.computeIfAbsent(subject, ignored -> new History()); }
    void endGesture() { history().gesture = null; }
    boolean canUndo() { return !history().undo.isEmpty(); }
    boolean canRedo() { return !history().redo.isEmpty(); }
    boolean undo() { return step(history().undo, history().redo); }
    boolean redo() { return step(history().redo, history().undo); }
    private boolean step(ArrayDeque<PersonalStyle> from, ArrayDeque<PersonalStyle> to) {
        if (from.isEmpty()) return false;
        to.push(profile());
        store(from.pop());
        endGesture();
        return true;
    }

    // Players

    Map<String, PersonalStyle> players() { return java.util.Collections.unmodifiableMap(players); }
    void addPlayer(String key) { players.putIfAbsent(key, PersonalStyle.DEFAULT); }
    void removePlayer(String key) {
        players.remove(key);
        arrivals.remove(key);
        groups.replaceAll((name, members) -> members.stream().filter(member -> !member.equals(key)).toList());
        var removed = new Subject(key, false);
        histories.remove(removed);
        if (subject.equals(removed)) openMe();
    }
    ArrivalPreference arrival(String key) { return arrivals.getOrDefault(key, ArrivalPreference.DEFAULT); }
    void arrival(String key, ArrivalPreference value) {
        if (value.equals(ArrivalPreference.DEFAULT)) arrivals.remove(key);
        else {
            addPlayer(key);
            arrivals.put(key, value);
        }
    }

    // Groups

    java.util.Set<String> groups() { return java.util.Collections.unmodifiableSet(groups.keySet()); }
    List<String> members(String group) { return groups.getOrDefault(group, List.of()); }
    boolean addGroup(String name) {
        if (!DesignShare.validName(name) || groups.keySet().stream().anyMatch(name::equalsIgnoreCase)) return false;
        groups.put(name, List.of());
        return true;
    }
    /** Keeps its place in the list, because the first group wins. */
    boolean renameGroup(String old, String name) {
        if (!groups.containsKey(old) || !DesignShare.validName(name)
                || groups.keySet().stream().anyMatch(group -> !group.equals(old) && group.equalsIgnoreCase(name))) return false;
        if (name.equals(old)) return true;
        var renamed = new LinkedHashMap<String, List<String>>();
        groups.forEach((group, members) -> renamed.put(group.equals(old) ? name : group, members));
        groups.clear();
        groups.putAll(renamed);
        var design = designs.remove(old);
        if (design != null) designs.put(name, design);
        var history = histories.remove(new Subject(old, true));
        if (history != null) histories.put(new Subject(name, true), history);
        if (subject.equals(new Subject(old, true))) subject = new Subject(name, true);
        return true;
    }
    void removeGroup(String name) {
        groups.remove(name);
        clearDesign(name);
        if (subject.equals(new Subject(name, true))) openMe();
    }
    void toggleMember(String group, String key) {
        var members = new ArrayList<>(members(group));
        if (!members.remove(key)) members.add(key);
        groups.put(group, List.copyOf(members));
    }
    boolean hasDesign(String group) { return designs.containsKey(group); }
    PersonalStyle design(String group) { return designs.getOrDefault(group, PersonalStyle.DEFAULT); }
    void clearDesign(String group) {
        designs.remove(group);
        histories.remove(new Subject(group, true));
    }

    /** The group whose look this player wears, or null. The first group in the list wins. */
    String linkedGroup(String key) {
        if (key == null) return null;
        for (var entry : groups.entrySet()) {
            if (designs.containsKey(entry.getKey()) && entry.getValue().contains(key)) return entry.getKey();
        }
        return null;
    }
    /** What will be shown in game after saving. */
    PersonalStyle displayed(String key) {
        String group = linkedGroup(key);
        return group == null ? source(key) : designs.get(group).forMember(source(key));
    }
    PersonalStyle displayed() { return player() == null ? profile() : displayed(player()); }

    // Outfits

    List<Outfit> outfits() { return java.util.Collections.unmodifiableList(outfits); }
    int wearing() { return wearing; }
    /** Whether the look has been edited since the worn outfit was saved. Outfits only change through updateOutfit. */
    boolean outfitEdited() { return wearing >= 0 && !outfits.get(wearing).look().equals(own); }
    void updateOutfit() { outfits.set(wearing, new Outfit(outfits.get(wearing).name(), own)); }
    /** Saves the current look as a new outfit and wears it. */
    boolean addOutfit(String name) {
        if (!DesignShare.validName(name) || outfits.size() >= Outfit.LIMIT || outfitNamed(name, -1)) return false;
        outfits.add(new Outfit(name, own));
        wearing = outfits.size() - 1;
        return true;
    }
    boolean outfitNamed(String name, int except) {
        for (int i = 0; i < outfits.size(); i++) if (i != except && outfits.get(i).name().equalsIgnoreCase(name)) return true;
        return false;
    }
    boolean renameOutfit(int index, String name) {
        if (!DesignShare.validName(name) || outfitNamed(name, index)) return false;
        outfits.set(index, new Outfit(name, outfits.get(index).look()));
        return true;
    }
    /** Keeps the look that was on, even past the limit, because losing it would be worse. */
    void wear(int index) {
        if (!own.equals(PersonalStyle.DEFAULT)
                && outfits.stream().noneMatch(outfit -> outfit.look().equals(own))) {
            outfits.add(new Outfit(LevelColorsConfig.freeName(outfits, "My look"), own));
        }
        wearing = index;
        own = outfits.get(index).look();
        histories.remove(Subject.ME);
    }
    /** The look stays on after its outfit is deleted. */
    void removeOutfit(int index) {
        outfits.remove(index);
        wearing = wearing == index ? -1 : wearing > index ? wearing - 1 : wearing;
    }

    // Recently used

    List<String> symbols() { return symbols; }
    void toggleSymbol(String symbol) {
        if (!symbols.remove(symbol) && symbols.size() < 29) symbols.add(symbol);
    }

    List<String> recentColors() { return recentColors; }
    List<TextGradient> recentGradients() { return recentGradients; }
    void remember(String hex) { remember(recentColors, hex, 10); }
    void remember(TextGradient gradient) { remember(recentGradients, gradient, 5); }
    private static <T> void remember(List<T> items, T item, int limit) {
        items.remove(item);
        items.addFirst(item);
        if (items.size() > limit) items.removeLast();
    }

    // Saving

    boolean dirty() {
        var library = LevelColorsConfig.library();
        return !own.equals(LevelColorsConfig.getPersonalStyle()) || !players.equals(LevelColorsConfig.individualStyles())
                || !arrivals.equals(LevelColorsConfig.arrivalPreferences())
                || !groups.equals(library.groups()) || !designs.equals(library.designs()) || !symbols.equals(library.symbols())
                || !outfits.equals(LevelColorsConfig.outfits()) || wearing != LevelColorsConfig.wearing();
    }
    boolean save() {
        return LevelColorsConfig.saveProfiles(own, players, arrivals,
                new StyleLibrary(recentColors, recentGradients, groups, designs, symbols), outfits, wearing);
    }
}
