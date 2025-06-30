package com.trinity.sample.view.foucs;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000$\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\bf\u0018\u00002\u00020\u0001J \u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u00052\u0006\u0010\u0006\u001a\u00020\u00072\u0006\u0010\b\u001a\u00020\tH&J\u0018\u0010\n\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u00052\u0006\u0010\b\u001a\u00020\tH&\u00a8\u0006\u000b"}, d2 = {"Lcom/trinity/sample/view/foucs/AutoFocusMarker;", "Lcom/trinity/sample/view/foucs/Marker;", "onAutoFocusEnd", "", "trigger", "Lcom/trinity/sample/view/foucs/AutoFocusTrigger;", "successful", "", "point", "Landroid/graphics/PointF;", "onAutoFocusStart", "app_debug"})
public abstract interface AutoFocusMarker extends com.trinity.sample.view.foucs.Marker {
    
    public abstract void onAutoFocusStart(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.foucs.AutoFocusTrigger trigger, @org.jetbrains.annotations.NotNull()
    android.graphics.PointF point);
    
    public abstract void onAutoFocusEnd(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.foucs.AutoFocusTrigger trigger, boolean successful, @org.jetbrains.annotations.NotNull()
    android.graphics.PointF point);
}