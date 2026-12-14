package local.walkman.home;

import android.content.Context;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.Choreographer;
import android.view.View;

/**
 * Draws the record over the still wallpaper, exactly in place, and turns it at 33 1/3 rpm
 * while music plays. It speeds up and slows down like a turntable platter.
 * When the record is still, nothing is redrawn.
 */
final class RecordView extends View implements Choreographer.FrameCallback {

    private static final float FULL_SPEED = 200f;  // degrees per second = 33 1/3 rpm
    private static final float SPIN_UP = 0.6f;     // seconds from still to full speed
    private static final float SPIN_DOWN = 0.5f;   // seconds from full speed to still
    /**
     * Redraw 24 times a second, like film. On a 60 Hz screen the frames fall alternately two and
     * three vsyncs apart (the 3:2 pattern used to show film on TV); the angle follows real time.
     */
    private static final long FRAME_NANOS = 1_000_000_000L / 24;
    private static final long VSYNC_SLACK = 8_000_000L; // half a vsync: draw on the nearest one
    private long nextDue;

    private final Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Matrix matrix = new Matrix();
    private final int[] onScreen = new int[2];
    private BitmapShader discShader;
    private Wallpaper wp;

    private float angle, speed, target;
    private long lastFrame;
    private boolean ticking;

    RecordView(Context context) {
        super(context);
    }

    void setWallpaper(Wallpaper wp) {
        this.wp = wp;
        discShader = new BitmapShader(wp.disc, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        discPaint.setShader(discShader);
        shadePaint.setShader(Wallpaper.bottomShade(wp.height));
        invalidate();
    }

    /** @param jump true to reach the new speed at once (the home screen just came back). */
    void setPlaying(boolean playing, boolean jump) {
        target = playing ? FULL_SPEED : 0f;
        if (jump) speed = target;
        if (speed != target || speed != 0f) startTicking();
    }

    /** Stops drawing frames, e.g. when the home screen is hidden. */
    void pause() {
        Choreographer.getInstance().removeFrameCallback(this);
        ticking = false;
    }

    private void startTicking() {
        if (ticking) return;
        ticking = true;
        lastFrame = 0;
        nextDue = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void doFrame(long now) {
        if (nextDue != 0 && now < nextDue - VSYNC_SLACK) {
            Choreographer.getInstance().postFrameCallback(this);
            return;
        }
        // Keep to the 24 fps grid; start a new grid after a stall
        nextDue = (nextDue == 0 || now - nextDue > FRAME_NANOS) ? now + FRAME_NANOS : nextDue + FRAME_NANOS;
        float dt = lastFrame == 0 ? 0f : (now - lastFrame) / 1e9f;
        lastFrame = now;
        if (speed < target) speed = Math.min(target, speed + FULL_SPEED / SPIN_UP * dt);
        else if (speed > target) speed = Math.max(target, speed - FULL_SPEED / SPIN_DOWN * dt);
        angle = (angle + speed * dt) % 360f;
        invalidate();
        if (speed != 0f || target != 0f) {
            Choreographer.getInstance().postFrameCallback(this);
        } else {
            ticking = false;
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        getLocationOnScreen(onScreen);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (wp == null) return;
        float half = wp.disc.getWidth() / 2f;
        float r = wp.radius + 0.7f * getResources().getDisplayMetrics().density; // include the rim
        canvas.save();
        canvas.translate(-onScreen[0], -onScreen[1]); // draw in screen coordinates, like the wallpaper
        matrix.setTranslate(wp.cx - half, wp.cy - half);
        matrix.postRotate(angle, wp.cx, wp.cy);
        discShader.setLocalMatrix(matrix);
        canvas.drawCircle(wp.cx, wp.cy, r, discPaint);
        // The screen's bottom shading stays still; it only covers the lower part of the screen.
        canvas.clipRect(0, wp.height * 0.62f, wp.width, wp.height);
        canvas.drawCircle(wp.cx, wp.cy, r, shadePaint);
        canvas.restore();
    }
}
