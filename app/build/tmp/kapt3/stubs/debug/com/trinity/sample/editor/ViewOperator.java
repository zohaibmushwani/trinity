package com.trinity.sample.editor;

import java.lang.System;

/**
 * Created by wlanjie on 2019-07-24
 */
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000P\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\b\n\u0002\b\b\n\u0002\u0010\u0007\n\u0002\b\u0004\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\n\u0018\u00002\u00020\u0001:\u0001-B5\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\u0006\u0010\u0004\u001a\u00020\u0005\u0012\u0006\u0010\u0006\u001a\u00020\u0007\u0012\u0006\u0010\b\u001a\u00020\u0007\u0012\u0006\u0010\t\u001a\u00020\u0007\u0012\u0006\u0010\n\u001a\u00020\u0007\u00a2\u0006\u0002\u0010\u000bJ\b\u0010\u001d\u001a\u0004\u0018\u00010\u000fJ\u000e\u0010\u001e\u001a\u00020\u001f2\u0006\u0010 \u001a\u00020!J\u0006\u0010\"\u001a\u00020\u001fJ\u0006\u0010#\u001a\u00020$J\u000e\u0010%\u001a\u00020\u001f2\u0006\u0010&\u001a\u00020\rJ\u000e\u0010\'\u001a\u00020\u001f2\u0006\u0010(\u001a\u00020\u000fJ\u0010\u0010)\u001a\u00020\u001f2\u0006\u0010*\u001a\u00020\u0007H\u0002J\u0010\u0010+\u001a\u00020\u001f2\u0006\u0010*\u001a\u00020\u0007H\u0002J\u0010\u0010,\u001a\u00020\u001f2\u0006\u0010*\u001a\u00020\u0007H\u0002R\u000e\u0010\b\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u0010\u0010\f\u001a\u0004\u0018\u00010\rX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u000e\u001a\u0004\u0018\u00010\u000fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0012\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0013\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0014\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0015\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0016\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0017\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0018\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0019\u001a\u00020\u001aX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001b\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001c\u001a\u00020\u0011X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0002\u001a\u00020\u0003X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082\u0004\u00a2\u0006\u0002\n\u0000\u00a8\u0006."}, d2 = {"Lcom/trinity/sample/editor/ViewOperator;", "", "rootView", "Landroid/widget/RelativeLayout;", "titleView", "Landroid/view/ViewGroup;", "playerView", "Landroid/view/View;", "bottomMenuView", "pasterContainerView", "playerButton", "(Landroid/widget/RelativeLayout;Landroid/view/ViewGroup;Landroid/view/View;Landroid/view/View;Landroid/view/View;Landroid/view/View;)V", "mAnimatorListener", "Lcom/trinity/sample/editor/ViewOperator$AnimatorListener;", "mBottomView", "Lcom/trinity/sample/editor/Chooser;", "mBottomViewHeight", "", "mConfirmViewHeight", "mMoveLength", "mPlayerButtonMarginBottom", "mPlayerHeight", "mPlayerViewMarginTop", "mPlayerWidth", "mRootViewHeight", "mScaleSize", "", "mTranslationY", "mTranslationYMax", "getBottomView", "hideBottomEditorView", "", "page", "Lcom/trinity/sample/editor/EditorPage;", "hideBottomView", "isBottomViewShow", "", "setAnimatorListener", "l", "showBottomView", "bottomView", "startAnimOnTop", "view", "startAnimY", "startDisappearAnimY", "AnimatorListener", "app_debug"})
public final class ViewOperator {
    private com.trinity.sample.editor.Chooser mBottomView;
    private int mPlayerButtonMarginBottom;
    private int mPlayerViewMarginTop;
    private int mRootViewHeight;
    private int mPlayerWidth;
    private int mPlayerHeight;
    private int mBottomViewHeight;
    private int mConfirmViewHeight;
    private int mMoveLength;
    private int mTranslationY;
    private int mTranslationYMax;
    private float mScaleSize;
    private com.trinity.sample.editor.ViewOperator.AnimatorListener mAnimatorListener;
    private final android.widget.RelativeLayout rootView = null;
    private final android.view.ViewGroup titleView = null;
    private final android.view.View playerView = null;
    private final android.view.View bottomMenuView = null;
    private final android.view.View pasterContainerView = null;
    private final android.view.View playerButton = null;
    
    public final void showBottomView(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.editor.Chooser bottomView) {
    }
    
    public final void hideBottomView() {
    }
    
    public final void hideBottomEditorView(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.editor.EditorPage page) {
    }
    
    public final boolean isBottomViewShow() {
        return false;
    }
    
    @org.jetbrains.annotations.Nullable()
    public final com.trinity.sample.editor.Chooser getBottomView() {
        return null;
    }
    
    private final void startDisappearAnimY(android.view.View view) {
    }
    
    private final void startAnimY(android.view.View view) {
    }
    
    private final void startAnimOnTop(android.view.View view) {
    }
    
    public final void setAnimatorListener(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.editor.ViewOperator.AnimatorListener l) {
    }
    
    public ViewOperator(@org.jetbrains.annotations.NotNull()
    android.widget.RelativeLayout rootView, @org.jetbrains.annotations.NotNull()
    android.view.ViewGroup titleView, @org.jetbrains.annotations.NotNull()
    android.view.View playerView, @org.jetbrains.annotations.NotNull()
    android.view.View bottomMenuView, @org.jetbrains.annotations.NotNull()
    android.view.View pasterContainerView, @org.jetbrains.annotations.NotNull()
    android.view.View playerButton) {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0012\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\bf\u0018\u00002\u00020\u0001J\b\u0010\u0002\u001a\u00020\u0003H&J\b\u0010\u0004\u001a\u00020\u0003H&\u00a8\u0006\u0005"}, d2 = {"Lcom/trinity/sample/editor/ViewOperator$AnimatorListener;", "", "onHideAnimationEnd", "", "onShowAnimationEnd", "app_debug"})
    public static abstract interface AnimatorListener {
        
        public abstract void onShowAnimationEnd();
        
        public abstract void onHideAnimationEnd();
    }
}