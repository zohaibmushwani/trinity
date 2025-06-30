package com.trinity.sample.adapter;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000Z\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\b\u0018\u00002\u00020\u0001:\u0004 !\"#B%\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u0012\u0006\u0010\u0006\u001a\u00020\u0007\u0012\u0006\u0010\b\u001a\u00020\t\u00a2\u0006\u0002\u0010\nJ\"\u0010\u0014\u001a\f\u0012\b\u0012\u00060\u0016R\u00020\u00000\u00152\u0006\u0010\u0017\u001a\u00020\u00072\u0006\u0010\u0018\u001a\u00020\tH\u0002J\b\u0010\u0019\u001a\u00020\u001aH\u0016J\u0012\u0010\u001b\u001a\u00020\u001c2\b\u0010\u001d\u001a\u0004\u0018\u00010\u0003H\u0014J\u0010\u0010\u001e\u001a\u00020\u001a2\b\u0010\u001f\u001a\u0004\u0018\u00010\u0013R\u0014\u0010\u000b\u001a\b\u0012\u0004\u0012\u00020\r0\fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\u000f0\fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0010\u001a\u0004\u0018\u00010\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\tX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0012\u001a\u0004\u0018\u00010\u0013X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006$"}, d2 = {"Lcom/trinity/sample/adapter/ColorViewHolder;", "Lcom/trinity/sample/adapter/ColorViewPagerAdapter$ViewHolder;", "mContext", "Landroid/content/Context;", "title", "", "mIsStroke", "", "mInitColor", "", "(Landroid/content/Context;Ljava/lang/String;ZI)V", "mColorDrawCache", "Landroid/util/SparseArray;", "Landroid/graphics/drawable/ColorDrawable;", "mGradientDrawCache", "Landroid/graphics/drawable/GradientDrawable;", "mGridView", "Landroid/widget/GridView;", "mItemClickListener", "Lcom/trinity/sample/adapter/ColorViewHolder$OnItemClickListener;", "initColors", "", "Lcom/trinity/sample/adapter/ColorViewHolder$ColorItem;", "stroke", "initColor", "onBindViewHolder", "", "onCreateView", "Landroid/view/View;", "context", "setItemClickListener", "itemClickListener", "ColorAdapter", "ColorItem", "ColorItemViewMediator", "OnItemClickListener", "app_debug"})
public final class ColorViewHolder extends com.trinity.sample.adapter.ColorViewPagerAdapter.ViewHolder {
    private android.widget.GridView mGridView;
    private com.trinity.sample.adapter.ColorViewHolder.OnItemClickListener mItemClickListener;
    private final android.util.SparseArray<android.graphics.drawable.GradientDrawable> mGradientDrawCache = null;
    private final android.util.SparseArray<android.graphics.drawable.ColorDrawable> mColorDrawCache = null;
    private final android.content.Context mContext = null;
    private final boolean mIsStroke = false;
    private final int mInitColor = 0;
    
    @org.jetbrains.annotations.NotNull()
    @java.lang.Override()
    protected android.view.View onCreateView(@org.jetbrains.annotations.Nullable()
    android.content.Context context) {
        return null;
    }
    
    @java.lang.Override()
    public void onBindViewHolder() {
    }
    
    private final java.util.List<com.trinity.sample.adapter.ColorViewHolder.ColorItem> initColors(boolean stroke, int initColor) {
        return null;
    }
    
    public final void setItemClickListener(@org.jetbrains.annotations.Nullable()
    com.trinity.sample.adapter.ColorViewHolder.OnItemClickListener itemClickListener) {
    }
    
