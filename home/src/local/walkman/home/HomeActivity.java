package local.walkman.home;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Handler;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.io.IOException;

/**
 * Minimal home screen: the record wallpaper and four app icons. No search, widgets or app drawer.
 * The record turns while music plays.
 */
public class HomeActivity extends Activity {

    private static final String[][] APPS = {
        {"com.sony.walkman.soundeffectapp", "com.sony.walkman.soundeffectapp.activity.SoundEffectMainActivity"},
        {"com.sony.walkman.ncambapp", "com.sony.walkman.ncambapp.NcAmbActivity"},
        {"com.sony.walkman.highresmediaplayer", "com.sony.walkman.highresmediaplayer.activity.InitActivity"},
        {"com.android.settings", "com.android.settings.Settings"},
    };

    private static final int WALLPAPER_VERSION = 6;
    private static final long PLAYBACK_POLL_MS = 250;

    private LinearLayout dock;
    private RecordView record;
    private AudioManager audio;
    private final Handler handler = new Handler();
    private boolean resumed;

    /**
     * Checks four times a second whether music is playing, while the home screen is shown.
     * The Sony player keeps its audio output running about two seconds after a pause, so a pause
     * is noticed that late; nothing reports it sooner (its media session changes at the same time).
     */
    private final Runnable pollPlayback = new Runnable() {
        @Override
        public void run() {
            updatePlaying(false);
            handler.postDelayed(this, PLAYBACK_POLL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.BLACK);
        w.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        audio = getSystemService(AudioManager.class);

        FrameLayout root = new FrameLayout(this);
        record = new RecordView(this);
        root.addView(record, new FrameLayout.LayoutParams(-1, -1));

        dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.bottomMargin = dp(28);
        root.addView(dock, lp);

        setContentView(root);
        loadWallpaper();
    }

    /**
     * Renders the wallpaper layers for the record view. The still image is set as the system and
     * lock wallpaper (so home, recents and the lock screen match) when the design or the body
     * colour changed. Bump WALLPAPER_VERSION when the design changes.
     */
    private void loadWallpaper() {
        final SharedPreferences prefs = getSharedPreferences("home", MODE_PRIVATE);
        final DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        final WallpaperManager wm = WallpaperManager.getInstance(this);
        new Thread(new Runnable() {
            @Override
            public void run() {
                int accent = Wallpaper.accentColor();
                final Wallpaper wp = Wallpaper.render(dm.widthPixels, dm.heightPixels, dm.density, accent);
                boolean current = prefs.getInt("wallpaper", 0) == WALLPAPER_VERSION
                        && prefs.getInt("accent", 1) == accent;
                Bitmap still = wp.compose();
                if (!current) {
                    try {
                        wm.suggestDesiredDimensions(dm.widthPixels, dm.heightPixels);
                        wm.setBitmap(still, null, true, WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK);
                        prefs.edit().putInt("wallpaper", WALLPAPER_VERSION).putInt("accent", accent).apply();
                    } catch (IOException ignored) {
                        // try again on the next start
                    }
                }
                still.recycle();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        record.setWallpaper(wp);
                        if (resumed) updatePlaying(true);
                    }
                });
            }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        buildDock(); // rebuilt each time so a removed app never leaves a dead icon
        resumed = true;
        handler.postDelayed(pollPlayback, PLAYBACK_POLL_MS);
        updatePlaying(true);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        handler.removeCallbacks(pollPlayback);
        record.pause();
    }

    /** @param jump true to reach the new speed at once (the home screen just came back). */
    private void updatePlaying(boolean jump) {
        record.setPlaying(audio.isMusicActive(), jump);
    }


    private void buildDock() {
        dock.removeAllViews();
        PackageManager pm = getPackageManager();
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true);
        for (String[] app : APPS) {
            final ComponentName cn = new ComponentName(app[0], app[1]);
            ActivityInfo info;
            try {
                info = pm.getActivityInfo(cn, 0);
            } catch (PackageManager.NameNotFoundException e) {
                continue;
            }
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(roundIcon(info.loadIcon(pm), dp(48)));
            iv.setContentDescription(info.loadLabel(pm));
            iv.setBackgroundResource(tv.resourceId);
            iv.setPadding(dp(4), dp(4), dp(4), dp(4));
            iv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    launch(cn);
                }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(56), dp(56));
            p.leftMargin = dp(12);
            p.rightMargin = dp(12);
            dock.addView(iv, p);
        }
    }

    /** Clips an icon to a circle; adaptive icons get their 72/108 safe zone scaled to fill it. */
    private static Bitmap roundIcon(Drawable icon, int size) {
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        Path circle = new Path();
        circle.addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW);
        c.clipPath(circle);
        if (icon instanceof AdaptiveIconDrawable) {
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) icon;
            int e = size / 4; // 108dp layers, 72dp visible: extend by a quarter on each side
            for (Drawable layer : new Drawable[]{a.getBackground(), a.getForeground()}) {
                if (layer == null) continue;
                layer.setBounds(-e, -e, size + e, size + e);
                layer.draw(c);
            }
        } else {
            icon.setBounds(0, 0, size, size);
            icon.draw(c);
        }
        return bm;
    }

    private void launch(ComponentName cn) {
        Intent i = new Intent(Intent.ACTION_MAIN);
        i.addCategory(Intent.CATEGORY_LAUNCHER);
        i.setComponent(cn);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException | SecurityException ignored) {
            // app was removed or disabled; the dock is rebuilt on the next resume
        }
    }

    @Override
    public void onBackPressed() {
        // home screen: nothing to go back to
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
