package local.f2a.totp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** 倒计时圆环（对应 iOS 的 Stroke ring + 剩余秒数）。 */
public class CountdownRingView extends View {
    private float progress = 1f;
    private int seconds = 30;
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CountdownRingView(Context c) { super(c); init(); }
    public CountdownRingView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        bg.setStyle(Paint.Style.STROKE);
        bg.setStrokeWidth(dp(3));
        bg.setColor(0x33000000);
        fg.setStyle(Paint.Style.STROKE);
        fg.setStrokeWidth(dp(3));
        fg.setStrokeCap(Paint.Cap.ROUND);
        tx.setTextAlign(Paint.Align.CENTER);
        tx.setTextSize(sp(10));
        tx.setColor(0xFF111111);
    }

    public void set(float progress, int seconds) {
        this.progress = progress;
        this.seconds = seconds;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float r = Math.min(w, h) / 2f - dp(2);
        float cx = w / 2f, cy = h / 2f;
        canvas.drawCircle(cx, cy, r, bg);
        fg.setColor(seconds <= 5 ? 0xFFE53935 : 0xFF3F51B5);
        RectF rect = new RectF(cx - r, cy - r, cx + r, cy + r);
        canvas.drawArc(rect, -90f, 360f * progress, false, fg);
        canvas.drawText(String.valueOf(seconds), cx, cy + sp(4), tx);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }
    private float sp(float v) { return v * getResources().getDisplayMetrics().scaledDensity; }
}