    public ColorViewHolder(@org.jetbrains.annotations.NotNull()
    android.content.Context mContext, @org.jetbrains.annotations.NotNull()
    java.lang.String title, boolean mIsStroke, int mInitColor) {
        super(null, null);
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000B\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0010\t\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0010 \n\u0000\b\u0082\u0004\u0018\u00002\u00020\u0001B\u0005\u00a2\u0006\u0002\u0010\u0002J\b\u0010\u0007\u001a\u00020\bH\u0016J\u0014\u0010\t\u001a\u00060\u0005R\u00020\u00062\u0006\u0010\n\u001a\u00020\bH\u0016J\u0010\u0010\u000b\u001a\u00020\f2\u0006\u0010\n\u001a\u00020\bH\u0016J$\u0010\r\u001a\u0004\u0018\u00010\u000e2\u0006\u0010\n\u001a\u00020\b2\b\u0010\u000f\u001a\u0004\u0018\u00010\u000e2\u0006\u0010\u0010\u001a\u00020\u0011H\u0016J\u001a\u0010\u0012\u001a\u00020\u00132\u0012\u0010\u0014\u001a\u000e\u0012\b\u0012\u00060\u0005R\u00020\u0006\u0018\u00010\u0015R\u0018\u0010\u0003\u001a\f\u0012\b\u0012\u00060\u0005R\u00020\u00060\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0016"}, d2 = {"Lcom/trinity/sample/adapter/ColorViewHolder$ColorAdapter;", "Landroid/widget/BaseAdapter;", "(Lcom/trinity/sample/adapter/ColorViewHolder;)V", "list", "", "Lcom/trinity/sample/adapter/ColorViewHolder$ColorItem;", "Lcom/trinity/sample/adapter/ColorViewHolder;", "getCount", "", "getItem", "position", "getItemId", "", "getView", "Landroid/view/View;", "convertView", "parent", "Landroid/view/ViewGroup;", "setData", "", "data", "", "app_debug"})
    final class ColorAdapter extends android.widget.BaseAdapter {
        private java.util.List<com.trinity.sample.adapter.ColorViewHolder.ColorItem> list;
        
        public final void setData(@org.jetbrains.annotations.Nullable()
        java.util.List<com.trinity.sample.adapter.ColorViewHolder.ColorItem> data) {
        }
        
        @java.lang.Override()
        public int getCount() {
            return 0;
        }
        
        @org.jetbrains.annotations.NotNull()
        @java.lang.Override()
        public com.trinity.sample.adapter.ColorViewHolder.ColorItem getItem(int position) {
            return null;
        }
        
        @java.lang.Override()
        public long getItemId(int position) {
            return 0L;
        }
        
        @org.jetbrains.annotations.Nullable()
        @java.lang.Override()
        public android.view.View getView(int position, @org.jetbrains.annotations.Nullable()
        android.view.View convertView, @org.jetbrains.annotations.NotNull()
        android.view.ViewGroup parent) {
            return null;
        }
        
        public ColorAdapter() {
            super();
        }
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000D\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\b\u0082\u0004\u0018\u00002\u00020\u0001B\u000f\b\u0000\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\u001a\u0010\n\u001a\u00020\u00142\n\u0010\u0015\u001a\u00060\u0006R\u00020\u00072\u0006\u0010\u0016\u001a\u00020\u0017J\u0010\u0010\u0018\u001a\u00020\u00142\b\u0010\u0019\u001a\u0004\u0018\u00010\u001aJ\u000e\u0010\u001b\u001a\u00020\u00142\u0006\u0010\u001c\u001a\u00020\u0017R \u0010\u0005\u001a\b\u0018\u00010\u0006R\u00020\u0007X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\b\u0010\t\"\u0004\b\n\u0010\u000bR\u000e\u0010\f\u001a\u00020\rX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\u000fX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0019\u0010\u0010\u001a\n \u0011*\u0004\u0018\u00010\u000f0\u000f\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0012\u0010\u0013\u00a8\u0006\u001d"}, d2 = {"Lcom/trinity/sample/adapter/ColorViewHolder$ColorItemViewMediator;", "", "parent", "Landroid/view/ViewGroup;", "(Lcom/trinity/sample/adapter/ColorViewHolder;Landroid/view/ViewGroup;)V", "data", "Lcom/trinity/sample/adapter/ColorViewHolder$ColorItem;", "Lcom/trinity/sample/adapter/ColorViewHolder;", "getData", "()Lcom/trinity/sample/adapter/ColorViewHolder$ColorItem;", "setData", "(Lcom/trinity/sample/adapter/ColorViewHolder$ColorItem;)V", "mIvColor", "Landroid/widget/ImageView;", "select", "Landroid/view/View;", "view", "kotlin.jvm.PlatformType", "getView", "()Landroid/view/View;", "", "item", "isNone", "", "setListener", "listener", "Landroid/view/View$OnClickListener;", "setSelected", "selected", "app_debug"})
    final class ColorItemViewMediator {
        private final android.view.View view = null;
        @org.jetbrains.annotations.Nullable()
        private com.trinity.sample.adapter.ColorViewHolder.ColorItem data;
        private final android.widget.ImageView mIvColor = null;
        private final android.view.View select = null;
        
