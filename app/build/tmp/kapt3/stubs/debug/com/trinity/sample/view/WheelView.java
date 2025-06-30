package com.trinity.sample.view;

import java.lang.System;

@kotlin.Suppress(names = {"DEPRECATION"})
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0094\u0001\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0005\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0015\n\u0002\b\u0005\n\u0002\u0010\u000e\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\u0007\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u000f\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\b\b\u0018\u0000 S2\u00020\u0001:\u0003STUB\u000f\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004B\u0019\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u00a2\u0006\u0002\u0010\u0007B!\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u0012\u0006\u0010\b\u001a\u00020\t\u00a2\u0006\u0002\u0010\nJ \u0010\'\u001a\u00020(2\u0006\u0010)\u001a\u00020!2\u0006\u0010*\u001a\u00020\t2\u0006\u0010+\u001a\u00020\tH\u0002J\u0010\u0010,\u001a\u00020\t2\u0006\u0010-\u001a\u00020.H\u0002J\u0010\u0010/\u001a\u0002002\u0006\u00101\u001a\u00020\tH\u0016J\u0010\u00102\u001a\u00020\t2\u0006\u00103\u001a\u000204H\u0002J\u0010\u00105\u001a\u0002002\u0006\u0010\u0002\u001a\u00020\u0003H\u0002J\b\u00106\u001a\u000200H\u0002J\b\u00107\u001a\u00020\u001bH\u0002J(\u00108\u001a\u0002002\u0006\u00109\u001a\u00020\t2\u0006\u0010:\u001a\u00020\t2\u0006\u0010;\u001a\u00020\t2\u0006\u0010<\u001a\u00020\tH\u0014J\b\u0010=\u001a\u000200H\u0002J(\u0010>\u001a\u0002002\u0006\u0010?\u001a\u00020\t2\u0006\u0010@\u001a\u00020\t2\u0006\u0010A\u001a\u00020\t2\u0006\u0010B\u001a\u00020\tH\u0014J\u0010\u0010C\u001a\u00020D2\u0006\u0010E\u001a\u00020FH\u0016J\u0010\u0010G\u001a\u0002002\u0006\u0010H\u001a\u00020\tH\u0002J\u0012\u0010I\u001a\u0002002\b\u0010J\u001a\u0004\u0018\u00010KH\u0016J\u0016\u0010L\u001a\u0002002\u000e\u0010M\u001a\n\u0012\u0004\u0012\u00020\u0010\u0018\u00010NJ\u000e\u0010O\u001a\u0002002\u0006\u0010\u0012\u001a\u00020\tJ\u000e\u0010P\u001a\u0002002\u0006\u00109\u001a\u00020\u0014J\u000e\u0010Q\u001a\u0002002\u0006\u0010*\u001a\u00020\tJ\u0006\u0010R\u001a\u000200R\u000e\u0010\u000b\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\u00100\u000fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0012\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0013\u001a\u0004\u0018\u00010\u0014X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0015\u001a\u0004\u0018\u00010\u0016X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0017\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0018\u001a\u0004\u0018\u00010\u0019X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001a\u001a\u00020\u001bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001c\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0011\u0010\u001d\u001a\u00020\t8F\u00a2\u0006\u0006\u001a\u0004\b\u001e\u0010\u001fR\u0011\u0010 \u001a\u00020!8F\u00a2\u0006\u0006\u001a\u0004\b\"\u0010#R\u000e\u0010$\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010%\u001a\u0004\u0018\u00010&X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006V"}, d2 = {"Lcom/trinity/sample/view/WheelView;", "Landroid/widget/ScrollView;", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "attrs", "Landroid/util/AttributeSet;", "(Landroid/content/Context;Landroid/util/AttributeSet;)V", "defStyle", "", "(Landroid/content/Context;Landroid/util/AttributeSet;I)V", "displayItemCount", "initialY", "itemHeight", "items", "", "Lcom/trinity/sample/view/WheelView$DataModel;", "newCheck", "offset", "onWheelViewListener", "Lcom/trinity/sample/view/WheelView$OnWheelViewListener;", "paint", "Landroid/graphics/Paint;", "scrollDirection", "scrollerTask", "Ljava/lang/Runnable;", "selectedAreaBorder", "", "selectedIndex", "seletedIndex", "getSeletedIndex", "()I", "seletedItem", "", "getSeletedItem", "()Ljava/lang/String;", "viewWidth", "views", "Landroid/widget/LinearLayout;", "createView", "Landroid/widget/TextView;", "item", "position", "count", "dip2px", "dpValue", "", "fling", "", "velocityY", "getViewMeasuredHeight", "view", "Landroid/view/View;", "init", "initData", "obtainSelectedAreaBorder", "onScrollChanged", "l", "t", "oldl", "oldt", "onSeletedCallBack", "onSizeChanged", "w", "h", "oldw", "oldh", "onTouchEvent", "", "ev", "Landroid/view/MotionEvent;", "refreshItemView", "y", "setBackgroundDrawable", "background", "Landroid/graphics/drawable/Drawable;", "setItems", "list", "", "setOffset", "setOnWheelViewListener", "setSelection", "startScrollerTask", "Companion", "DataModel", "OnWheelViewListener", "app_debug"})
public final class WheelView extends android.widget.ScrollView {
    private final java.util.List<com.trinity.sample.view.WheelView.DataModel> items = null;
    private android.widget.LinearLayout views;
    private int offset;
    private int displayItemCount;
    private int selectedIndex;
    private int initialY;
    private java.lang.Runnable scrollerTask;
    private int newCheck;
    private int itemHeight;
    private int[] selectedAreaBorder;
    private int scrollDirection;
    private android.graphics.Paint paint;
    private int viewWidth;
    private com.trinity.sample.view.WheelView.OnWheelViewListener onWheelViewListener;
    private static final int OFF_SET_DEFAULT = 1;
    private static final int SCROLL_DIRECTION_UP = 0;
    private static final int SCROLL_DIRECTION_DOWN = 1;
    public static final com.trinity.sample.view.WheelView.Companion Companion = null;
    private java.util.HashMap _$_findViewCache;
    
