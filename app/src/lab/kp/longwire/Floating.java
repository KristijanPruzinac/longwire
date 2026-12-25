package lab.kp.longwire;

import android.app.*;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.*;
import android.util.Log;
import java.io.File;

/**
 * Always runs in the background: microphone, sounds, and showing or hiding the chat. Grips steers it with the actions below.
 * With the chat open its state stands at the top of the window. With the chat closed the headset's own message bar shows it, and sounds.
 * No floating sign of our own: it appeared where the user did not expect it, and while it was there the headset let no window open.
 */
public class Floating extends Service {
    private final Mic mic = new Mic();
    private final Handler clock = new Handler(Looper.getMainLooper());
    private ToneGenerator tone;
    private boolean listening;       // the user is holding the grip
    private boolean writing;         // the words are on their way
    private int talk;                // counts every time the user talks, so an old try never sends into a new one
    private final Handler shots = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    static boolean on;
    @Override public void onCreate() {
        on = true;
        Starter.start(this);
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel("on", "Running", NotificationManager.IMPORTANCE_LOW));
        NotificationChannel bar = new NotificationChannel("state", "Listening and sent", NotificationManager.IMPORTANCE_HIGH);
        bar.setSound(null, null);                           // our own tones are enough
        getSystemService(NotificationManager.class).createNotificationChannel(bar);
        startForeground(1, new Notification.Builder(this, "on")
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("On").build());
        tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 45);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null || i.getAction() == null ? "ready" : i.getAction();
        String t = i == null ? null : i.getStringExtra("text");
        Log.i("Longwire", "action " + a);
        switch (a) {
            case "prepare": wav().delete(); mic.start(wav()); break;       // second squeeze: catch the first words, before it is clear that the user holds it
            case "listen":
                writing = false; listening = true; talk++;
                bar("Listening", true);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP, 80);
                if (!mic.on()) { wav().delete(); mic.start(wav()); }       // our own recording, for a second try
                Main.grip(this, "grip.start()", null);
                break;
            case "heard":                                   // the user let go; our recording is complete after this
                if (listening) letGo();
                else bar("Please say it again", false);     // the user began before an install: the words are gone, but that is no error
                break;
            case "flip":                                    // two squeezes
                noBar();
                Main.flip(this);
                tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 100);
                mic.stop(); wav().delete();
                break;
            case "snap": noBar(); Main.outOfTheWay(this); break;     // the third: a picture without the chat
            case "snapped": Main.asBefore(this); break;
            case "picture": picture(t); break;              // Grips found a new one and put it in our folder
            case "close_hidden": Main.closeIfHidden(); break;
            case "answer":                                  // a message from a computer over adb
                writing = false;
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 120); bar(t, false);
                break;
            case "hello": Link.remember(this); break;       // a computer connected over adb
            case "key": getSharedPreferences("starter", 0).edit().remove("asked").apply(); break;      // may ask for the key once more, see Starter.java
            case "ready":                                   // the buttons were started anew
                Link.remember(this);
                afterRestart();
                if (listening) letGo(); else { writing = false; noBar(); }
                break;
            case "bar": bar(t, true); break;                // only to look at it; "ready" ends it
            case "link": Link.plan(this); break;            // the same as after a restart, to try it
        }
        return START_STICKY;
    }

    private final Handler bars = new Handler(Looper.getMainLooper()), start = new Handler(Looper.getMainLooper());

    /** The one sign: the headset's own message bar. It is the same with the chat open or closed, in a game and in the room. Short, or until the next one. */
    private void bar(String t, boolean stays) {
        noBar();
        NotificationManager m = getSystemService(NotificationManager.class);
        Icon symbol = Icon.createWithBitmap(Symbol.picture(192));
        Notification n = new Notification.Builder(this, "state").setSmallIcon(symbol).setLargeIcon(symbol).setColor(Symbol.COLOUR)       // the headset paints the small one white; the large one keeps its colour
            .setContentTitle(t).setShowWhen(false)
            .setTimeoutAfter(stays ? 5000 : t.equals("Sent") || t.startsWith("Picture") ? 1800 : 4000)       // short for what the user expects, longer for what the user has to read
            .setPriority(Notification.PRIORITY_MAX).build();       // the headset looks at this old mark; without it the message only goes into the list
        m.notify(2, n);
        if (stays) bars.postDelayed(new Runnable() {                // the headset takes it away after a few seconds: say it again until the user lets go
            @Override public void run() { m.notify(2, n); bars.postDelayed(this, 3000); }
        }, 3000);
    }
    private void noBar() { bars.removeCallbacksAndMessages(null); getSystemService(NotificationManager.class).cancel(2); }

    /** Once after every restart of the headset the user sees and hears that everything is up: the buttons (they called this) and the chat. */
    private void afterRestart() {
        SharedPreferences p = getSharedPreferences("starter", 0);
        int start = android.provider.Settings.Global.getInt(getContentResolver(), "boot_count", 0);
        if (p.getInt("start", -1) == start) return;
        p.edit().putInt("start", start).apply();
        chatLoaded(90);
    }
    private void chatLoaded(int more) {
        Main.grip(this, "!!document.querySelector('[contenteditable=\"true\"], textarea')", r -> {
            if ("true".equals(r)) {
                Log.i("Longwire", "ready after the restart");
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 120);
                bar("Ready", false);
            }
            else if (more > 0) start.postDelayed(() -> chatLoaded(more - 1), 1000);
            else wrong("The buttons work, but the chat did not load. Is the Wi-Fi on?");
        });
    }

    private void letGo() {
        listening = false;
        noBar();
        Main.grip(this, "grip.stop(); 1", null);
        mic.stop();
        tone.startTone(ToneGenerator.TONE_PROP_ACK, 120);
        Log.i("Longwire", "saved " + wav().length());
        writing = true;
        clock.postDelayed(() -> sent(300, 1), 100);
    }

    /** Waits until the page has sent the words. When its connection failed it gets more tries with our recording. */
    private static final int TRIES = 4;
    private void sent(int more, int attempt) {
        Main.grip(this, "grip.result", r -> {
            if (!writing) return;                           // the user is talking again
            String how = r == null ? "" : r.replace("\"", "");
            if (how.equals("sent")) {
                writing = false; wav().delete(); tone.startTone(ToneGenerator.TONE_PROP_ACK, 60);
                Log.i("Longwire", "sent" + (attempt > 1 ? " at try " + attempt : ""));
                bar("Sent", false);
            }
            else if (how.equals("working") && more > 0) clock.postDelayed(() -> sent(more - 1, attempt), 100);
            else {
                Log.i("Longwire", "not sent: " + how);
                double seconds = wav().length() / 32000.0;
                writing = false;
                if (how.equals("stuck")) wrong("Your words are in the box, but were not sent. Press send.");
                else if (how.contains("button")) wrong("Open a chat first.");
                else if (how.contains("nothing heard")) { if (seconds < 1.5) noBar(); else wrong("I heard nothing. Please say it again."); }     // short: the user grabbed something in a game
                else if (attempt == TRIES || seconds < 0.5 || seconds > 600) wrong("That did not get through. Please say it again.");
                else {
                    String data;
                    try (java.io.InputStream in = new java.io.FileInputStream(wav())) { data = android.util.Base64.encodeToString(in.readAllBytes(), android.util.Base64.NO_WRAP); }
                    catch (java.io.IOException e) { wrong("That did not get through. Please say it again."); return; }
                    writing = true;
                    bar("Trying again", true); int now = talk;
                    clock.postDelayed(() -> {                           // a moment for the Wi-Fi to come back
                        if (!writing || now != talk) return;        // the user is talking again
                        Main.grip(this, "grip.again('" + data + "'); 1", null);
                        clock.postDelayed(() -> sent((int) (seconds * 10) + 350, attempt + 1), 200);
                    }, attempt * 1000);
                }
            }
        });
    }

    /** Gives the picture to the page and forgets it. */
    private void picture(String name) {
        File f = new File(getExternalFilesDir(null), name);
        String data;
        try (java.io.InputStream in = new java.io.FileInputStream(f)) { data = android.util.Base64.encodeToString(in.readAllBytes(), android.util.Base64.NO_WRAP); }
        catch (java.io.IOException e) { Log.e("Longwire", "picture: " + e.getMessage()); wrong("The picture did not reach the chat."); return; }
        f.delete();
        Main.grip(this, "grip.picture('" + name + "', 'image/" + (name.endsWith("png") ? "png" : "jpeg") + "', '" + data + "'); 1", null);
        shots.removeCallbacksAndMessages(null);
        shots.postDelayed(this::shot, 200);
    }
    private void shot() {
        Main.grip(this, "grip.shot", r -> {
            Log.i("Longwire", "picture " + r);
            if ("\"waiting\"".equals(r)) shots.postDelayed(this::shot, 200);
            else if ("\"sent\"".equals(r)) { if (!mic.on()) { tone.startTone(ToneGenerator.TONE_PROP_ACK, 60); bar("Picture sent", false); } }
            else if ("\"kept\"".equals(r)) bar("Picture added", false);
            else wrong(r != null && r.contains("no chat") ? "Pick a chat first, then take the picture again." : "The picture did not reach the chat.");
        });
    }
    private void wrong(String t) {
        tone.startTone(ToneGenerator.TONE_PROP_NACK, 300);
        bar(t, false);
    }

    private File wav() { return new File(getExternalFilesDir(null), "talk.wav"); }

    @Override public void onDestroy() { on = false; noBar(); mic.stop(); tone.release(); clock.removeCallbacksAndMessages(null); shots.removeCallbacksAndMessages(null); }
}