        public final android.view.View getView() {
            return null;
        }
        
        @org.jetbrains.annotations.Nullable()
        public final com.trinity.sample.adapter.ColorViewHolder.ColorItem getData() {
            return null;
        }
        
        public final void setData(@org.jetbrains.annotations.Nullable()
        com.trinity.sample.adapter.ColorViewHolder.ColorItem p0) {
        }
        
        public final void setListener(@org.jetbrains.annotations.Nullable()
        android.view.View.OnClickListener listener) {
        }
        
        public final void setSelected(boolean selected) {
        }
        
        public final void setData(@org.jetbrains.annotations.NotNull()
        com.trinity.sample.adapter.ColorViewHolder.ColorItem item, boolean isNone) {
        }
        
        public ColorItemViewMediator(@org.jetbrains.annotations.NotNull()
        android.view.ViewGroup parent) {
            super();
        }
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u001c\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0005\n\u0002\u0010\u000b\n\u0002\b\u0007\b\u0086\u0004\u0018\u00002\u00020\u0001B\u0005\u00a2\u0006\u0002\u0010\u0002R\u001a\u0010\u0003\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0005\u0010\u0006\"\u0004\b\u0007\u0010\bR\u001a\u0010\t\u001a\u00020\nX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\t\u0010\u000b\"\u0004\b\f\u0010\rR\u001a\u0010\u000e\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u000f\u0010\u0006\"\u0004\b\u0010\u0010\b\u00a8\u0006\u0011"}, d2 = {"Lcom/trinity/sample/adapter/ColorViewHolder$ColorItem;", "", "(Lcom/trinity/sample/adapter/ColorViewHolder;)V", "color", "", "getColor", "()I", "setColor", "(I)V", "isStroke", "", "()Z", "setStroke", "(Z)V", "strokeColor", "getStrokeColor", "setStrokeColor", "app_debug"})
    public final class ColorItem {
        private boolean isStroke;
        private int color;
        private int strokeColor;
        
        public final boolean isStroke() {
            return false;
        }
        
        public final void setStroke(boolean p0) {
        }
        
        public final int getColor() {
            return 0;
        }
        
        public final void setColor(int p0) {
        }
        
        public final int getStrokeColor() {
            return 0;
        }
        
        public final void setStrokeColor(int p0) {
        }
        
        public ColorItem() {
            super();
        }
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u001a\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\bf\u0018\u00002\u00020\u0001J\u0016\u0010\u0002\u001a\u00020\u00032\f\u0010\u0004\u001a\b\u0018\u00010\u0005R\u00020\u0006H&\u00a8\u0006\u0007"}, d2 = {"Lcom/trinity/sample/adapter/ColorViewHolder$OnItemClickListener;", "", "onItemClick", "", "item", "Lcom/trinity/sample/adapter/ColorViewHolder$ColorItem;", "Lcom/trinity/sample/adapter/ColorViewHolder;", "app_debug"})
    public static abstract interface OnItemClickListener {
        
        public abstract void onItemClick(@org.jetbrains.annotations.Nullable()
        com.trinity.sample.adapter.ColorViewHolder.ColorItem item);
    }
}