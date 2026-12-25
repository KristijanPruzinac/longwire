package lab.kp.longwire;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.MutableContextWrapper;
import android.net.Uri;
import android.os.*;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.*;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The full chat in a normal window: Claude's own page, so every session is there.
 * The page outlives the window. Quest ignores moving a window to the background, so "away" closes the window
 * and the next opening shows the same page again, as it was.
 */
public class Main extends Activity {
    private static WebView chat;
    private static TextView login;       // above the chat, only while Claude asks who the user is

    /** Google refuses its login inside an app, and nobody can know that. */
    private static void hint() {
        if (login == null) return;
        String path = chat.getUrl() == null ? null : Uri.parse(chat.getUrl()).getPath();
        login.setVisibility(path != null && path.startsWith("/login") && chat.getVisibility() == View.VISIBLE ? View.VISIBLE : View.GONE);
    }

    /** Makes the page if it is not there yet. Also without a window, so it is ready before the first opening. */
    static void page(Context c) {
        if (chat != null) return;
        WebView.setWebContentsDebuggingEnabled((c.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0);   // only in ./build.sh debug
        chat = new WebView(new MutableContextWrapper(c.getApplicationContext()));
        chat.getSettings().setJavaScriptEnabled(true);
        chat.getSettings().setDomStorageEnabled(true);
        chat.setBackgroundColor(0xFF141413);
        chat.getSettings().setMediaPlaybackRequiresUserGesture(false);
        chat.setWebChromeClient(new WebChromeClient() {
            /** The microphone button of the chat. Only the microphone, and only for Claude's own page. */
            @Override public void onPermissionRequest(PermissionRequest r) {
                boolean claude = "https".equals(r.getOrigin().getScheme()) && "claude.ai".equals(r.getOrigin().getHost());
                if (claude && java.util.List.of(r.getResources()).contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                    r.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                else r.deny();
            }
        });
        chat.setWebViewClient(new WebViewClient() {
            /** Remembers the open chat, so the next start shows it again. */
            @Override public void doUpdateVisitedHistory(WebView v, String url, boolean reload) {
                Uri u = Uri.parse(url);
                hint();
                if ("claude.ai".equals(u.getHost()) && u.getPath() != null && u.getPath().startsWith("/code"))
                    v.getContext().getSharedPreferences("chat", 0).edit().putString("url", url).apply();
            }
            @Override public void onPageFinished(WebView v, String url) { Log.i("Longwire", "page " + Uri.parse(url).getHost()); }
        });
        chat.loadUrl(c.getSharedPreferences("chat", 0).getString("url", "https://claude.ai/code"));
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if ("away".equals(getIntent().getAction())) { finish(); return; }
        page(this);
        Starter.start(this);
        ((MutableContextWrapper) chat.getContext()).setBaseContext(this);
        if (chat.getParent() != null) ((ViewGroup) chat.getParent()).removeView(chat);
        if (!"flip".equals(getIntent().getAction())) want = true;
        sight(want);
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        login = new TextView(this);
        login.setText("Log in with your email. Google login does not work here.");
        login.setTextSize(20); login.setTextColor(0xFF141413); login.setBackgroundColor(Symbol.COLOUR); login.setPadding(32, 24, 32, 24);
        all.addView(login);
        all.addView(chat, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(all);
        hint();
    }

    private static Main front;      // the window the user is looking at, if any
    @Override protected void onStart() { super.onStart(); front = this; }
    @Override protected void onStop() { if (front == this) { front = null; want = false; } super.onStop(); }

    private static boolean want = true, before;      // should the chat be in sight; and was it, before the last two squeezes
    private static long opening = -9999;
    private static boolean shown() { return want && (front != null || SystemClock.elapsedRealtime() - opening < 1500); }
    static boolean here() { return front != null; }

    /** Shows or hides the chat at once. Hiding is only see-through; in a game Grips closes the window a moment later. */
    static void flip(Context c) { before = shown(); set(c, !before); }
    /** A third squeeze means a picture: out of the way, and afterwards as it was. */
    static void outOfTheWay(Context c) { set(c, false); }
    static void asBefore(Context c) { if (before) set(c, true); }

    private static String script;
    /** Runs one line in the page, with assets/grip.js at hand. The answer comes to then (may be null). */
    static void grip(Context c, String line, ValueCallback<String> then) {
        page(c);
        if (script == null) try (java.io.InputStream in = c.getAssets().open("grip.js")) { script = new String(in.readAllBytes()); }
            catch (java.io.IOException e) { throw new IllegalStateException(e); }
        chat.evaluateJavascript(script + "\n" + line, then);
    }

    static void closeIfHidden() { if (front != null && !want) front.finish(); }

    private static void set(Context c, boolean on) {
        want = on;
        page(c);
        sight(on);
        if (on && front == null) {
            opening = SystemClock.elapsedRealtime();
            c.startActivity(new Intent(c, Main.class).setAction("flip").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
        Log.i("Longwire", "chat " + (on ? "shown" : "hidden"));
    }

    private static void sight(boolean on) {
        chat.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        hint();
    }


    @Override protected void onNewIntent(Intent i) { if ("away".equals(i.getAction())) finish(); else { if (!"flip".equals(i.getAction())) want = true; sight(want); } }
    @Override public void onBackPressed() { if (chat.canGoBack()) chat.goBack(); else super.onBackPressed(); }

    @Override protected void onDestroy() {
        if (chat != null && chat.getContext() instanceof MutableContextWrapper w && w.getBaseContext() == this) {
            if (chat.getParent() != null) ((ViewGroup) chat.getParent()).removeView(chat);
            w.setBaseContext(getApplicationContext());
        }
        super.onDestroy();
    }
}