    public final void setOffset(int offset) {
    }
    
    public final void setItems(@org.jetbrains.annotations.Nullable()
    java.util.List<? extends com.trinity.sample.view.WheelView.DataModel> list) {
    }
    
    private final void init(android.content.Context context) {
    }
    
    public final void startScrollerTask() {
    }
    
    private final void initData() {
    }
    
    private final android.widget.TextView createView(java.lang.String item, int position, int count) {
        return null;
    }
    
    @java.lang.Override()
    protected void onScrollChanged(int l, int t, int oldl, int oldt) {
    }
    
    private final void refreshItemView(int y) {
    }
    
    /**
     * 获取选中区域的边界
     */
    private final int[] obtainSelectedAreaBorder() {
        return null;
    }
    
    @java.lang.Override()
    public void setBackgroundDrawable(@org.jetbrains.annotations.Nullable()
    android.graphics.drawable.Drawable background) {
    }
    
    @java.lang.Override()
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    }
    
    public final void setOnWheelViewListener(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.WheelView.OnWheelViewListener l) {
    }
    
    private final void onSeletedCallBack() {
    }
    
    public final void setSelection(int position) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getSeletedItem() {
        return null;
    }
    
    public final int getSeletedIndex() {
        return 0;
    }
    
    @java.lang.Override()
    public void fling(int velocityY) {
    }
    
    @java.lang.Override()
    public boolean onTouchEvent(@org.jetbrains.annotations.NotNull()
    android.view.MotionEvent ev) {
        return false;
    }
    
    private final int dip2px(float dpValue) {
        return 0;
    }
    
    private final int getViewMeasuredHeight(android.view.View view) {
        return 0;
    }
    
    public WheelView(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super(null);
    }
    
    public WheelView(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs) {
        super(null);
    }
    
    public WheelView(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs, int defStyle) {
        super(null);
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u001c\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0010\u000e\n\u0000\bf\u0018\u00002\u00020\u0001J\u001a\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u00052\b\u0010\u0006\u001a\u0004\u0018\u00010\u0007H&\u00a8\u0006\b"}, d2 = {"Lcom/trinity/sample/view/WheelView$OnWheelViewListener;", "", "onSelected", "", "selectedIndex", "", "item", "", "app_debug"})
    public static abstract interface OnWheelViewListener {
        
        public abstract void onSelected(int selectedIndex, @org.jetbrains.annotations.Nullable()
        java.lang.String item);
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0010\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u000e\n\u0000\bf\u0018\u00002\u00020\u0001J\b\u0010\u0002\u001a\u00020\u0003H&\u00a8\u0006\u0004"}, d2 = {"Lcom/trinity/sample/view/WheelView$DataModel;", "", "getText", "", "app_debug"})
    public static abstract interface DataModel {
        
        @org.jetbrains.annotations.NotNull()
        public abstract java.lang.String getText();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0014\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0003\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0007"}, d2 = {"Lcom/trinity/sample/view/WheelView$Companion;", "", "()V", "OFF_SET_DEFAULT", "", "SCROLL_DIRECTION_DOWN", "SCROLL_DIRECTION_UP", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}