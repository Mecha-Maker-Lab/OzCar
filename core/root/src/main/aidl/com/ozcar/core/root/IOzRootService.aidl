// واجهة عملية الجذر: كل عملية محددة ولا يوجد تنفيذ أوامر عامة، كي لا تصبح بابًا خلفيًا.
package com.ozcar.core.root;

import android.view.Surface;

interface IOzRootService {
    int createDisplay(in Surface surface, String name, int width, int height, int dpi, int fps, boolean imeLocal);
    void releaseDisplay(int displayId);
    boolean launch(String component, int displayId);
    void touch(int displayId, int action, float x, float y);
    void tap(int displayId, float x, float y);
    void pinch(int displayId, float cx, float cy, float startSpan, float endSpan, long durationMs);
    void key(int displayId, int keyCode);
    boolean moveTaskToDisplay(String packageName, int toDisplayId);
    boolean isProcessAlive(String packageName);
    boolean enableAndroidAutoDeveloperSettings();
    boolean exemptFromBatteryOptimization(String packageName);
    boolean grantOverlayPermission(String packageName);
    void shutdown();
}
