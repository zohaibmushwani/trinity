package com.trinity.sample.view;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000r\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\t\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\b\n\u0002\b\u0006\n\u0002\u0010\u0007\n\u0002\b\u000b\n\u0002\u0010\u0011\n\u0002\b\u0004\u0018\u0000 62\u00020\u0001:\u00016B\u0019\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\n\b\u0002\u0010\u0004\u001a\u0004\u0018\u00010\u0005\u00a2\u0006\u0002\u0010\u0006JB\u0010\n\u001a\u00020\t2\u0006\u0010\u000b\u001a\u00020\f2\u0006\u0010\r\u001a\u00020\f2\u0006\u0010\u000e\u001a\u00020\u000f2\u0006\u0010\u0010\u001a\u00020\f2\u0006\u0010\u0011\u001a\u00020\u00122\u0006\u0010\u0013\u001a\u00020\u00142\n\b\u0002\u0010\u0015\u001a\u0004\u0018\u00010\u0016J,\u0010\u0017\u001a\u00020\u00182\b\u0010\u0019\u001a\u0004\u0018\u00010\u001a2\b\u0010\u001b\u001a\u0004\u0018\u00010\u001c2\b\u0010\u001d\u001a\u0004\u0018\u00010\t2\u0006\u0010\u001e\u001a\u00020\u0012J\u0017\u0010\u001f\u001a\u00020 2\b\u0010\u001b\u001a\u0004\u0018\u00010\u001cH\u0000\u00a2\u0006\u0002\b!J\u0017\u0010\"\u001a\u00020 2\b\u0010\u001b\u001a\u0004\u0018\u00010\u001cH\u0000\u00a2\u0006\u0002\b#J\u0006\u0010$\u001a\u00020\u0018J\u0015\u0010%\u001a\u00020\f2\u0006\u0010&\u001a\u00020\'H\u0000\u00a2\u0006\u0002\b(J\u0015\u0010)\u001a\u00020 2\u0006\u0010\r\u001a\u00020\fH\u0000\u00a2\u0006\u0002\b*J\u0018\u0010+\u001a\u00020\u00182\u0006\u0010,\u001a\u00020 2\u0006\u0010-\u001a\u00020 H\u0014J\u0010\u0010.\u001a\u00020\u00182\u0006\u0010/\u001a\u00020 H\u0014J\u0010\u00100\u001a\u00020\u00182\b\u0010\u001d\u001a\u0004\u0018\u00010\tJ\u001f\u00101\u001a\u00020\u00182\u0012\u00102\u001a\n\u0012\u0006\b\u0001\u0012\u00020\u001403\"\u00020\u0014\u00a2\u0006\u0002\u00104J\u0010\u00105\u001a\u00020\u00182\b\u0010\u0013\u001a\u0004\u0018\u00010\u0014R\u0014\u0010\u0007\u001a\b\u0012\u0004\u0012\u00020\t0\bX\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u00067"}, d2 = {"Lcom/trinity/sample/view/OverlayThumbLineBar;", "Lcom/trinity/sample/view/ThumbLineBar;", "context", "Landroid/content/Context;", "attrs", "Landroid/util/AttributeSet;", "(Landroid/content/Context;Landroid/util/AttributeSet;)V", "mOverlayList", "Ljava/util/ArrayList;", "Lcom/trinity/sample/view/ThumbLineOverlay;", "addOverlay", "time", "", "duration", "view", "Lcom/trinity/sample/view/ThumbLineOverlay$ThumbLineOverlayView;", "minDuration", "isInvert", "", "uiEditorPage", "Lcom/trinity/sample/editor/EditorPage;", "listener", "Lcom/trinity/sample/view/ThumbLineOverlay$OnSelectedDurationChangeListener;", "addOverlayView", "", "overlayView", "Landroid/view/View;", "tailView", "Lcom/trinity/sample/view/ThumbLineOverlayHandleView;", "overlay", "isIvert", "calculateTailViewInvertPosition", "", "calculateTailViewInvertPosition$app_debug", "calculateTailViewPosition", "calculateTailViewPosition$app_debug", "clearOverlay", "distance2Duration", "distance", "", "distance2Duration$app_debug", "duration2Distance", "duration2Distance$app_debug", "onRecyclerViewScroll", "dx", "dy", "onRecyclerViewScrollStateChanged", "newState", "removeOverlay", "removeOverlayByPages", "uiEditorPages", "", "([Lcom/trinity/sample/editor/EditorPage;)V", "showOverlay", "Companion", "app_debug"})
public final class OverlayThumbLineBar extends com.trinity.sample.view.ThumbLineBar {
    private final java.util.ArrayList<com.trinity.sample.view.ThumbLineOverlay> mOverlayList = null;
    private static final java.lang.String TAG = null;
    public static final com.trinity.sample.view.OverlayThumbLineBar.Companion Companion = null;
    private java.util.HashMap _$_findViewCache;
    
    /**
     * 添加overlay
     *
     * @param overlayView overlayView
     * @param tailView    tailView
     * @param overlay     overlay
     */
    public final void addOverlayView(@org.jetbrains.annotations.Nullable()
    android.view.View overlayView, @org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.ThumbLineOverlayHandleView tailView, @org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.ThumbLineOverlay overlay, boolean isIvert) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.trinity.sample.view.ThumbLineOverlay addOverlay(long time, long duration, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.ThumbLineOverlay.ThumbLineOverlayView view, long minDuration, boolean isInvert, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.editor.EditorPage uiEditorPage, @org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.ThumbLineOverlay.OnSelectedDurationChangeListener listener) {
        return null;
    }
    
    /**
     * 实现和recyclerView的同步滑动
     * @param dx x的位移量
     * @param dy y的位移量
     */
    @java.lang.Override()
    protected void onRecyclerViewScroll(int dx, int dy) {
    }
    
    /**
     * 实现和recyclerView的同步滑动
     */
    @java.lang.Override()
    protected void onRecyclerViewScrollStateChanged(int newState) {
    }
    
    /**
     * 计算overlay尾部view左面的margin值
     * @param tailView view
     * @return int 单位sp
     */
    public final int calculateTailViewPosition$app_debug(@org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.ThumbLineOverlayHandleView tailView) {
        return 0;
    }
    
    /**
     * 计算在倒放时overlay尾部view右边的margin值
     * @param tailView view
     * @return 单位sp
     */
    public final int calculateTailViewInvertPosition$app_debug(@org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.ThumbLineOverlayHandleView tailView) {
        return 0;
    }
    
    /**
     * 时间转为尺寸
     *
     * @param duration 时长
     * @return 尺寸 pixel
     */
    public final int duration2Distance$app_debug(long duration) {
        return 0;
    }
    
    /**
     * 尺寸转为时间
     *
     * @param distance 尺寸 pixel
     * @return long duration
     */
    public final long distance2Duration$app_debug(float distance) {
        return 0L;
    }
    
    /**
     * 清除指定
     */
    public final void removeOverlay(@org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.ThumbLineOverlay overlay) {
    }
    
    public final void removeOverlayByPages(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.editor.EditorPage... uiEditorPages) {
    }
    
    /**
     * 显示指定的overlay
     * @param uiEditorPage UIEditorPage
     */
    public final void showOverlay(@org.jetbrains.annotations.Nullable()
    com.trinity.sample.editor.EditorPage uiEditorPage) {
    }
    
    public final void clearOverlay() {
    }
    
    public OverlayThumbLineBar(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs) {
        super(null);
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0012\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0000\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0005"}, d2 = {"Lcom/trinity/sample/view/OverlayThumbLineBar$Companion;", "", "()V", "TAG", "", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}