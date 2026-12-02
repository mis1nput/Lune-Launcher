package dev.lune.launcher;

import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

/** Widget host + a host view that supports long-press (for the widget menu). */
final class Widgets {

    static final class Host extends AppWidgetHost {
        Host(Context c, int id) { super(c, id); }

        @Override
        protected AppWidgetHostView onCreateView(Context c, int id, AppWidgetProviderInfo info) {
            return new LongPressView(c);
        }
    }

    static final class LongPressView extends AppWidgetHostView {
        private View.OnLongClickListener longClick;
        private boolean fired;
        private float downX, downY;
        private final int slop;
        private final Runnable check = new Runnable() {
            @Override public void run() {
                fired = true;
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                if (longClick != null) longClick.onLongClick(LongPressView.this);
            }
        };

        LongPressView(Context c) {
            super(c);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            setPadding(0, 0, 0, 0);
        }

        void setLongPress(View.OnLongClickListener l) { longClick = l; }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            if (fired) return true; // steals the rest of the gesture so the widget gets a cancel
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    fired = false;
                    downX = ev.getX(); downY = ev.getY();
                    postDelayed(check, ViewConfiguration.getLongPressTimeout());
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(ev.getX() - downX) > slop || Math.abs(ev.getY() - downY) > slop) {
                        removeCallbacks(check);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(check);
                    break;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int a = ev.getActionMasked();
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                removeCallbacks(check);
                fired = false;
            }
            super.onTouchEvent(ev);
            // Always claim the gesture: otherwise touches on a non-clickable part of a widget
            // fall through to the home screen and trigger its long-press menu as well.
            return true;
        }
    }
}
