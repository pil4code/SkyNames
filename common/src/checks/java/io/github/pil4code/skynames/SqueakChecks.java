package io.github.pil4code.skynames;

import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Searches Squeak.exe tracks for a way through, without double jumps or power-ups. */
public final class SqueakChecks {
    private record Place(int lift, int speed, boolean duck, boolean held) {}

    static void run(int tracks, double seconds) {
        for (int track = 1; track <= tracks; track++) {
            var games = new ArrayList<SqueakGame>();
            games.add(new SqueakGame(track * 7919L));
            for (double time = 0; time < seconds; time += 1 / 12.0) {
                var next = new LinkedHashMap<Place, SqueakGame>();
                for (var game : games) {
                    for (int move = 0; move < 4; move++) {
                        var copy = game.copy();
                        if (move == 2 && copy.lift > 0 || move == 3 && !copy.held) continue;
                        copy.duck = move == 1;
                        if (move < 3) copy.release();
                        if (move == 2) copy.press();
                        copy.advance(1 / 12.0);
                        copy.events.clear();
                        copy.items.removeIf(item -> item.kind.prize());
                        if (!copy.lost) next.putIfAbsent(new Place((int) copy.lift / 4, (int) copy.velocity / 60, copy.duck, copy.held), copy);
                    }
                }
                if (next.isEmpty()) throw new AssertionError("Track " + track + " can't be passed at " + games.getFirst().distance);
                games = new ArrayList<>(next.values());
            }
        }
        // The same half second has to go equally far at any frame rate.
        for (int rate : new int[]{20, 60, 144, 500}) {
            var game = new SqueakGame(5);
            for (int frame = 0; frame < rate / 2; frame++) game.advance(1.0 / rate);
            if (Math.abs(game.distance - 77.8) > 0.3) throw new AssertionError(rate + " fps went " + game.distance);
        }
    }

    public static void main(String[] args) {
        run(150, 90);
        System.out.println("Every track can be passed");
    }
}
