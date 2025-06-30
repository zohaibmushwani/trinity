package com.trinity.sample.view.foucs;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000H\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u0011\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0002\u0018\u0000 \u00182\u00020\u0001:\u0001\u0018B\u000f\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004B\u0019\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u00a2\u0006\u0002\u0010\u0007B!\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u0012\u0006\u0010\b\u001a\u00020\t\u00a2\u0006\u0002\u0010\nJ!\u0010\u000e\u001a\u00020\u000f2\u0006\u0010\u0010\u001a\u00020\t2\f\u0010\u0011\u001a\b\u0012\u0004\u0012\u00020\u00130\u0012\u00a2\u0006\u0002\u0010\u0014J\u0018\u0010\u0015\u001a\u00020\u000f2\u0006\u0010\u0010\u001a\u00020\t2\b\u0010\u0016\u001a\u0004\u0018\u00010\u0017R\u001c\u0010\u000b\u001a\u000e\u0012\u0004\u0012\u00020\t\u0012\u0004\u0012\u00020\r0\f8\u0002X\u0083\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0019"}, d2 = {"Lcom/trinity/sample/view/foucs/MarkerLayout;", "Landroid/widget/FrameLayout;", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "attrs", "Landroid/util/AttributeSet;", "(Landroid/content/Context;Landroid/util/AttributeSet;)V", "defStyleAttr", "", "(Landroid/content/Context;Landroid/util/AttributeSet;I)V", "mViews", "Ljava/util/HashMap;", "Landroid/view/View;", "onEvent", "", "type", "points", "", "Landroid/graphics/PointF;", "(I[Landroid/graphics/PointF;)V", "onMarker", "marker", "Lcom/trinity/sample/view/foucs/Marker;", "Companion", "app_debug"})
public final class MarkerLayout extends android.widget.FrameLayout {
    @android.annotation.SuppressLint(value = {"UseSparseArrays"})
    private final java.util.HashMap<java.lang.Integer, android.view.View> mViews = null;
    public static final int TYPE_AUTOFOCUS = 1;
    public static final com.trinity.sample.view.foucs.MarkerLayout.Companion Companion = null;
    private java.util.HashMap _$_findViewCache;
    
    /**
     * Notifies that a new marker was added, possibly replacing another one.
     * @param type the marker type
     * @param marker the marker
     */
    public final void onMarker(int type, @org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.foucs.Marker marker) {
    }
    
    /**
     * The event that should trigger the drawing is about to be dispatched to
     * markers. If we have a valid View, cancel any animations on it and reposition
     * it.
     * @param type the event type
     * @param points the position
     */
    public final void onEvent(int type, @org.jetbrains.annotations.NotNull()
    android.graphics.PointF[] points) {
    }
    
    public MarkerLayout(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super(null);
    }
    
    public MarkerLayout(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs) {
        super(null);
    }
    
    public MarkerLayout(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs, int defStyleAttr) {
        super(null);
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0012\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0000\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0005"}, d2 = {"Lcom/trinity/sample/view/foucs/MarkerLayout$Companion;", "", "()V", "TYPE_AUTOFOCUS", "", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}