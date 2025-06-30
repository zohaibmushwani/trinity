package com.trinity.sample.editor;

import java.lang.System;

/**
 * Created by wlanjie on 2019-07-26
 */
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000T\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0000\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\u0018\u00002\u00020\u00012\u00020\u00022\u00020\u0003:\u0001\u001fB\r\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u00a2\u0006\u0002\u0010\u0006J\n\u0010\r\u001a\u0004\u0018\u00010\fH\u0016J\b\u0010\u000e\u001a\u00020\u000fH\u0016J\b\u0010\u0010\u001a\u00020\u0011H\u0016J\u0012\u0010\u0012\u001a\u00020\u000f2\b\u0010\u0013\u001a\u0004\u0018\u00010\u0014H\u0016J\u0012\u0010\u0015\u001a\u00020\u000f2\b\u0010\u0013\u001a\u0004\u0018\u00010\u0014H\u0016J\u0012\u0010\u0016\u001a\u00020\u000f2\b\u0010\u0013\u001a\u0004\u0018\u00010\u0014H\u0016J \u0010\u0017\u001a\u00020\u000f2\u0006\u0010\u0018\u001a\u00020\u00192\u0006\u0010\u001a\u001a\u00020\u00192\u0006\u0010\u001b\u001a\u00020\u001cH\u0016J\u000e\u0010\u001d\u001a\u00020\u000f2\u0006\u0010\u001e\u001a\u00020\bR\u0010\u0010\u0007\u001a\u0004\u0018\u00010\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\nX\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\fX\u0082.\u00a2\u0006\u0002\n\u0000\u00a8\u0006 "}, d2 = {"Lcom/trinity/sample/editor/EffectChooser;", "Lcom/trinity/sample/editor/Chooser;", "Lcom/trinity/sample/adapter/EffectAdapter$OnItemTouchListener;", "Lcom/google/android/material/tabs/TabLayout$OnTabSelectedListener;", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "mOnEffectTouchListener", "Lcom/trinity/sample/listener/OnEffectTouchListener;", "mRecyclerView", "Landroidx/recyclerview/widget/RecyclerView;", "mThumbnailContainer", "Landroid/widget/FrameLayout;", "getThumbContainer", "init", "", "isPlayerNeedZoom", "", "onTabReselected", "tab", "Lcom/google/android/material/tabs/TabLayout$Tab;", "onTabSelected", "onTabUnselected", "onTouchEvent", "event", "", "position", "effect", "Lcom/trinity/sample/entity/Effect;", "setOnEffectTouchListener", "l", "PagerAdapter", "app_debug"})
public final class EffectChooser extends com.trinity.sample.editor.Chooser implements com.trinity.sample.adapter.EffectAdapter.OnItemTouchListener, com.google.android.material.tabs.TabLayout.OnTabSelectedListener {
    private androidx.recyclerview.widget.RecyclerView mRecyclerView;
    private android.widget.FrameLayout mThumbnailContainer;
    private com.trinity.sample.listener.OnEffectTouchListener mOnEffectTouchListener;
    private java.util.HashMap _$_findViewCache;
    
    @java.lang.Override()
    public void init() {
    }
    
    @java.lang.Override()
    public boolean isPlayerNeedZoom() {
        return false;
    }
    
    @org.jetbrains.annotations.Nullable()
    @java.lang.Override()
    public android.widget.FrameLayout getThumbContainer() {
        return null;
    }
    
    @java.lang.Override()
    public void onTouchEvent(int event, int position, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.Effect effect) {
    }
    
    public final void setOnEffectTouchListener(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.listener.OnEffectTouchListener l) {
    }
    
    @java.lang.Override()
    public void onTabReselected(@org.jetbrains.annotations.Nullable()
    com.google.android.material.tabs.TabLayout.Tab tab) {
    }
    
    @java.lang.Override()
    public void onTabUnselected(@org.jetbrains.annotations.Nullable()
    com.google.android.material.tabs.TabLayout.Tab tab) {
    }
    
    @java.lang.Override()
    public void onTabSelected(@org.jetbrains.annotations.Nullable()
    com.google.android.material.tabs.TabLayout.Tab tab) {
    }
    
    public EffectChooser(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super(null);
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000@\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0011\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\r\n\u0000\u0018\u00002\u00020\u0001B\u001d\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u0012\u0006\u0010\u0006\u001a\u00020\u0007\u00a2\u0006\u0002\u0010\bJ\b\u0010\u0010\u001a\u00020\u000eH\u0016J\u0010\u0010\u0011\u001a\u00020\u00122\u0006\u0010\u0013\u001a\u00020\u000eH\u0016J\u0012\u0010\u0014\u001a\u0004\u0018\u00010\u00152\u0006\u0010\u0013\u001a\u00020\u000eH\u0016R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0016\u0010\t\u001a\b\u0012\u0004\u0012\u00020\u000b0\nX\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\fR\u0016\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u000e0\nX\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\u000f\u00a8\u0006\u0016"}, d2 = {"Lcom/trinity/sample/editor/EffectChooser$PagerAdapter;", "Landroidx/fragment/app/FragmentPagerAdapter;", "context", "Landroid/content/Context;", "listener", "Lcom/trinity/sample/adapter/EffectAdapter$OnItemTouchListener;", "fragmentManager", "Landroidx/fragment/app/FragmentManager;", "(Landroid/content/Context;Lcom/trinity/sample/adapter/EffectAdapter$OnItemTouchListener;Landroidx/fragment/app/FragmentManager;)V", "mContent", "", "", "[Ljava/lang/String;", "mPageTitle", "", "[Ljava/lang/Integer;", "getCount", "getItem", "Landroidx/fragment/app/Fragment;", "position", "getPageTitle", "", "app_debug"})
    public static final class PagerAdapter extends androidx.fragment.app.FragmentPagerAdapter {
        private final java.lang.Integer[] mPageTitle = null;
        private final java.lang.String[] mContent = null;
        private final android.content.Context context = null;
        private final com.trinity.sample.adapter.EffectAdapter.OnItemTouchListener listener = null;
        
        @org.jetbrains.annotations.NotNull()
        @java.lang.Override()
        public androidx.fragment.app.Fragment getItem(int position) {
            return null;
        }
        
        @java.lang.Override()
        public int getCount() {
            return 0;
        }
        
        @org.jetbrains.annotations.Nullable()
        @java.lang.Override()
        public java.lang.CharSequence getPageTitle(int position) {
            return null;
        }
        
        public PagerAdapter(@org.jetbrains.annotations.NotNull()
        android.content.Context context, @org.jetbrains.annotations.NotNull()
        com.trinity.sample.adapter.EffectAdapter.OnItemTouchListener listener, @org.jetbrains.annotations.NotNull()
        androidx.fragment.app.FragmentManager fragmentManager) {
            super(null);
        }
    }
}