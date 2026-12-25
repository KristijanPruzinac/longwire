package lab.kp.longwire;

import java.io.*;
import java.nio.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Watches the controllers on the headset itself, so a squeeze never has to go through the Wi-Fi.
 * Apps may not read the controllers while a game runs, so this is no part of the running app: Starter.java starts it through adb.
 * It does everything that must be fast, and logs each wish.
 * It also hands every new picture to the app, which sends it to the open chat.
 * Arguments: the names that belong to the room; anything else in front is a game (assets/room.txt).
 */
public class Grips {
    private static final Map<Integer, String> NAMES = Map.of(0x138, "grip L", 0x139, "grip R", 0x136, "trigger L", 0x137, "trigger R");
    private static final File PID = new File("/data/local/tmp/longwire-grips.pid");
    private record Press(String key, boolean down, double at) {}
    private static final BlockingQueue<Press> presses = new LinkedBlockingQueue<>();
    private static final ScheduledExecutorService later = Executors.newSingleThreadScheduledExecutor();
    private static ScheduledFuture<?> tidy;
    private static String[] roomNames;
    private static double asked = -9;
    private static boolean room, clear;     // clear: the user looks at the room through a double tap on the headset

    public static void main(String[] names) throws Exception {
        roomNames = names;
        onlyOne();
        Set<String> watched = ConcurrentHashMap.newKeySet();
        later.scheduleWithFixedDelay(() -> watchNew(watched), 0, 2, TimeUnit.SECONDS);      // controllers may connect later
        Thread look = new Thread(Grips::newPictures); look.setDaemon(true); look.start();
        Buttons b = new Buttons(Grips::inRoom);
        app("ready");
        say("watching");
        while (true) {
            Press p = presses.poll(10, TimeUnit.MILLISECONDS);
            String wish = p == null ? b.tick(now()) : b.event(p.key, p.down, p.at);
            if (wish == null) continue;
            try { act(wish); } catch (IOException e) { say("problem: " + e.getMessage()); }
            say(wish);
        }
    }

    /** The log shows whether the user is talking. */
    private static void say(String s) { android.util.Log.i("LongwireGrips", s); }

    private static void act(String wish) throws IOException {
        switch (wish) {
            case "prepare": app("prepare"); break;
            case "talk": app("listen"); break;
            case "done": app("heard"); break;
            case "toggle": if (!clear) { app("flip"); tidySoon(500); } break;      // no windows there: ours would open unseen
            case "picture":
                if (tidy != null) tidy.cancel(false);
                app("snap");
                later.schedule(() -> run("cmd", "activity", "start-foreground-service", "-n", "com.oculus.metacam/.capture.CaptureService", "-a", "TAKE_SCREENSHOT"), 100, TimeUnit.MILLISECONDS);
                later.schedule(() -> { app("snapped"); tidySoon(500); return null; }, 600, TimeUnit.MILLISECONDS);
        }
    }

    /** Hidden is only see-through. In a game the empty window must go too; in the room closing it would bring up the headset's menu. */
    private static void tidySoon(int ms) {
        if (tidy != null) tidy.cancel(false);
        tidy = later.schedule(() -> {
            String before = windows();
            if (isRoom(before)) return null;
            app("close_hidden");
            for (int i = 0; i < 4 && !menu(before); i++) {       // the menu comes up by itself after the last window: take it away again
                Thread.sleep(200);
                if (menu(windows())) { run("input", "keyevent", "KEYCODE_BACK"); break; }
            }
            return null;
        }, ms, TimeUnit.MILLISECONDS);
    }

    private static void app(String action) throws IOException { run("cmd", "activity", "start-foreground-service", "-n", "lab.kp.longwire/.Floating", "-a", action); }

    private static final File SHOTS = new File("/sdcard/Oculus/Screenshots"), OURS = new File("/sdcard/Android/data/lab.kp.longwire/files");
    private static final File OWN_LOOK = new File("/data/local/tmp/longwire-look");      // development only: the next picture is not for the chat

