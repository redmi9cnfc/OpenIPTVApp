package com.kraftplay.openiptv.auto;

import android.view.Surface;

interface ICompanionBridge {
    void attachSurface(in Surface surface, int width, int height, int density);
    void detachSurface();
    void dispatchClick(float x, float y);
    void dispatchScroll(float currentX, float currentY);
    void dispatchTouchEvent(int action, float x, float y, long eventTime);
}
