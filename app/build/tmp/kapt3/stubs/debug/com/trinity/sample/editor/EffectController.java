package com.trinity.sample.editor;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000X\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0010\t\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0010\u0018\u0000 )2\u00020\u0001:\u0003)*+B\u0015\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u00a2\u0006\u0002\u0010\u0006J\b\u0010\u001b\u001a\u00020\u001cH\u0002J\u000e\u0010\u001d\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\tJ\u000e\u0010\u001f\u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\tJ\u000e\u0010 \u001a\u00020\u001c2\u0006\u0010\u001e\u001a\u00020\tJ\u0006\u0010!\u001a\u00020\u001cJ\u0006\u0010\"\u001a\u00020\u001cJ\b\u0010#\u001a\u00020\u001cH\u0002J\u0010\u0010$\u001a\u00020\u001c2\u0006\u0010%\u001a\u00020\tH\u0002J\u000e\u0010&\u001a\u00020\u001c2\u0006\u0010\'\u001a\u00020\u001aJ\b\u0010(\u001a\u00020\u001cH\u0002R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0007\u001a\b\u0012\u0004\u0012\u00020\t0\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0016\u0010\n\u001a\n\u0012\u0004\u0012\u00020\t\u0018\u00010\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u000b\u001a\b\u0012\u0004\u0012\u00020\f0\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0016\u0010\r\u001a\n\u0012\u0004\u0012\u00020\f\u0018\u00010\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u000e\u001a\u0004\u0018\u00010\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u000f\u001a\u0004\u0018\u00010\u0010X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\u0012X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0013\u001a\u00020\u0014X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0015\u001a\u00020\u0016X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0012\u0010\u0017\u001a\u00060\u0018R\u00020\u0000X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0019\u001a\u0004\u0018\u00010\u001aX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006,"}, d2 = {"Lcom/trinity/sample/editor/EffectController;", "", "context", "Landroid/content/Context;", "videoEditor", "Lcom/trinity/editor/TrinityVideoEditor;", "(Landroid/content/Context;Lcom/trinity/editor/TrinityVideoEditor;)V", "mAddedFilter", "Ljava/util/Stack;", "Lcom/trinity/sample/entity/Effect;", "mAddedFilterTemp", "mAddedOverlay", "Lcom/trinity/sample/view/ThumbLineOverlay;", "mAddedOverlayTemp", "mCurrOverlay", "mCurrOverlayView", "Lcom/trinity/sample/editor/EffectController$OverlayView;", "mInvert", "", "mLastStartTime", "", "mOverlayColor", "", "mOverlayHandler", "Lcom/trinity/sample/editor/EffectController$TimelineBarOverlayHandler;", "mThumbLineBar", "Lcom/trinity/sample/view/OverlayThumbLineBar;", "addOverlay", "", "onEventAnimationFilterClickUp", "info", "onEventAnimationFilterDelete", "onEventAnimationFilterLongClick", "onEventClearAnimationFilter", "onEventConfirmAnimationFilter", "removeOverlay", "selectOverlayColor", "ef", "setThumbLineBar", "thumbLineBar", "updateProgress", "Companion", "OverlayView", "TimelineBarOverlayHandler", "app_debug"})
public final class EffectController {
    private com.trinity.sample.view.OverlayThumbLineBar mThumbLineBar;
    private int mOverlayColor;
    private com.trinity.sample.editor.EffectController.TimelineBarOverlayHandler mOverlayHandler;
    private com.trinity.sample.editor.EffectController.OverlayView mCurrOverlayView;
    private final java.util.Stack<com.trinity.sample.entity.Effect> mAddedFilter = null;
    private java.util.Stack<com.trinity.sample.entity.Effect> mAddedFilterTemp;
    private final java.util.Stack<com.trinity.sample.view.ThumbLineOverlay> mAddedOverlay = null;
    private java.util.Stack<com.trinity.sample.view.ThumbLineOverlay> mAddedOverlayTemp;
    private com.trinity.sample.view.ThumbLineOverlay mCurrOverlay;
    private boolean mInvert;
    private long mLastStartTime;
    private final android.content.Context context = null;
    private final com.trinity.editor.TrinityVideoEditor videoEditor = null;
    private static final int MESSAGE_ADD_OVERLAY = 0;
    private static final int MESSAGE_UPDATE_PROGRESS = 1;
    private static final int MESSAGE_REMOVE_OVERLAY = 2;
    private static final int MESSAGE_STOP_TO_UPDATE_OVERLAY = 3;
    private static final int MESSAGE_CLEAR_ALL_ANIMATION_FILTER = 4;
    private static final int MESSAGE_RESTORE_ANIMATION_FILTER = 5;
    public static final com.trinity.sample.editor.EffectController.Companion Companion = null;
    
