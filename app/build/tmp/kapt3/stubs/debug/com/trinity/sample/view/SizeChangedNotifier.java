package com.trinity.sample.view;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0018\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\bf\u0018\u00002\u00020\u0001:\u0001\u0006J\u0010\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u0005H&\u00a8\u0006\u0007"}, d2 = {"Lcom/trinity/sample/view/SizeChangedNotifier;", "", "setOnSizeChangedListener", "", "listener", "Lcom/trinity/sample/view/SizeChangedNotifier$Listener;", "Listener", "app_debug"})
public abstract interface SizeChangedNotifier {
    
    public abstract void setOnSizeChangedListener(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.SizeChangedNotifier.Listener listener);
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u001e\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\b\n\u0002\b\u0004\bf\u0018\u00002\u00020\u0001J0\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u00052\u0006\u0010\u0006\u001a\u00020\u00072\u0006\u0010\b\u001a\u00020\u00072\u0006\u0010\t\u001a\u00020\u00072\u0006\u0010\n\u001a\u00020\u0007H&\u00a8\u0006\u000b"}, d2 = {"Lcom/trinity/sample/view/SizeChangedNotifier$Listener;", "", "onSizeChanged", "", "view", "Landroid/view/View;", "w", "", "h", "oldw", "oldh", "app_debug"})
    public static abstract interface Listener {
        
        public abstract void onSizeChanged(@org.jetbrains.annotations.NotNull()
        android.view.View view, int w, int h, int oldw, int oldh);
    }
}