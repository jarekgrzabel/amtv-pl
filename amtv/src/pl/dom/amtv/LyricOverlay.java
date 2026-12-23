package pl.dom.amtv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.hardware.input.InputManager;
import android.os.Build;
import android.provider.Settings;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;

/** Main-thread, non-interactive captions for the player's own SkyFolio session. */
final class LyricOverlay {
    private final Context context;
    private WindowManager manager;
    private Caption caption;

    LyricOverlay(Context context) { this.context = context; }

    boolean visible() { return caption != null && caption.getParent() != null; }

    boolean show(String line, String next, String prefix, String current, float fraction) {
        try {
            if (TextUtils.isEmpty(line) || !Settings.canDrawOverlays(context)) {
                hide();
                return false;
            }
            if (!visible()) {
                Context window = Build.VERSION.SDK_INT >= 30
                        ? context.createWindowContext(LayoutParams.TYPE_APPLICATION_OVERLAY, null)
                        : context.getApplicationContext();
                manager = window.getSystemService(WindowManager.class);
                int height = Math.round(window.getResources().getDisplayMetrics().heightPixels * .30f);
                LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, height,
                        LayoutParams.TYPE_APPLICATION_OVERLAY,
                        LayoutParams.FLAG_NOT_FOCUSABLE | LayoutParams.FLAG_NOT_TOUCHABLE
                                | LayoutParams.FLAG_LAYOUT_IN_SCREEN | LayoutParams.FLAG_HARDWARE_ACCELERATED,
                        PixelFormat.TRANSLUCENT);
                lp.setTitle("AMTV lyrics");
                lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                lp.alpha = .8f;
                if (Build.VERSION.SDK_INT >= 31) {
                    InputManager input = context.getSystemService(InputManager.class);
                    if (input != null) lp.alpha = Math.min(lp.alpha, input.getMaximumObscuringOpacityForTouch());
                }
                caption = new Caption(window);
                manager.addView(caption, lp);
            }
            caption.update(line, next, prefix, current, fraction);
            return true;
        } catch (RuntimeException unavailable) {
            // Permission may be revoked between checking it and adding the window.
            hide();
            return false;
        }
    }

    void hide() {
        if (caption != null) {
            caption.setVisibility(View.GONE);
            try {
                if (visible()) manager.removeViewImmediate(caption);
            } catch (RuntimeException ignored) {
                // The system can remove the overlay first.
            }
            caption = null;
        }
        manager = null;
    }

    private static final class Caption extends View {
        private final TextPaint main = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint preview = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shade = new Paint();
        private final Paint marker = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String line = "", next = "";
        private StaticLayout verse, upcoming;
        private int begin, end;
        private float fraction;

        Caption(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            main.setTypeface(Typeface.DEFAULT_BOLD);
            main.setColor(Color.WHITE);
            preview.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            preview.setColor(0xDBEBEDF4);
        }

        void update(String text, String following, String prefix, String word, float progress) {
            // Reuse layouts over all updates to the same verse, including fractional word progress.
            if (following == null) following = "";
            if (!line.equals(text) || !next.equals(following)) {
                line = text;
                next = following;
                verse = upcoming = null;
            }
            begin = end = 0;
            if (prefix != null && !TextUtils.isEmpty(word)
                    && line.startsWith(prefix) && line.startsWith(word, prefix.length())) {
                begin = prefix.length();
                end = begin + word.length();
            }
            fraction = Float.isFinite(progress) ? Math.min(1f, Math.max(0f, progress)) : 0f;
            invalidate();
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            verse = upcoming = null;
            if (h <= 0 || w <= 0) return;
            float scale = Math.min(w / 1920f, h / 324f);
            main.setTextSize(54 * scale);
            preview.setTextSize(37 * scale);
            main.setShadowLayer(6 * scale, 0, 2 * scale, 0xF0000000);
            preview.setShadowLayer(5 * scale, 0, 2 * scale, 0xF0000000);
            shade.setShader(new LinearGradient(0, 0, 0, h,
                    new int[] {0, 0xA0000000, 0xC2000000, 0x80000000},
                    new float[] {0f, .34f, .76f, 1f}, Shader.TileMode.CLAMP));
        }

        private static StaticLayout layout(String text, TextPaint paint, int width, int maxLines) {
            return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
                    .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED).build();
        }

        @Override protected void onDraw(Canvas canvas) {
            int width = Math.max(1, Math.round(getWidth() * .86f));
            if (verse == null) {
                verse = layout(line, main, width, 2);
                upcoming = layout(next, preview, width, 1);
            }
            canvas.drawRect(0, 0, getWidth(), getHeight(), shade);
            float bottom = getHeight() * .83f;
            float previewY = bottom - upcoming.getHeight();
            float verseY = previewY - getHeight() * .05f - verse.getHeight();
            canvas.save();
            canvas.translate((getWidth() - width) * .5f, verseY);
            verse.draw(canvas);
            if (end > begin) underline(canvas);
            canvas.translate(0, previewY - verseY);
            upcoming.draw(canvas);
            canvas.restore();
        }

        // A short rose line fills under the word, without recolouring the white text on bright slides.
        private void underline(Canvas canvas) {
            int row = verse.getLineForOffset(begin);
            if (verse.getEllipsisCount(row) > 0
                    && end > verse.getLineStart(row) + verse.getEllipsisStart(row)) return;
            boolean rtl = verse.isRtlCharAt(begin);
            float x = verse.getPrimaryHorizontal(begin);
            float to = end < verse.getLineEnd(row) ? verse.getPrimaryHorizontal(end)
                    : rtl ? verse.getLineLeft(row) : verse.getLineRight(row);
            float y = verse.getLineBaseline(row) + main.getTextSize() * .21f;
            float r = Math.max(1f, main.getTextSize() * .042f);
            marker.setColor(0xA0FFE5EB);
            canvas.drawRoundRect(Math.min(x, to), y, Math.max(x, to), y + 2 * r, r, r, marker);
            float tip = x + (to - x) * fraction;
            marker.setColor(0xFFFF5279);
            canvas.drawRoundRect(Math.min(x, tip), y, Math.max(x, tip), y + 2 * r, r, r, marker);
        }
    }
}
