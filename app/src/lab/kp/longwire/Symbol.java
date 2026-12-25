package lab.kp.longwire;

import android.graphics.*;

/** The one symbol of the app: two waves, as if from a brush. app/res/drawable-nodpi/icon.png is the same. */
class Symbol {
    static final int COLOUR = 0xFFDB6875;
    private static final float[][] UPPER = {{12, 30}, {30, 24}, {50, 42}, {70, 24}, {88, 30}}, LOWER = {{12, 70}, {30, 76}, {50, 58}, {70, 76}, {88, 70}};

    static Bitmap picture(int size) {
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(size / 100f, size / 100f);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(COLOUR);
        stroke(c, p, UPPER, 4, 5.4f);
        stroke(c, p, LOWER, 5.4f, 4);
        return b;
    }

    /** A smooth line through the points (Catmull-Rom); its half width goes from one value to the other. */
    private static void stroke(Canvas c, Paint p, float[][] at, float from, float to) {
        int parts = at.length - 1, steps = 60;
        for (int i = 0; i < parts * steps; i++) {
            int s = i / steps;
            float t = i % steps / (float) steps;
            float r = from + (to - from) * i / (parts * steps);
            c.drawCircle(point(at, s, 0, t), point(at, s, 1, t), r, p);
        }
    }
    private static float point(float[][] at, int s, int k, float t) {
        float b = at[s][k], d = at[s + 1][k];
        float a = s > 0 ? at[s - 1][k] : 2 * b - d, e = s + 2 < at.length ? at[s + 2][k] : 2 * d - b;
        return .5f * (2 * b + (d - a) * t + (2 * a - 5 * b + 4 * d - e) * t * t + (3 * b - a - 3 * d + e) * t * t * t);
    }
}
