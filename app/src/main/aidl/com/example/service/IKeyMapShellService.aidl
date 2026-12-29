package com.example.service;

import com.example.service.IKeyMapInputCallback;
import android.view.MotionEvent;

interface IKeyMapShellService {
    void registerCallback(IKeyMapInputCallback callback);
    void startReader();
    void stopReader();
    boolean injectMotion(in MotionEvent event);
    boolean setTouchPassThrough(boolean enabled, String packageName);
    boolean isTouchPassThroughEnabled();
    String getDiagnostics();
    void destroy();
}
