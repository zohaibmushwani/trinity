package com.trinity.sample.view;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000>\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\t\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0007\n\u0002\b\u0003\n\u0002\u0010\u0002\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\u0018\u00002\u00020\u0001:\u0001\u001cB\u0017\u0012\b\u0010\u0002\u001a\u0004\u0018\u00010\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u00a2\u0006\u0002\u0010\u0006J\u0006\u0010\u0011\u001a\u00020\u0012J\u000e\u0010\u0013\u001a\u00020\u00122\u0006\u0010\u0004\u001a\u00020\u0005J\u0006\u0010\u0014\u001a\u00020\u0012J\u0018\u0010\u0015\u001a\u00020\u00162\u0006\u0010\u0017\u001a\u00020\u00032\u0006\u0010\u0018\u001a\u00020\u0019H\u0017J\u000e\u0010\u001a\u001a\u00020\u00122\u0006\u0010\u001b\u001a\u00020\fR\u001a\u0010\u0004\u001a\u00020\u0005X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0007\u0010\b\"\u0004\b\t\u0010\nR\u0010\u0010\u000b\u001a\u0004\u0018\u00010\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0013\u0010\u0002\u001a\u0004\u0018\u00010\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u000f\u0010\u0010\u00a8\u0006\u001d"}, d2 = {"Lcom/trinity/sample/view/ThumbLineOverlayHandleView;", "Landroid/view/View$OnTouchListener;", "view", "Landroid/view/View;", "duration", "", "(Landroid/view/View;J)V", "getDuration", "()J", "setDuration", "(J)V", "mPositionChangeListener", "Lcom/trinity/sample/view/ThumbLineOverlayHandleView$OnPositionChangeListener;", "mStartX", "", "getView", "()Landroid/view/View;", "active", "", "changeDuration", "fix", "onTouch", "", "v", "event", "Landroid/view/MotionEvent;", "setPositionChangeListener", "positionChangeListener", "OnPositionChangeListener", "app_debug"})
public final class ThumbLineOverlayHandleView implements android.view.View.OnTouchListener {
    private long duration;
    private com.trinity.sample.view.ThumbLineOverlayHandleView.OnPositionChangeListener mPositionChangeListener;
    private float mStartX;
    @org.jetbrains.annotations.Nullable()
    private final android.view.View view = null;
    
    public final long getDuration() {
        return 0L;
    }
    
    public final void setDuration(long p0) {
    }
    
    @android.annotation.SuppressLint(value = {"ClickableViewAccessibility"})
    @java.lang.Override()
    public boolean onTouch(@org.jetbrains.annotations.NotNull()
    android.view.View v, @org.jetbrains.annotations.NotNull()
    android.view.MotionEvent event) {
        return false;
    }
    
    public final void setPositionChangeListener(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.ThumbLineOverlayHandleView.OnPositionChangeListener positionChangeListener) {
    }
    
    public final void active() {
    }
    
    public final void fix() {
    }
    
    public final void changeDuration(long duration) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final android.view.View getView() {
        return null;
    }
    
    public ThumbLineOverlayHandleView(@org.jetbrains.annotations.Nullable()
    android.view.View view, long duration) {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0018\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u0007\n\u0000\bf\u0018\u00002\u00020\u0001J\b\u0010\u0002\u001a\u00020\u0003H&J\u0010\u0010\u0004\u001a\u00020\u00032\u0006\u0010\u0005\u001a\u00020\u0006H&\u00a8\u0006\u0007"}, d2 = {"Lcom/trinity/sample/view/ThumbLineOverlayHandleView$OnPositionChangeListener;", "", "onChangeComplete", "", "onPositionChanged", "distance", "", "app_debug"})
    public static abstract interface OnPositionChangeListener {
        
        public abstract void onPositionChanged(float distance);
        
        public abstract void onChangeComplete();
    }
}