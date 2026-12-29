package com.example.service;

import com.example.service.IKeyMapInputCallback;
import android.view.MotionEvent;

interface IKeyMapShellService {
    void registerCallback(IKeyMapInputCallback callback);
    void startReader();
    void stopReader();
    boolean injectMotion(in MotionEvent event);
    String getDiagnostics();
    void destroy();
}
