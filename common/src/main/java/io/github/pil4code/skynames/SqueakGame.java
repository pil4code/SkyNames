package io.github.pil4code.skynames;

import java.util.ArrayList;
import java.util.List;

/** The rules of Squeak.exe, without any drawing. Lengths are field pixels, times are seconds. */
final class SqueakGame {
    static final int FIELD = 400, RAT_X = 62;
    static final double STAND = 13, DUCK = 7;
    private static final double HIT_LEFT = RAT_X + 5, HIT_RIGHT = RAT_X + 19;
    private static final double JUMP = 330, SECOND_JUMP = 295, STEP = 1 / 240.0;
    static final int ZONE_LENGTH = 2800;

    enum Kind { WALL, TALL, WIDE, SCANNER, POPUP, BUG, HAIR_LOW, HAIR_HIGH, CHEESE, GOLD, SHIELD, MAGNET, SLOW, SUDO;
        boolean prize() { return ordinal() >= CHEESE.ordinal(); }
    }
    enum What { JUMP, SECOND_JUMP, LAND, CHEESE, GOLD, COMBO, POWER, SHIELD_LOST, SMASH, CLOSE, CAT_ARRIVES, CAT_WARNS, CAT_THROWS, CAT_SLEEPS, ZONE, LOST }
    record Event(What what, double x, double y, int value) {}

    static final class Item {
        final Kind kind;
        final double width, height;
        double x, low, clearance = 99;
        boolean passed;

        Item(Kind kind, double x, double low, double width, double height) {
            this.kind = kind;
            this.x = x;
            this.low = low;
            this.width = width;
            this.height = height;
        }
        Item copy() {
            var item = new Item(kind, x, low, width, height);
            item.clearance = clearance;
            item.passed = passed;
            return item;
        }
        /** How fast it comes closer by itself. */
        double speed() { return kind == Kind.HAIR_LOW || kind == Kind.HAIR_HIGH ? 60 : 0; }
        double high() { return low + height; }
    }

    final List<Item> items = new ArrayList<>();
    /** What happened since the last frame, for sounds and sparks. */
    final List<Event> events = new ArrayList<>();
    double distance, lift, velocity, time;
    double shieldless, magnet, slow, sudo;
    boolean lost, duck, held, shield;
    int cheese, streak;
    private int points, jumps, shots;
    private double streakTime, jumpWish, nextSpawn = FIELD + 60, nextPower = 9, nextCat = 3600, catClock;
    /** The cat's next throw, or null. */
    Kind warning;
    boolean cat;
    private long seed;

    SqueakGame(long seed) { this.seed = seed == 0 ? 1 : seed; }

    SqueakGame copy() {
        var game = new SqueakGame(seed);
        items.forEach(item -> game.items.add(item.copy()));
        game.distance = distance; game.lift = lift; game.velocity = velocity; game.time = time;
        game.shieldless = shieldless; game.magnet = magnet; game.slow = slow; game.sudo = sudo;
        game.lost = lost; game.duck = duck; game.held = held; game.shield = shield;
        game.cheese = cheese; game.streak = streak; game.points = points; game.jumps = jumps; game.shots = shots;
        game.streakTime = streakTime; game.jumpWish = jumpWish; game.nextSpawn = nextSpawn; game.nextPower = nextPower;
        game.nextCat = nextCat; game.catClock = catClock; game.warning = warning; game.cat = cat;
        return game;
    }

    int score() { return (int) (distance / 7) + points; }
    int zone() { return (int) (distance / ZONE_LENGTH); }
    int multiplier() { return 1 + Math.min(4, streak / 6); }
    double streakLeft() { return Math.clamp(streakTime / 5, 0, 1); }
    double speed() { return (155 + 155 * (1 - Math.exp(-distance / 11000))) * (sudo > 0 ? 1.3 : 1); }

    void press() {
        if (lost) return;
        held = true;
        if (lift > 0 && jumps == 1) {
            jumps = 2;
            velocity = SECOND_JUMP;
            event(What.SECOND_JUMP, RAT_X + 10, lift, 0);
        } else {
            // Pressed a moment too early: jump as soon as the rat lands.
            jumpWish = 0.12;
        }
    }
    void release() { held = false; }

    /** Moves everything on by the real time since the last frame, however long that was. */
    void advance(double seconds) {
        int steps = (int) Math.ceil(seconds / STEP);
        for (int step = 0; step < steps && !lost; step++) step(seconds / steps);
    }

