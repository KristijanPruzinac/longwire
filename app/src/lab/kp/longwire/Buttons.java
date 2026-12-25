package lab.kp.longwire;

import java.util.*;
import java.util.function.BooleanSupplier;

/**
 * Turns squeezes into wishes. Nothing of Android in here, so test/ButtonsTest.java can try it on a computer.
 * Twice quickly: "toggle". Twice, and the second one held: "talk", then "done" when let go.
 * Three times quickly: "toggle" at once and then "picture", which undoes the toggle. So nothing ever waits.
 * The second squeeze always gives "prepare" first: it may become talking, so the microphone starts already.
 * Only the grips: the trigger is the headset's mouse click and could press an approval.
 */
class Buttons {
    static final double TWICE = 0.75,    // seconds from the first squeeze to the second
                        IN_GAME = 0.4,   // the same in a game, and only with the same hand, so that grabbing things does not start it
                        THIRD = 0.25,    // from letting the second go to the third
                        HOLD = 0.35;     // held longer than this: talk
    private static final double NEVER = -9;
    private final BooleanSupplier room;
    private final Set<String> down = new HashSet<>();
    private String key;                                          // which hand
    private double first = NEVER, second = NEVER, ended = NEVER; // when the first and second came, and when the second was let go
    private boolean talking;

    /** room says whether no game is running. */
    Buttons(BooleanSupplier room) { this.room = room; }

    /** One press or release, "grip L", "grip R", "trigger L" or "trigger R". Returns a wish or null. */
    String event(String k, boolean pressed, double now) {
        if (pressed) down.add(k); else down.remove(k);
        if (talking || second != NEVER) {
            if (!k.equals(key) || pressed) return null;          // the other hand may do what it wants
            if (talking) { talking = false; return "done"; }
            second = NEVER; ended = now;
            return "toggle";
        }
        boolean grip = k.startsWith("grip");
        if (ended != NEVER && grip && pressed) {
            boolean third = now - ended <= THIRD && (k.equals(key) || room.getAsBoolean());
            ended = NEVER;
            if (third) return "picture";
        }
        if (!grip) { first = NEVER; return null; }               // clicking or shooting: not meant for us
        if (!pressed || down.size() > 1) return null;            // let go, or something else is held already
        boolean free = room.getAsBoolean();
        if (first != NEVER && now - first <= (free ? TWICE : IN_GAME) && (free || k.equals(key))) {
            first = NEVER; second = now; key = k;
            return "prepare";
        }
        first = now; key = k;
        return null;
    }

    /** Asked again and again in between: is the user holding the second squeeze? */
    String tick(double now) {
        if (second == NEVER || now - second < HOLD) return null;
        second = NEVER; talking = true;
        return "talk";
    }
}
