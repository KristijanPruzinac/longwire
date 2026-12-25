package lab.kp.longwire;

import java.util.*;

/** ./build.sh runs this first. Plays squeezes with their times, for the room and for a game. */
public class ButtonsTest {
    record E(String k, boolean p, double t) {}
    static final String GL = "grip L", GR = "grip R", TL = "trigger L", TR = "trigger R";
    static List<E> one(String k, double t) { return one(k, t, .12); }
    static List<E> one(String k, double t, double held) { return List.of(new E(k, true, t), new E(k, false, t + held)); }

    @SafeVarargs static void check(boolean room, String wanted, List<E>... parts) {
        List<E> all = new ArrayList<>(); for (List<E> p : parts) all.addAll(p);
        all.sort(Comparator.comparingDouble(E::t));
        Buttons b = new Buttons(() -> room); List<String> out = new ArrayList<>(); double now = 0;
        for (E e : all) {
            for (; now < e.t; now += .01) out.add(b.tick(now));
            out.add(b.event(e.k, e.p, e.t));
        }
        out.removeIf(Objects::isNull);
        for (int i = 0; i < out.size(); i++) {                   // each one prepared, none left over
            String next = i + 1 < out.size() ? out.get(i + 1) : "";
            if (out.get(i).equals("prepare") != (next.equals("talk") || next.equals("toggle"))) throw new AssertionError(out);
        }
        out.removeIf("prepare"::equals);
        if (!String.join(" ", out).equals(wanted)) throw new AssertionError("wanted " + wanted + ", got " + out + ", room " + room);
    }

    public static void main(String[] a) {
        for (boolean room : new boolean[]{true, false}) {
            for (String k : new String[]{GL, GR}) {
                check(room, "toggle", one(k, 1), one(k, 1.3));
                check(room, "talk done", one(k, 1), one(k, 1.3, 4));
                check(room, "", one(k, 1)); check(room, "", one(k, 1, 5));                  // once, short or long: grabbing something
                check(room, "", one(k, 1), one(k, 2));                                      // too slow
            }
            check(room, "talk done", one(GR, 1), one(GR, 1.3, 4), one(GL, 2, 5), one(TL, 3));   // the other hand meanwhile
            check(room, "toggle picture", one(GR, 1), one(GR, 1.3), one(GR, 1.6));
            check(room, "toggle picture", one(GR, 1), one(GR, 1.2, .1), one(GR, 1.4, 3));   // the third may be long
            check(room, "toggle", one(GR, 1), one(GR, 1.3), one(GR, 2.6));                  // the third too late
            check(room, "", one(GR, 1), one(TR, 1.15, .05), one(GR, 1.3, 3));               // a click in between
            check(room, "", one(TR, 1), one(TR, 1.3, 2));                                   // the trigger alone does nothing
            check(room, "", one(GL, .5, 9), one(GR, 1), one(GR, 1.3, 2));                   // holding something in the other hand
        }
        check(true, "toggle", one(GR, 1), one(GR, 1.6)); check(false, "", one(GR, 1), one(GR, 1.6));       // slow: only in the room
        check(false, "", one(GL, 1), one(GR, 1.25), one(GL, 1.5), one(GR, 1.75));                          // climbing hand over hand
        check(false, "toggle picture", one(GR, 1, .13), one(GR, 1.14, .1), one(GR, 1.3, .1));              // as fast as a real person
        System.out.println("buttons ok");
    }
}
