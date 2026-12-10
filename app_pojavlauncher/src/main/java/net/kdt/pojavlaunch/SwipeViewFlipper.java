package net.kdt.pojavlaunch;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.ViewFlipper;

public class SwipeViewFlipper extends ViewFlipper {
    private float downX, downY;
    private final int threshold;
    private boolean dragging;
    private OnSwipeListener listener;

    public interface OnSwipeListener {
        void onSwipe(int direction);
    }

    public SwipeViewFlipper(Context c, AttributeSet a) {
        super(c, a);
        threshold = ViewConfiguration.get(c).getScaledTouchSlop() * 3;
    }

    public void setOnSwipeListener(OnSwipeListener l) {
        listener = l;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            dragging = false;
            return false;
        }

        if (e.getAction() == MotionEvent.ACTION_MOVE) {
            float dx = e.getX() - downX;
            float dy = e.getY() - downY;
            if (Math.abs(dx) > threshold && Math.abs(dx) > Math.abs(dy) * 1.3f) {
                dragging = true;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_UP && dragging) {
            float dx = e.getX() - downX;
            if (Math.abs(dx) > threshold && listener != null) {
                listener.onSwipe(dx < 0 ? 1 : -1);
            }
            dragging = false;
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_CANCEL) dragging = false;
        return true;
    }
}
