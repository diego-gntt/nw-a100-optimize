package local.walkman.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;

import java.util.Random;

/**
 * The wallpaper design: night-blue gradient with a record running off the right edge.
 * The record is drawn on its own bitmap so the home screen can turn all of it
 * (grooves, sheen, grain and label) while music plays.
 */
final class Wallpaper {

    /** No body colour could be read: keep the original gold label. */
    static final int ACCENT_NONE = 0;

    final int width, height;
    /** Centre and radius of the record on screen. */
    final float cx, cy, radius;
    /** Square bitmap of the record, centred in it; transparent outside the record. */
    final Bitmap disc;
    private Bitmap background;

    private Wallpaper(int w, int h, float cx, float cy, float r, Bitmap background, Bitmap disc) {
        this.width = w;
        this.height = h;
        this.cx = cx;
        this.cy = cy;
        this.radius = r;
        this.background = background;
        this.disc = disc;
    }

    /**
     * The accent the Sony music app uses for this body colour (its "signature colour").
     * Reads vendor.body_color, e.g. "05000000": the first byte is the colour code.
     */
    static int accentColor() {
        String v = null;
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            v = (String) sp.getMethod("get", String.class).invoke(null, "vendor.body_color");
        } catch (Exception ignored) {
            // not readable: fall back to the original label
        }
        if (v == null || v.length() < 2) return ACCENT_NONE;
        int code;
        try {
            code = Integer.parseInt(v.substring(0, 2), 16);
        } catch (NumberFormatException e) {
            return ACCENT_NONE;
        }
        switch (code) { // same table as com.sony.walkman.highresmediaplayer.util.ColorTheme
            case 4:  return 0xFFFF8157; // orange
            case 5:  return 0xFFFF4046; // red
            case 7:  return 0xFFADCCCC; // blue
            case 9:  return 0xFFCCC18F; // green
            default: return 0xFFFFFFFF; // black and unknown codes
        }
    }

    /** Shading at the bottom of the screen so the icons stand out; it does not turn. */
    static Shader bottomShade(int h) {
        return new LinearGradient(0, h * 0.62f, 0, h, 0x00000000, 0xD0000000, Shader.TileMode.CLAMP);
    }

    static Wallpaper render(int w, int h, float d, int accent) {
        float cx = w * 0.80f, cy = h * 0.40f, R = w * 0.78f;
        Shader.TileMode clamp = Shader.TileMode.CLAMP;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        Random rnd = new Random(42);

        // ---- background: night-blue gradient with soft glows and film grain
        Bitmap bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bg);
        p.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF151B30, 0xFF0B0E1A, 0xFF040509}, new float[]{0f, 0.55f, 1f}, clamp));
        c.drawRect(0, 0, w, h, p);
        glow(c, p, w * 0.08f, h * 0.88f, w * 0.95f, 0x663B1D63);
        glow(c, p, w * 1.0f, h * 0.02f, w * 0.85f, 0x40186A78);
        p.setStrokeWidth(d);
        for (int i = 0; i < 9000; i++) {
            p.setColor(Color.argb(5 + rnd.nextInt(10), 255, 255, 255));
            c.drawPoint(rnd.nextFloat() * w, rnd.nextFloat() * h, p);
        }

        // ---- disc: the whole record, centred at (k, k)
        int size = (int) Math.ceil(2 * (R + 2 * d));
        float k = size / 2f;
        Bitmap disc = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        c = new Canvas(disc);
        p.setColor(Color.BLACK); // opaque: the grain above left a faint alpha on the paint
        p.setShader(new RadialGradient(k, k, R,
                new int[]{0xFF12141C, 0xFF0C0D13, 0xFF08090D}, new float[]{0f, 0.85f, 1f}, clamp));
        c.drawCircle(k, k, R, p);
        p.setShader(null);

        float inner = R * 0.34f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, d * 0.55f));
        for (float r = inner; r < R * 0.985f; r += d * 2.1f) {
            p.setColor(Color.argb(9 + rnd.nextInt(15), 205, 214, 235));
            c.drawCircle(k, k, r, p);
        }
        p.setStrokeWidth(d * 2.5f);
        p.setColor(0x70000000);
        for (float f : new float[]{0.50f, 0.63f, 0.77f, 0.89f}) c.drawCircle(k, k, R * f, p);

        // Faint sheen across the grooves, turning with the record. Kept weak: once it turns into
        // the upper half it is no longer hidden by the bottom shading.
        float mid = (inner + R) / 2f;
        p.setStrokeWidth(R - inner);
        p.setColor(Color.BLACK); // opaque paint, so the colours below set the strength
        SweepGradient sheen = new SweepGradient(k, k, new int[]{
                0x00FFFFFF, 0x00FFFFFF, 0x10F5CE86, 0x00FFFFFF,
                0x00FFFFFF, 0x00FFFFFF, 0x0C96C4FF, 0x00FFFFFF, 0x00FFFFFF}, null);
        Matrix m = new Matrix();
        m.setRotate(-40, k, k);
        sheen.setLocalMatrix(m);
        p.setShader(sheen);
        c.drawCircle(k, k, mid, p);
        p.setShader(null);

        p.setStrokeWidth(d * 1.2f);
        p.setColor(0x38FFFFFF);
        c.drawCircle(k, k, R, p);

        // Grain on the record surface
        p.setStyle(Paint.Style.FILL);
        p.setStrokeWidth(d);
        for (int i = 0; i < 9000; i++) {
            double a = rnd.nextDouble() * 2 * Math.PI, r = R * Math.sqrt(rnd.nextDouble());
            p.setColor(Color.argb(5 + rnd.nextInt(10), 255, 255, 255));
            c.drawPoint(k + (float) (r * Math.cos(a)), k + (float) (r * Math.sin(a)), p);
        }

        drawLabel(c, p, k, R * 0.30f, d, accent);
        return new Wallpaper(w, h, cx, cy, R, bg, disc);
    }

    /** The record label in the body colour (or the original gold-to-coral), centred at (k, k). */
    private static void drawLabel(Canvas c, Paint p, float k, float lr, float d, int accent) {
        int[] label = accent == ACCENT_NONE
                ? new int[]{0xFFF7C756, 0xFFEF8B3D, 0xFFD6453C}
                : new int[]{mix(accent, Color.WHITE, 0.08f), accent, mix(accent, Color.BLACK, 0.15f)};
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.BLACK); // reset alpha left over from earlier strokes
        p.setShader(new LinearGradient(k - lr, k - lr, k + lr, k + lr, label, null, Shader.TileMode.CLAMP));
        c.drawCircle(k, k, lr, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(0x50FFFFFF);
        c.drawCircle(k, k, lr * 0.72f, p);

        boolean light = luminance(label[1]) > 0.6f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(light ? 0xCC1A1A1A : 0xE6FFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setLetterSpacing(0.25f);
        p.setTextSize(lr * 0.15f);
        c.drawText("SIDE A", k, k - lr * 0.38f, p);
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setLetterSpacing(0.15f);
        p.setTextSize(lr * 0.10f);
        p.setColor(light ? 0x991A1A1A : 0xB3FFFFFF);
        c.drawText("33⅓ RPM", k, k + lr * 0.50f, p);
        p.setColor(0xFF07080C);
        c.drawCircle(k, k, d * 5f, p);
    }

    /** The still image for the system wallpaper (recents and lock screen); frees the background. */
    Bitmap compose() {
        Bitmap out = background;
        background = null;
        Canvas c = new Canvas(out);
        c.drawBitmap(disc, cx - disc.getWidth() / 2f, cy - disc.getHeight() / 2f,
                new Paint(Paint.FILTER_BITMAP_FLAG));
        Paint shade = new Paint(Paint.DITHER_FLAG);
        shade.setShader(bottomShade(height));
        c.drawRect(0, height * 0.62f, width, height, shade);
        return out;
    }

    private static void glow(Canvas c, Paint p, float x, float y, float r, int color) {
        p.setShader(new RadialGradient(x, y, r, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    private static int mix(int a, int b, float t) {
        return Color.rgb(
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    private static float luminance(int c) {
        return (0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c)) / 255f;
    }
}
