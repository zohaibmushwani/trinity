package com.trinity.sample;

import java.lang.System;

/**
 * Create by wlanjie on 2019/4/13-下午3:14
 */
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0088\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010%\n\u0002\u0010\u000e\n\u0002\u0010\b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\t\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\u0000\n\u0002\b\u0006\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0010\u0014\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u000f\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0006\u0018\u0000 r2\u00020\u00012\u00020\u00022\b\u0012\u0004\u0012\u00020\u00040\u00032\u00020\u00052\u00020\u00062\u00020\u00072\u00020\b:\u0001rB\u0005\u00a2\u0006\u0002\u0010\tJ\b\u0010@\u001a\u00020AH\u0002J\u0010\u0010B\u001a\u00020A2\u0006\u0010C\u001a\u00020DH\u0002J\b\u0010E\u001a\u00020AH\u0002J\u0006\u0010F\u001a\u00020AJ\b\u0010G\u001a\u00020.H\u0016J\b\u0010H\u001a\u00020.H\u0016J\u0016\u0010I\u001a\u00020A2\f\u0010J\u001a\b\u0012\u0004\u0012\u00020L0KH\u0002J\u0012\u0010M\u001a\u00020A2\b\u0010N\u001a\u0004\u0018\u00010OH\u0015J\b\u0010P\u001a\u00020AH\u0014J*\u0010Q\u001a\u00020\u000f2\u0006\u0010R\u001a\u00020\u000f2\u0006\u0010S\u001a\u00020\u000f2\u0006\u0010T\u001a\u00020\u000f2\b\u0010U\u001a\u0004\u0018\u00010VH\u0016J\u0018\u0010W\u001a\u00020A2\u0006\u0010X\u001a\u00020\u000f2\u0006\u0010Y\u001a\u00020ZH\u0016J\b\u0010[\u001a\u00020AH\u0016J\b\u0010\\\u001a\u00020AH\u0014J\b\u0010]\u001a\u00020AH\u0014J\b\u0010^\u001a\u00020AH\u0016J\b\u0010_\u001a\u00020AH\u0016J\b\u0010`\u001a\u00020AH\u0016J\u0010\u0010a\u001a\u00020A2\u0006\u0010b\u001a\u00020\u0004H\u0016J\u0010\u0010c\u001a\u00020A2\u0006\u0010b\u001a\u00020\u0004H\u0016J\u0010\u0010d\u001a\u00020A2\u0006\u0010b\u001a\u00020\u0004H\u0016J\u0010\u0010e\u001a\u00020A2\u0006\u0010f\u001a\u00020.H\u0016J\u0010\u0010g\u001a\u00020A2\u0006\u0010f\u001a\u00020.H\u0016J\u0010\u0010h\u001a\u00020A2\u0006\u0010i\u001a\u00020jH\u0002J\u0010\u0010k\u001a\u00020A2\u0006\u0010l\u001a\u00020mH\u0002J\u000e\u0010n\u001a\u00020A2\u0006\u0010o\u001a\u00020\u000eJ\b\u0010p\u001a\u00020AH\u0002J\u0010\u0010q\u001a\u00020A2\u0006\u0010f\u001a\u00020.H\u0016R\u000e\u0010\n\u001a\u00020\u000bX\u0082.\u00a2\u0006\u0002\n\u0000R\u001a\u0010\f\u001a\u000e\u0012\u0004\u0012\u00020\u000e\u0012\u0004\u0012\u00020\u000f0\rX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u0011X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0012\u001a\u00020\u0013X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0014\u001a\u00020\u0015X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0016\u001a\u0004\u0018\u00010\u0017X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010\u0018\u001a\u0004\u0018\u00010\u0019X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001a\u001a\u00020\u001bX\u0082.\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u001c\u001a\b\u0012\u0004\u0012\u00020\u001e0\u001dX\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001f\u001a\u00020\u000fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010 \u001a\u00020!X\u0082.\u00a2\u0006\u0002\n\u0000R\u0010\u0010\"\u001a\u0004\u0018\u00010#X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010$\u001a\u00020\u000fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010%\u001a\u00020&X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010\'\u001a\u00020(X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010)\u001a\u00020!X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010*\u001a\u00020+X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010,\u001a\u00020+X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010-\u001a\u00020.X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0010\u0010/\u001a\u0004\u0018\u000100X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u00101\u001a\u00020!X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u00102\u001a\u000203X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u00104\u001a\u000205X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u00106\u001a\u000207X\u0082.\u00a2\u0006\u0002\n\u0000R\u0010\u00108\u001a\u0004\u0018\u000109X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010:\u001a\u00020\u0015X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010;\u001a\u00020.X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010<\u001a\u00020=X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010>\u001a\u00020?X\u0082.\u00a2\u0006\u0002\n\u0000\u00a8\u0006s"}, d2 = {"Lcom/trinity/sample/EditorActivity;", "Landroidx/appcompat/app/AppCompatActivity;", "Lcom/trinity/sample/editor/ViewOperator$AnimatorListener;", "Lcom/trinity/sample/view/TabLayout$BaseOnTabSelectedListener;", "Lcom/trinity/sample/view/TabLayout$Tab;", "Lcom/trinity/sample/view/ThumbLineBar$OnBarSeekListener;", "Lcom/trinity/sample/editor/PlayerListener;", "Lcom/trinity/sample/listener/OnEffectTouchListener;", "Lcom/trinity/listener/OnRenderListener;", "()V", "mActionBar", "Landroid/widget/RelativeLayout;", "mActionIds", "", "", "", "mBottomLinear", "Landroid/widget/HorizontalScrollView;", "mBottomSheetLayout", "Landroidx/coordinatorlayout/widget/CoordinatorLayout;", "mCanAddAnimation", "", "mCurrentEditEffect", "Lcom/trinity/sample/view/PasteUISimpleImpl;", "mEffect", "Lcom/trinity/sample/editor/EffectChooser;", "mEffectController", "Lcom/trinity/sample/editor/EffectController;", "mEffects", "Ljava/util/LinkedList;", "Lcom/trinity/sample/entity/EffectInfo;", "mFilterId", "mInsideBottomSheet", "Landroid/widget/FrameLayout;", "mLutFilter", "Lcom/trinity/sample/editor/LutFilterChooser;", "mMusicId", "mOnGestureListener", "Landroid/view/GestureDetector$SimpleOnGestureListener;", "mPasteManager", "Lcom/trinity/sample/view/PasteManagerImpl;", "mPasterContainer", "mPauseImage", "Landroid/widget/ImageView;", "mPlayImage", "mStartTime", "", "mSubtitleChooser", "Lcom/trinity/sample/editor/SubtitleChooser;", "mSurfaceContainer", "mSurfaceView", "Landroid/view/SurfaceView;", "mTabLayout", "Lcom/trinity/sample/view/TabLayout;", "mThumbLineBar", "Lcom/trinity/sample/view/OverlayThumbLineBar;", "mThumbLineOverlayView", "Lcom/trinity/sample/view/ThumbLineOverlay$ThumbLineOverlayView;", "mUseInvert", "mVideoDuration", "mVideoEditor", "Lcom/trinity/editor/TrinityVideoEditor;", "mViewOperator", "Lcom/trinity/sample/editor/ViewOperator;", "addTabLayout", "", "bottomEvent", "param", "", "changePlayResource", "closeBottomSheet", "getCurrentDuration", "getDuration", "initThumbLineBar", "medias", "", "Lcom/trinity/sample/entity/MediaItem;", "onCreate", "savedInstanceState", "Landroid/os/Bundle;", "onDestroy", "onDrawFrame", "textureId", "width", "height", "matrix", "", "onEffectTouchEvent", "event", "effect", "Lcom/trinity/sample/entity/Effect;", "onHideAnimationEnd", "onPause", "onResume", "onShowAnimationEnd", "onSurfaceCreated", "onSurfaceDestroy", "onTabReselected", "tab", "onTabSelected", "onTabUnselected", "onThumbLineBarSeek", "duration", "onThumbLineBarSeekFinish", "setActiveIndex", "page", "Lcom/trinity/sample/editor/EditorPage;", "setFilter", "filter", "Lcom/trinity/sample/entity/Filter;", "setMusic", "path", "showMusic", "updateDuration", "Companion", "app_debug"})
public final class EditorActivity extends androidx.appcompat.app.AppCompatActivity implements com.trinity.sample.editor.ViewOperator.AnimatorListener, com.trinity.sample.view.TabLayout.BaseOnTabSelectedListener<com.trinity.sample.view.TabLayout.Tab>, com.trinity.sample.view.ThumbLineBar.OnBarSeekListener, com.trinity.sample.editor.PlayerListener, com.trinity.sample.listener.OnEffectTouchListener, com.trinity.listener.OnRenderListener {
    private android.widget.FrameLayout mSurfaceContainer;
    private android.view.SurfaceView mSurfaceView;
    private android.widget.FrameLayout mPasterContainer;
    private com.trinity.sample.view.TabLayout mTabLayout;
    private android.widget.HorizontalScrollView mBottomLinear;
    private android.widget.ImageView mPlayImage;
    private android.widget.ImageView mPauseImage;
    private com.trinity.sample.editor.ViewOperator mViewOperator;
    private android.widget.RelativeLayout mActionBar;
    private com.trinity.sample.view.OverlayThumbLineBar mThumbLineBar;
    private android.widget.FrameLayout mInsideBottomSheet;
    private androidx.coordinatorlayout.widget.CoordinatorLayout mBottomSheetLayout;
    private com.trinity.editor.TrinityVideoEditor mVideoEditor;
    private com.trinity.sample.editor.LutFilterChooser mLutFilter;
    private com.trinity.sample.editor.EffectChooser mEffect;
    private com.trinity.sample.editor.SubtitleChooser mSubtitleChooser;
    private boolean mUseInvert;
    private boolean mCanAddAnimation;
    private com.trinity.sample.view.ThumbLineOverlay.ThumbLineOverlayView mThumbLineOverlayView;
    private com.trinity.sample.editor.EffectController mEffectController;
    private final java.util.LinkedList<com.trinity.sample.entity.EffectInfo> mEffects = null;
    private long mStartTime;
    private final java.util.Map<java.lang.String, java.lang.Integer> mActionIds = null;
    private int mFilterId;
    private int mMusicId;
    private long mVideoDuration;
    private com.trinity.sample.view.PasteUISimpleImpl mCurrentEditEffect;
    private final com.trinity.sample.view.PasteManagerImpl mPasteManager = null;
    private final android.view.GestureDetector.SimpleOnGestureListener mOnGestureListener = null;
    private static final java.lang.String MUSIC_TAG = "music";
    private static final int USE_ANIMATION_REMAIN_TIME = 300000;
    public static final com.trinity.sample.EditorActivity.Companion Companion = null;
    private java.util.HashMap _$_findViewCache;
    
    @android.annotation.SuppressLint(value = {"ClickableViewAccessibility"})
    @java.lang.Override()
    protected void onCreate(@org.jetbrains.annotations.Nullable()
    android.os.Bundle savedInstanceState) {
    }
    
    private final void initThumbLineBar(java.util.List<com.trinity.sample.entity.MediaItem> medias) {
    }
    
    private final void changePlayResource() {
    }
    
    @java.lang.Override()
    public void onThumbLineBarSeek(long duration) {
    }
    
    @java.lang.Override()
    public void onThumbLineBarSeekFinish(long duration) {
    }
    
    @java.lang.Override()
    public long getCurrentDuration() {
        return 0L;
    }
    
    @java.lang.Override()
    public long getDuration() {
        return 0L;
    }
    
    @java.lang.Override()
    public void updateDuration(long duration) {
    }
    
    private final void addTabLayout() {
    }
    
    @java.lang.Override()
    public void onTabReselected(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.TabLayout.Tab tab) {
    }
    
    @java.lang.Override()
    public void onTabUnselected(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.TabLayout.Tab tab) {
    }
    
    @java.lang.Override()
    public void onTabSelected(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.TabLayout.Tab tab) {
    }
    
    private final void setActiveIndex(com.trinity.sample.editor.EditorPage page) {
    }
    
    @java.lang.Override()
    public void onEffectTouchEvent(int event, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.Effect effect) {
    }
    
    private final void bottomEvent(java.lang.Object param) {
    }
    
    @java.lang.Override()
    public void onShowAnimationEnd() {
    }
    
    @java.lang.Override()
    public void onHideAnimationEnd() {
    }
    
    public final void setMusic(@org.jetbrains.annotations.NotNull()
    java.lang.String path) {
    }
    
    public final void closeBottomSheet() {
    }
    
    private final void showMusic() {
    }
    
    private final void setFilter(com.trinity.sample.entity.Filter filter) {
    }
    
    @java.lang.Override()
    protected void onPause() {
    }
    
    @java.lang.Override()
    protected void onResume() {
    }
    
    @java.lang.Override()
    protected void onDestroy() {
    }
    
    @java.lang.Override()
    public void onSurfaceCreated() {
    }
    
    @java.lang.Override()
    public int onDrawFrame(int textureId, int width, int height, @org.jetbrains.annotations.Nullable()
    float[] matrix) {
        return 0;
    }
    
    @java.lang.Override()
    public void onSurfaceDestroy() {
    }
    
    public EditorActivity() {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0018\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\b\n\u0000\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0006X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0007"}, d2 = {"Lcom/trinity/sample/EditorActivity$Companion;", "", "()V", "MUSIC_TAG", "", "USE_ANIMATION_REMAIN_TIME", "", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}