    public final void onEventAnimationFilterLongClick(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.Effect info) {
    }
    
    public final void onEventAnimationFilterClickUp(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.Effect info) {
    }
    
    public final void onEventAnimationFilterDelete(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.Effect info) {
    }
    
    public final void onEventClearAnimationFilter() {
    }
    
    public final void onEventConfirmAnimationFilter() {
    }
    
    private final void addOverlay() {
    }
    
    private final void updateProgress() {
    }
    
    private final void removeOverlay() {
    }
    
    public final void setThumbLineBar(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.OverlayThumbLineBar thumbLineBar) {
    }
    
    private final void selectOverlayColor(com.trinity.sample.entity.Effect ef) {
    }
    
    public EffectController(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    com.trinity.editor.TrinityVideoEditor videoEditor) {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u001e\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\b\u0086\u0004\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\u0010\u0010\u0005\u001a\u00020\u00062\u0006\u0010\u0007\u001a\u00020\bH\u0016\u00a8\u0006\t"}, d2 = {"Lcom/trinity/sample/editor/EffectController$TimelineBarOverlayHandler;", "Landroid/os/Handler;", "looper", "Landroid/os/Looper;", "(Lcom/trinity/sample/editor/EffectController;Landroid/os/Looper;)V", "handleMessage", "", "msg", "Landroid/os/Message;", "app_debug"})
    public final class TimelineBarOverlayHandler extends android.os.Handler {
        
        @java.lang.Override()
        public void handleMessage(@org.jetbrains.annotations.NotNull()
        android.os.Message msg) {
        }
        
        public TimelineBarOverlayHandler(@org.jetbrains.annotations.NotNull()
        android.os.Looper looper) {
            super();
        }
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000(\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0002\b\u0004\u0018\u00002\u00020\u0001B\u0015\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u00a2\u0006\u0002\u0010\u0006J\b\u0010\r\u001a\u00020\u000eH\u0016J\b\u0010\u000f\u001a\u00020\bH\u0016J\b\u0010\u0010\u001a\u00020\bH\u0016J\b\u0010\u0011\u001a\u00020\bH\u0016R\u000e\u0010\u0007\u001a\u00020\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0016\u0010\n\u001a\n \u000b*\u0004\u0018\u00010\b0\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0012"}, d2 = {"Lcom/trinity/sample/editor/EffectController$OverlayView;", "Lcom/trinity/sample/view/ThumbLineOverlay$ThumbLineOverlayView;", "context", "Landroid/content/Context;", "isInvert", "", "(Landroid/content/Context;Z)V", "mHeadView", "Landroid/view/View;", "mMiddleView", "mRootView", "kotlin.jvm.PlatformType", "mTailView", "getContainer", "Landroid/view/ViewGroup;", "getHeadView", "getMiddleView", "getTailView", "app_debug"})
    public static final class OverlayView implements com.trinity.sample.view.ThumbLineOverlay.ThumbLineOverlayView {
        private final android.view.View mMiddleView = null;
        private final android.view.View mHeadView = null;
        private final android.view.View mTailView = null;
        private final android.view.View mRootView = null;
        
        @org.jetbrains.annotations.NotNull()
        @java.lang.Override()
        public android.view.ViewGroup getContainer() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        @java.lang.Override()
        public android.view.View getHeadView() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        @java.lang.Override()
        public android.view.View getTailView() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        @java.lang.Override()
        public android.view.View getMiddleView() {
            return null;
        }
        
        public OverlayView(@org.jetbrains.annotations.NotNull()
        android.content.Context context, boolean isInvert) {
            super();
        }
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0014\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0006\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\n"}, d2 = {"Lcom/trinity/sample/editor/EffectController$Companion;", "", "()V", "MESSAGE_ADD_OVERLAY", "", "MESSAGE_CLEAR_ALL_ANIMATION_FILTER", "MESSAGE_REMOVE_OVERLAY", "MESSAGE_RESTORE_ANIMATION_FILTER", "MESSAGE_STOP_TO_UPDATE_OVERLAY", "MESSAGE_UPDATE_PROGRESS", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}