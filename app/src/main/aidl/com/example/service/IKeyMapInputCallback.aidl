package com.example.service;

interface IKeyMapInputCallback {
    void onKeyEvent(String keyLabel, boolean isDown);
    void onMouseDelta(int dx, int dy);
    void onMouseWheel(int delta);
    void onStatusChanged(boolean active, int deviceCount, String lastError);
}
