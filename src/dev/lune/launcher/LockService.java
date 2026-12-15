package dev.lune.launcher;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

/**
 * Lets Lune turn the screen off on double-tap (Android 9+). It reads nothing:
 * it receives no events and can't see window content. Its only use is the
 * system "lock screen" action. Turn it on under Settings, Accessibility, Lune.
 */
public class LockService extends AccessibilityService {

    private static LockService instance;

    static boolean isRunning() { return instance != null; }

    /** Returns false if the service is off or the phone is too old. */
    static boolean lock() {
        if (instance == null || Build.VERSION.SDK_INT < 28) return false;
        return instance.performGlobalAction(8 /* GLOBAL_ACTION_LOCK_SCREEN */);
    }

    @Override protected void onServiceConnected() { instance = this; }

    @Override public boolean onUnbind(android.content.Intent i) {
        instance = null;
        return super.onUnbind(i);
    }

    @Override public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { }
    @Override public void onInterrupt() { }
}
