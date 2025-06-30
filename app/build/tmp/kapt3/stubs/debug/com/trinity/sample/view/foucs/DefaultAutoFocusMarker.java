package com.trinity.sample.view.foucs;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000V\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u0007\n\u0002\b\u0002\n\u0002\u0010\t\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\u0018\u00002\u00020\u0001B\u0005\u00a2\u0006\u0002\u0010\u0002J<\u0010\u0006\u001a\u00020\u00072\b\u0010\b\u001a\u0004\u0018\u00010\u00042\u0006\u0010\t\u001a\u00020\n2\u0006\u0010\u000b\u001a\u00020\n2\u0006\u0010\f\u001a\u00020\r2\u0006\u0010\u000e\u001a\u00020\r2\b\u0010\u000f\u001a\u0004\u0018\u00010\u0010H\u0002J\u001a\u0010\u0011\u001a\u0004\u0018\u00010\u00042\u0006\u0010\u0012\u001a\u00020\u00132\u0006\u0010\u0014\u001a\u00020\u0015H\u0016J \u0010\u0016\u001a\u00020\u00072\u0006\u0010\u0017\u001a\u00020\u00182\u0006\u0010\u0019\u001a\u00020\u001a2\u0006\u0010\u001b\u001a\u00020\u001cH\u0016J\u0018\u0010\u001d\u001a\u00020\u00072\u0006\u0010\u0017\u001a\u00020\u00182\u0006\u0010\u001b\u001a\u00020\u001cH\u0016R\u0010\u0010\u0003\u001a\u0004\u0018\u00010\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0005\u001a\u0004\u0018\u00010\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001e"}, d2 = {"Lcom/trinity/sample/view/foucs/DefaultAutoFocusMarker;", "Lcom/trinity/sample/view/foucs/AutoFocusMarker;", "()V", "mContainer", "Landroid/view/View;", "mFill", "animate", "", "view", "scale", "", "alpha", "duration", "", "delay", "listener", "Landroid/animation/Animator$AnimatorListener;", "onAttach", "context", "Landroid/content/Context;", "container", "Landroid/view/ViewGroup;", "onAutoFocusEnd", "trigger", "Lcom/trinity/sample/view/foucs/AutoFocusTrigger;", "successful", "", "point", "Landroid/graphics/PointF;", "onAutoFocusStart", "app_debug"})
public final class DefaultAutoFocusMarker implements com.trinity.sample.view.foucs.AutoFocusMarker {
    private android.view.View mContainer;
    private android.view.View mFill;
    
    @org.jetbrains.annotations.Nullable()
    @java.lang.Override()
    public android.view.View onAttach(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    android.view.ViewGroup container) {
        return null;
    }
    
    @java.lang.Override()
    public void onAutoFocusStart(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.foucs.AutoFocusTrigger trigger, @org.jetbrains.annotations.NotNull()
    android.graphics.PointF point) {
    }
    
    @java.lang.Override()
    public void onAutoFocusEnd(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.foucs.AutoFocusTrigger trigger, boolean successful, @org.jetbrains.annotations.NotNull()
    android.graphics.PointF point) {
    }
    
    private final void animate(android.view.View view, float scale, float alpha, long duration, long delay, android.animation.Animator.AnimatorListener listener) {
    }
    
    public DefaultAutoFocusMarker() {
        super();
    }
}