    /** Only pictures taken from now on count, also those by the headset's own shortcut. */
    private static void newPictures() {
        Set<String> known = new HashSet<>(names());
        while (true) try {
            Thread.sleep(200);
            for (String n : names()) if (known.add(n) && n.matches("[A-Za-z0-9._-]+\\.(jpg|jpeg|png)")) {
                if (System.currentTimeMillis() - OWN_LOOK.lastModified() < 15000 && OWN_LOOK.delete()) continue;
                File f = new File(SHOTS, n);
                for (long size = -1; size != f.length() || size == 0; Thread.sleep(150)) size = f.length();      // it is still being written
                java.nio.file.Files.copy(f.toPath(), new File(OURS, n).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                run("cmd", "activity", "start-foreground-service", "-n", "lab.kp.longwire/.Floating", "-a", "picture", "--es", "text", n);
                say("new picture");
            }
        } catch (IOException | InterruptedException e) { say("problem: picture: " + e.getMessage()); }
    }
    private static List<String> names() { String[] n = SHOTS.list(); return n == null ? List.of() : Arrays.asList(n); }

    private static String run(String... c) throws IOException {
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        p.getOutputStream().close();
        String out = new String(p.getInputStream().readAllBytes());
        if (out.contains("Error")) throw new IOException(out.trim());
        return out;
    }

    private static String windows() throws IOException { return run("cmd", "activity", "stack", "list"); }
    private static boolean menu(String w) { return w.lines().anyMatch(l -> l.contains("NavigatorLibrary") && l.contains("visible=true")); }
    private static boolean isRoom(String w) {
        List<String> front = w.lines().filter(l -> l.contains("visible=true") && l.contains(": ")).map(l -> l.substring(l.indexOf(": ") + 2)).toList();
        return !front.isEmpty() && front.stream().allMatch(x -> x.contains("HomeWorldCanvas") || Arrays.stream(roomNames).anyMatch(x::startsWith));
    }
    /** The double tap puts a view of the headset's own over everything. It shows no app windows: so we leave it alone; talking still works. */
    private static boolean isClear(String w) { return w.lines().anyMatch(l -> l.contains("os.clearactivity") && l.contains("visible=true")); }

    /** Asked at most once a second, and only when the user squeezes. */
    private static boolean inRoom() {
        if (now() - asked > 1) { try { String w = windows(); room = isRoom(w); clear = isClear(w); } catch (IOException e) { room = clear = false; } asked = now(); }
        return room;
    }

    private static double now() { return System.nanoTime() / 1e9; }

    private static void watchNew(Set<String> watched) {
        File[] all = new File("/dev/input").listFiles();
        if (all != null) for (File f : all) if (f.canRead() && watched.add(f.getPath())) {
            Thread t = new Thread(() -> { try { read(f); } catch (IOException e) { /* the controller is gone */ } watched.remove(f.getPath()); });
            t.setDaemon(true); t.start();
        }
    }

    /** Each event is 24 bytes: the time (16), kind (2), code (2), value (4). */
    private static void read(File f) throws IOException {
        try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
            byte[] e = new byte[24];
            while (true) {
                in.readFully(e);
                ByteBuffer b = ByteBuffer.wrap(e).order(ByteOrder.LITTLE_ENDIAN);
                String key = b.getShort(16) == 1 ? NAMES.get((int) b.getShort(18)) : null;
                if (key != null && b.getInt(20) < 2) presses.add(new Press(key, b.getInt(20) == 1, now()));
            }
        }
    }

    /** After a lost link an old one may still run, and every squeeze would count twice. */
    private static void onlyOne() throws IOException {
        if (PID.exists()) {
            String old = new String(java.nio.file.Files.readAllBytes(PID.toPath())).trim();
            File cmd = new File("/proc/" + old + "/cmdline");
            if (cmd.exists() && new String(new FileInputStream(cmd).readAllBytes()).contains("lab.kp.longwire.Grips")) run("kill", old);
        }
        java.nio.file.Files.write(PID.toPath(), String.valueOf(android.os.Process.myPid()).getBytes());
    }
}