    private void step(double real) {
        double dt = slow > 0 ? real * 0.6 : real;
        time += real;
        slow = Math.max(0, slow - real);
        magnet = Math.max(0, magnet - real);
        if (sudo > 0) {
            sudo = Math.max(0, sudo - real);
            // Nobody should lose because a power-up ran out right in front of a wall.
            if (sudo == 0) shieldless = Math.max(shieldless, 1);
        }
        shieldless = Math.max(0, shieldless - real);
        if (streakTime > 0 && (streakTime -= real) <= 0) streak = 0;

        int zone = zone();
        double speed = speed();
        distance += speed * dt;
        if (zone() != zone) event(What.ZONE, FIELD / 2.0, 90, zone());
        moveRat(dt);
        if (cat) catTurn(dt, speed);
        else if (distance >= nextCat) {
            cat = true;
            shots = 5 + Math.min(5, zone() / 2);
            catClock = FIELD / speed + 0.4;
            event(What.CAT_ARRIVES, FIELD - 40, 60, 0);
        } else {
            while (nextSpawn < distance + FIELD + 60) spawn(speed);
        }
        touch(dt);
    }

    private void moveRat(double dt) {
        jumpWish -= dt;
        if (lift == 0 && jumpWish > 0) {
            jumpWish = 0;
            jumps = 1;
            velocity = JUMP;
            event(What.JUMP, RAT_X + 8, 0, 0);
        }
        if (lift == 0 && velocity <= 0) return;
        double pull = duck ? 3600 : velocity > 0 && held ? 1150 : 2000;
        velocity -= pull * dt;
        lift += velocity * dt;
        if (lift <= 0) {
            event(What.LAND, RAT_X + 10, 0, (int) -velocity);
            lift = velocity = 0;
            jumps = 0;
        }
    }

    private void catTurn(double dt, double speed) {
        catClock -= dt;
        if (warning == null && shots > 0 && catClock < 0.7 && catClock > 0) {
            warning = random(2) == 0 ? Kind.HAIR_LOW : Kind.HAIR_HIGH;
            event(What.CAT_WARNS, FIELD - 30, 30, 0);
        }
        if (catClock > 0) return;
        if (warning != null) {
            items.add(new Item(warning, distance + FIELD - 34, warning == Kind.HAIR_LOW ? 0 : 10, 13, 13));
            event(What.CAT_THROWS, FIELD - 34, 14, 0);
            warning = null;
            shots--;
            catClock = shots == 0 ? FIELD / speed : 0.95 + random(4) * 0.12;
        } else {
            cat = false;
            points += 250;
            nextCat = distance + 6500;
            nextSpawn = distance + FIELD + 60;
            event(What.CAT_SLEEPS, FIELD - 40, 60, 250);
        }
    }

    private void touch(double dt) {
        double body = duck && lift == 0 ? DUCK : STAND;
        for (var iterator = items.iterator(); iterator.hasNext();) {
            Item item = iterator.next();
            item.x -= item.speed() * dt;
            double left = item.x - distance;
            if (magnet > 0 && (item.kind == Kind.CHEESE || item.kind == Kind.GOLD) && left < RAT_X + 130 && left > RAT_X - 40) {
                item.x += (RAT_X + 6 - left) * Math.min(1, 9 * dt);
                item.low += (lift + 3 - item.low) * Math.min(1, 9 * dt);
                left = item.x - distance;
            }
            if (left + item.width < -30) {
                iterator.remove();
                continue;
            }
            if (left + item.width <= HIT_LEFT) {
                if (!item.passed && !item.kind.prize() && item.clearance < 5) {
                    points += 15;
                    event(What.CLOSE, RAT_X + 10, lift + 22, 15);
                }
                item.passed = true;
                continue;
            }
            // Once forgiven, an obstacle stays harmless until it is behind the rat.
            if (left >= HIT_RIGHT || item.passed) continue;
            // Prizes are easier to reach than obstacles are to hit.
            double reach = item.kind.prize() ? 4 : 0;
            if (lift < item.high() + reach && lift + body > item.low - reach) {
                if (item.kind.prize()) {
                    iterator.remove();
                    collect(item, left);
                } else if (sudo > 0) {
                    iterator.remove();
                    points += 40;
                    event(What.SMASH, left + item.width / 2, item.low + item.height / 2, 40);
                } else if (shieldless > 0) {
                    item.passed = true;
                } else if (shield) {
                    shield = false;
                    shieldless = 1.3;
                    iterator.remove();
                    event(What.SHIELD_LOST, left + item.width / 2, item.low + item.height / 2, 0);
                } else {
                    lost = true;
                    event(What.LOST, RAT_X + 12, lift + 7, 0);
                    return;
                }
            } else if (item.low == 0 && lift > 0) {
                item.clearance = Math.min(item.clearance, lift - item.high());
            }
        }
    }

