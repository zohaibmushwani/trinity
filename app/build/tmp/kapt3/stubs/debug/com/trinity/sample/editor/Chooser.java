package com.trinity.sample.editor;

import java.lang.System;

/**
 * Created by wlanjie on 2019-07-24
 */
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000H\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0004\b&\u0018\u00002\u00020\u0001B\u000f\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004B\u0019\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u00a2\u0006\u0002\u0010\u0007B!\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u0012\u0006\u0010\b\u001a\u00020\t\u00a2\u0006\u0002\u0010\nJ\u000e\u0010\u0012\u001a\u00020\u00132\u0006\u0010\u0014\u001a\u00020\rJ\u0006\u0010\u0015\u001a\u00020\tJ\u0006\u0010\u0016\u001a\u00020\u0017J\n\u0010\u0018\u001a\u0004\u0018\u00010\u0001H\u0016J\b\u0010\u0019\u001a\u00020\u0013H&J\u0010\u0010\u001a\u001a\u00020\u001b2\u0006\u0010\u001c\u001a\u00020\u001dH\u0016J\b\u0010\u001e\u001a\u00020\u001bH&J\u0006\u0010\u001f\u001a\u00020\u0013J\u0006\u0010 \u001a\u00020\u0013R\u0010\u0010\u000b\u001a\u0004\u0018\u00010\u0001X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u001c\u0010\f\u001a\u0004\u0018\u00010\rX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u000e\u0010\u000f\"\u0004\b\u0010\u0010\u0011\u00a8\u0006!"}, d2 = {"Lcom/trinity/sample/editor/Chooser;", "Landroid/widget/FrameLayout;", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "attrs", "Landroid/util/AttributeSet;", "(Landroid/content/Context;Landroid/util/AttributeSet;)V", "defStyleAttr", "", "(Landroid/content/Context;Landroid/util/AttributeSet;I)V", "mThumbContainer", "mThumbLineBar", "Lcom/trinity/sample/view/OverlayThumbLineBar;", "getMThumbLineBar", "()Lcom/trinity/sample/view/OverlayThumbLineBar;", "setMThumbLineBar", "(Lcom/trinity/sample/view/OverlayThumbLineBar;)V", "addThumbView", "", "bar", "getCalculateHeight", "getEditorPage", "Lcom/trinity/sample/editor/EditorPage;", "getThumbContainer", "init", "isHostPaste", "", "paste", "Lcom/trinity/sample/view/PasteUISimpleImpl;", "isPlayerNeedZoom", "onRemove", "removeOwn", "app_debug"})
public abstract class Chooser extends android.widget.FrameLayout {
    private android.widget.FrameLayout mThumbContainer;
    @org.jetbrains.annotations.Nullable()
    private com.trinity.sample.view.OverlayThumbLineBar mThumbLineBar;
    private java.util.HashMap _$_findViewCache;
    
    @org.jetbrains.annotations.Nullable()
    protected final com.trinity.sample.view.OverlayThumbLineBar getMThumbLineBar() {
        return null;
    }
    
    protected final void setMThumbLineBar(@org.jetbrains.annotations.Nullable()
    com.trinity.sample.view.OverlayThumbLineBar p0) {
    }
    
    public abstract void init();
    
    @org.jetbrains.annotations.Nullable()
    public android.widget.FrameLayout getThumbContainer() {
        return null;
    }
    
    public final int getCalculateHeight() {
        return 0;
    }
    
    public final void removeOwn() {
    }
    
    public final void onRemove() {
    }
    
    public final void addThumbView(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.OverlayThumbLineBar bar) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final com.trinity.sample.editor.EditorPage getEditorPage() {
        return null;
    }
    
    public abstract boolean isPlayerNeedZoom();
    
    public boolean isHostPaste(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.PasteUISimpleImpl paste) {
        return false;
    }
    
    public Chooser(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super(null);
    }
    
    public Chooser(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs) {
        super(null);
    }
    
    public Chooser(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs, int defStyleAttr) {
        super(null);
    }
}