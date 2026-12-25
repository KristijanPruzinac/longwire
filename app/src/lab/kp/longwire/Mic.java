package lab.kp.longwire;

import android.media.*;
import java.io.*;
import java.nio.*;

/** Records only between start and stop, into one wav file. */
class Mic {
    private static final int RATE = 16000, LONGEST = RATE * 2 * 600;   // ten minutes
    private volatile boolean on;
    private Thread thread;

    void start(File out) {
        if (on) return;
        on = true;
        thread = new Thread(() -> {
            ByteArrayOutputStream all = new ByteArrayOutputStream();
            byte[] part = new byte[RATE / 10 * 2];                       // a tenth of a second
            AudioRecord r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, RATE);
            try {
                r.startRecording();
                while (on && all.size() < LONGEST) {
                    int n = r.read(part, 0, part.length);
                    if (n <= 0) break;
                    all.write(part, 0, n);
                }
                // The user let go. What the user said just before is still waiting in the microphone's memory: take it, without recording longer.
                for (int n; (n = r.read(part, 0, part.length, AudioRecord.READ_NON_BLOCKING)) > 0; ) all.write(part, 0, n);
                r.stop();
            } catch (IllegalStateException e) {
                android.util.Log.e("Longwire", "microphone: " + e.getMessage());
            } finally { r.release(); on = false; }
            save(out, all.toByteArray());
        });
        thread.start();
    }

    boolean on() { return on; }

    /** Returns when the file is complete. */
    void stop() {
        on = false;
        try { if (thread != null) thread.join(1500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static void save(File out, byte[] pcm) {
        ByteBuffer h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        h.put("RIFF".getBytes()).putInt(36 + pcm.length).put("WAVEfmt ".getBytes()).putInt(16)
            .putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2).putShort((short) 2).putShort((short) 16)
            .put("data".getBytes()).putInt(pcm.length);
        File part = new File(out.getPath() + ".part");       // the real name appears only when the file is complete
        try (FileOutputStream f = new FileOutputStream(part)) { f.write(h.array()); f.write(pcm); }
        catch (IOException e) { android.util.Log.e("Longwire", "save: " + e.getMessage()); return; }
        if (!part.renameTo(out)) android.util.Log.e("Longwire", "save: could not rename");
    }
}