    private void collect(Item item, double x) {
        double y = item.low + 5;
        switch (item.kind) {
            case CHEESE, GOLD -> {
                int before = multiplier();
                cheese++;
                streak++;
                streakTime = 5;
                int worth = (item.kind == Kind.GOLD ? 100 : 10) * multiplier();
                points += worth;
                event(item.kind == Kind.GOLD ? What.GOLD : What.CHEESE, x + 5, y, worth);
                if (multiplier() > before) event(What.COMBO, RAT_X + 10, lift + 26, multiplier());
            }
            case SHIELD -> shield = true;
            case MAGNET -> magnet = 9;
            case SLOW -> slow = 5;
            case SUDO -> sudo = 5;
            default -> {}
        }
        if (item.kind.ordinal() >= Kind.SHIELD.ordinal()) event(What.POWER, x + 6, y, item.kind.ordinal());
    }

    // The track ahead

    private void spawn(double speed) {
        double hard = Math.clamp(distance / 9000, 0, 1);
        double at = nextSpawn;
        if (time > nextPower) {
            nextPower = time + 13 + random(8);
            items.add(new Item(Kind.values()[Kind.SHIELD.ordinal() + random(4)], at - speed * 0.45, 18 + random(3) * 8, 14, 14));
        }
        // Easy ones first. Tall and wide walls need better timing at low speed.
        boolean early = distance < 2600;
        int choice = distance < 600 ? random(2) : distance < 1600 ? new int[]{0, 1, 4}[random(3)] : early ? random(5) : random(10);
        double end = at;
        switch (choice) {
            case 0 -> wall(at);
            case 1 -> scanner(at);
            case 2 -> {
                items.add(new Item(Kind.TALL, at, 0, 12, early ? 25 : 30));
                if (random(2) == 0) items.add(new Item(Kind.GOLD, at + 1, 66, 11, 11));
            }
            case 3 -> {
                items.add(new Item(Kind.WIDE, at, 0, early ? 22 : 34, 14));
                arc(at + (early ? 11 : 17), speed);
                end += 22;
            }
            case 4 -> {
                items.add(new Item(Kind.POPUP, at, 22, 44, 26));
                line(at + 2, 3);
                end += 32;
            }
            case 5 -> {
                wall(at);
                wall(end = at + speed * 0.74);
            }
            case 6 -> {
                scanner(at);
                wall(end = at + speed * 0.62);
            }
            case 7 -> {
                wall(at);
                scanner(end = at + speed * 0.74);
            }
            case 8 -> {
                items.add(new Item(Kind.BUG, at, 0, 15, 9));
                items.add(new Item(Kind.BUG, at + 20, 0, 15, 9));
                arc(at + 17, speed);
                end += 22;
            }
            default -> {
                items.add(new Item(Kind.POPUP, at, 22, 44, 26));
                scanner(end = at + 44 + speed * 0.4);
            }
        }
        double rest = speed * (1.3 - 0.42 * hard + random(100) / 100.0 * 0.45);
        if (random(3) != 0) line(end + rest * 0.5 - 22, 4);
        nextSpawn = end + rest;
    }

    private void wall(double at) {
        items.add(new Item(Kind.WALL, at, 0, 12, 14 + random(6)));
        if (random(2) == 0) arc(at + 6, speed());
    }
    private void scanner(double at) { items.add(new Item(Kind.SCANNER, at, 10, 16, 62)); }
    private void line(double at, int count) {
        for (int index = 0; index < count; index++) items.add(new Item(Kind.CHEESE, at + index * 15, 2, 10, 10));
    }
    /** Cheese along the path of a well-timed jump. */
    private void arc(double middle, double speed) {
        double half = speed * 0.2;
        for (int index = -2; index <= 2; index++) {
            items.add(new Item(Kind.CHEESE, middle - 5 + half * index / 2, 42 - 5.5 * index * index, 10, 10));
        }
    }

    private void event(What what, double x, double y, int value) { events.add(new Event(what, x, y, value)); }
    private int random(int bound) {
        seed ^= seed << 13;
        seed ^= seed >>> 7;
        seed ^= seed << 17;
        return (int) Math.floorMod(seed >>> 16, (long) bound);
    }
}
