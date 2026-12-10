package com.kdt.mcgui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Matrix;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.animation.ValueAnimator;
import android.view.animation.LinearInterpolator;

import androidx.appcompat.widget.AppCompatButton;
import androidx.core.content.res.ResourcesCompat;

import net.kdt.pojavlaunch.R;

public class MineButton extends AppCompatButton {

    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private ValueAnimator rainbowAnimator;
    private float rotation = 0f;
    private float cornerRadius;
    private float borderWidth;

    public MineButton(Context ctx) {
        this(ctx, null);
    }

    public MineButton(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }

    private void init() {
        setTypeface(ResourcesCompat.getFont(getContext(), R.font.noto_sans_bold));
        setTextColor(Color.WHITE);
        setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimensionPixelSize(R.dimen._13ssp));

        setBackgroundColor(Color.TRANSPARENT);
        setAllCaps(true);
        setGravity(android.view.Gravity.CENTER);

        float density = getResources().getDisplayMetrics().density;
        cornerRadius = 15f * density;
        borderWidth = 3f * density;

        fillPaint.setColor(Color.rgb(20, 30, 23));
        fillPaint.setStyle(Paint.Style.FILL);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(borderWidth);
        borderPaint.setStrokeCap(Paint.Cap.ROUND);

        setLayerType(LAYER_TYPE_SOFTWARE, null);
        startRainbow();
    }

    private void startRainbow() {
        if (rainbowAnimator != null) return;

        rainbowAnimator = ValueAnimator.ofFloat(0f, 360f);
        rainbowAnimator.setDuration(3500);
        rainbowAnimator.setRepeatCount(ValueAnimator.INFINITE);
        rainbowAnimator.setInterpolator(new LinearInterpolator());

        rainbowAnimator.addUpdateListener(animation -> {
            rotation = (float) animation.getAnimatedValue();
            invalidate();
        });

        if (isAttachedToWindow()) rainbowAnimator.start();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (rainbowAnimator != null && !rainbowAnimator.isStarted()) {
            rainbowAnimator.start();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (rainbowAnimator != null) rainbowAnimator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float inset = borderWidth;
        rect.set(inset, inset, getWidth() - inset, getHeight() - inset);

        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, fillPaint);

        SweepGradient gradient = new SweepGradient(
                rect.centerX(),
                rect.centerY(),
                new int[]{
                        Color.RED,
                        Color.YELLOW,
                        Color.GREEN,
                        Color.CYAN,
                        Color.BLUE,
                        Color.MAGENTA,
                        Color.RED
                },
                null
        );

        Matrix matrix = new Matrix();
        matrix.setRotate(rotation, rect.centerX(), rect.centerY());
        gradient.setLocalMatrix(matrix);

        borderPaint.setShader(gradient);
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint);
        borderPaint.setShader(null);

        super.onDraw(canvas);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                animate().scaleX(0.97f).scaleY(0.97f)
                        .setDuration(90).start();
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start();
                break;
        }
        return super.onTouchEvent(event);
    }
}
