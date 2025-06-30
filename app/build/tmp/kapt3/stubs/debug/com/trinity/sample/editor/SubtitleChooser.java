package com.trinity.sample.editor;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000N\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\u0018\u00002\u00020\u0001:\u0001\u001cB\u000f\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004B\u0019\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u00a2\u0006\u0002\u0010\u0007B!\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u0012\u0006\u0010\b\u001a\u00020\t\u00a2\u0006\u0002\u0010\nJ\n\u0010\u0010\u001a\u0004\u0018\u00010\u0011H\u0016J\b\u0010\u0012\u001a\u00020\u0013H\u0016J\b\u0010\u0014\u001a\u00020\u0013H\u0002J\u0010\u0010\u0015\u001a\u00020\u00162\u0006\u0010\u0017\u001a\u00020\u0018H\u0016J\b\u0010\u0019\u001a\u00020\u0016H\u0016J\u000e\u0010\u001a\u001a\u00020\u00132\u0006\u0010\u001b\u001a\u00020\fR\u0010\u0010\u000b\u001a\u0004\u0018\u00010\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0016\u0010\r\u001a\n\u0012\u0004\u0012\u00020\u000f\u0018\u00010\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001d"}, d2 = {"Lcom/trinity/sample/editor/SubtitleChooser;", "Lcom/trinity/sample/editor/Chooser;", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "attrs", "Landroid/util/AttributeSet;", "(Landroid/content/Context;Landroid/util/AttributeSet;)V", "defStyleAttr", "", "(Landroid/content/Context;Landroid/util/AttributeSet;I)V", "mOnSubtitleItemClickListener", "Lcom/trinity/sample/editor/SubtitleChooser$OnSubtitleItemClickListener;", "mSubtitles", "", "Lcom/trinity/sample/entity/ResourceForm;", "getThumbContainer", "Landroid/widget/FrameLayout;", "init", "", "initResourceLocal", "isHostPaste", "", "paste", "Lcom/trinity/sample/view/PasteUISimpleImpl;", "isPlayerNeedZoom", "setOnSubtitleItemClickListener", "l", "OnSubtitleItemClickListener", "app_debug"})
public final class SubtitleChooser extends com.trinity.sample.editor.Chooser {
    private java.util.List<com.trinity.sample.entity.ResourceForm> mSubtitles;
    private com.trinity.sample.editor.SubtitleChooser.OnSubtitleItemClickListener mOnSubtitleItemClickListener;
    private java.util.HashMap _$_findViewCache;
    
    @java.lang.Override()
    public void init() {
    }
    
    private final void initResourceLocal() {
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
    public boolean isHostPaste(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.PasteUISimpleImpl paste) {
        return false;
    }
    
    public final void setOnSubtitleItemClickListener(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.editor.SubtitleChooser.OnSubtitleItemClickListener l) {
    }
    
    public SubtitleChooser(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super(null);
    }
    
    public SubtitleChooser(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs) {
        super(null);
    }
    
    public SubtitleChooser(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs, int defStyleAttr) {
        super(null);
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0016\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\bf\u0018\u00002\u00020\u0001J\u0010\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u0005H&\u00a8\u0006\u0006"}, d2 = {"Lcom/trinity/sample/editor/SubtitleChooser$OnSubtitleItemClickListener;", "", "onSubtitleItemClick", "", "info", "Lcom/trinity/sample/entity/SubtitleInfo;", "app_debug"})
    public static abstract interface OnSubtitleItemClickListener {
        
        public abstract void onSubtitleItemClick(@org.jetbrains.annotations.NotNull()
        com.trinity.sample.entity.SubtitleInfo info);
    }
}