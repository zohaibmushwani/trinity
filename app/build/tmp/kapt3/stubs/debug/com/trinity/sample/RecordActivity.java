package com.trinity.sample;

import java.lang.System;

/**
 * Create by wlanjie on 2019/4/13-下午3:14
 */
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u00c2\u0001\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\b\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0011\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u0012\n\u0002\b\b\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\u0014\n\u0002\b\t\n\u0002\u0018\u0002\n\u0002\b\u0013\u0018\u0000 l2\u00020\u00012\u00020\u00022\u00020\u00032\u00020\u00042\u00020\u00052\u00020\u0006:\u0001lB\u0005\u00a2\u0006\u0002\u0010\u0007J\u0006\u00105\u001a\u000206J\u0010\u00107\u001a\u0002062\u0006\u00108\u001a\u000209H\u0002J\u0018\u0010:\u001a\u0002062\u0006\u0010;\u001a\u00020\u001e2\u0006\u0010<\u001a\u00020=H\u0016J\u0010\u0010>\u001a\u0002062\u0006\u0010<\u001a\u00020=H\u0016J(\u0010?\u001a\u0002062\u0006\u0010@\u001a\u00020A2\u0006\u0010B\u001a\u00020\t2\u0006\u0010C\u001a\u00020\t2\u0006\u0010D\u001a\u00020\tH\u0016J\b\u0010E\u001a\u000206H\u0002J\b\u0010F\u001a\u000206H\u0016J\b\u0010G\u001a\u000206H\u0016J\u0012\u0010H\u001a\u0002062\b\u0010I\u001a\u0004\u0018\u00010JH\u0015J\b\u0010K\u001a\u000206H\u0014J\b\u0010L\u001a\u000206H\u0016J*\u0010M\u001a\u00020\t2\u0006\u0010N\u001a\u00020\t2\u0006\u0010B\u001a\u00020\t2\u0006\u0010C\u001a\u00020\t2\b\u0010O\u001a\u0004\u0018\u00010PH\u0016J\u0014\u0010Q\u001a\u0002062\f\u0010R\u001a\b\u0012\u0004\u0012\u00020(0\'J\b\u0010S\u001a\u000206H\u0014J\u0018\u0010T\u001a\u0002062\u0006\u0010U\u001a\u00020\t2\u0006\u0010V\u001a\u00020\tH\u0016J\b\u0010W\u001a\u000206H\u0014J\u0018\u0010X\u001a\u0002062\u0006\u0010Y\u001a\u00020Z2\u0006\u0010[\u001a\u00020/H\u0016J\b\u0010\\\u001a\u000206H\u0016J\b\u0010]\u001a\u000206H\u0016J\b\u0010^\u001a\u000206H\u0016J\b\u0010_\u001a\u000206H\u0002J\u000e\u0010`\u001a\u0002062\u0006\u0010a\u001a\u00020/J\u0012\u0010b\u001a\u0002062\b\u0010c\u001a\u0004\u0018\u00010/H\u0002J\b\u0010d\u001a\u000206H\u0002J\b\u0010e\u001a\u000206H\u0002J\b\u0010f\u001a\u000206H\u0002J\b\u0010g\u001a\u000206H\u0002J\b\u0010h\u001a\u000206H\u0002J\b\u0010i\u001a\u000206H\u0002J\b\u0010j\u001a\u000206H\u0002J\b\u0010k\u001a\u000206H\u0002R\u000e\u0010\b\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u000bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\f\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000e\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000f\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0011\u001a\u00020\u0012X\u0082.\u00a2\u0006\u0002\n\u0000R\u0016\u0010\u0013\u001a\b\u0012\u0004\u0012\u00020\t0\u0014X\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\u0015R\u000e\u0010\u0016\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0016\u0010\u0017\u001a\b\u0012\u0004\u0012\u00020\u00180\u0014X\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\u0019R\u000e\u0010\u001a\u001a\u00020\u001bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001c\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001d\u001a\u00020\u001eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u001f\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010 \u001a\u00020!X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010\"\u001a\u00020#X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010$\u001a\u00020%X\u0082.\u00a2\u0006\u0002\n\u0000R\u0014\u0010&\u001a\b\u0012\u0004\u0012\u00020(0\'X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010)\u001a\u00020\u001eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010*\u001a\u00020+X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010,\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0014\u0010-\u001a\b\u0012\u0004\u0012\u00020\t0\'X\u0082\u0004\u00a2\u0006\u0002\n\u0000R\u000e\u0010.\u001a\u00020/X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u00100\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u00101\u001a\u000202X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u00103\u001a\u00020\u0012X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u00104\u001a\u00020\tX\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006m"}, d2 = {"Lcom/trinity/sample/RecordActivity;", "Landroidx/appcompat/app/AppCompatActivity;", "Lcom/trinity/OnRecordingListener;", "Lcom/trinity/listener/OnRenderListener;", "Lcom/trinity/sample/view/RecordButton$OnGestureListener;", "Landroid/content/SharedPreferences$OnSharedPreferenceChangeListener;", "Lcom/trinity/camera/CameraCallback;", "()V", "mAudioBitRate", "", "mAutoFocusMarker", "Lcom/trinity/sample/view/foucs/DefaultAutoFocusMarker;", "mBeautyId", "mChannels", "mCurrentRecordDuration", "mCurrentRecordProgress", "mFilterId", "mFlash", "Landroid/widget/ImageView;", "mFlashImage", "", "[Ljava/lang/Integer;", "mFlashIndex", "mFlashModes", "Lcom/trinity/camera/Flash;", "[Lcom/trinity/camera/Flash;", "mFrame", "Lcom/trinity/core/Frame;", "mFrameRate", "mHardwareEncode", "", "mIdentifyId", "mInsideBottomSheet", "Landroid/widget/FrameLayout;", "mLineView", "Lcom/trinity/sample/view/LineProgressView;", "mMarkerLayout", "Lcom/trinity/sample/view/foucs/MarkerLayout;", "mMedias", "", "Lcom/trinity/sample/entity/MediaItem;", "mPermissionDenied", "mRecord", "Lcom/trinity/record/TrinityRecord;", "mRecordDuration", "mRecordDurations", "mRecordResolution", "", "mSampleRate", "mSpeed", "Lcom/trinity/record/Speed;", "mSwitchCamera", "mVideoBitRate", "closeBottomSheet", "", "deleteFile", "view", "Landroid/view/View;", "dispatchOnFocusEnd", "success", "where", "Landroid/graphics/PointF;", "dispatchOnFocusStart", "dispatchOnPreviewCallback", "data", "", "width", "height", "orientation", "flash", "onBackPressed", "onClick", "onCreate", "savedInstanceState", "Landroid/os/Bundle;", "onDestroy", "onDown", "onDrawFrame", "textureId", "matrix", "", "onMediaResult", "medias", "onPause", "onRecording", "currentTime", "duration", "onResume", "onSharedPreferenceChanged", "sharedPreferences", "Landroid/content/SharedPreferences;", "key", "onSurfaceCreated", "onSurfaceDestroy", "onUp", "setFrame", "setMusic", "music", "setPreviewResolution", "resolution", "setRate", "showBeauty", "showEffect", "showFilter", "showMedia", "showMusic", "showSetting", "switchCamera", "Companion", "app_debug"})
public final class RecordActivity extends androidx.appcompat.app.AppCompatActivity implements com.trinity.OnRecordingListener, com.trinity.listener.OnRenderListener, com.trinity.sample.view.RecordButton.OnGestureListener, android.content.SharedPreferences.OnSharedPreferenceChangeListener, com.trinity.camera.CameraCallback {
    private com.trinity.record.TrinityRecord mRecord;
    private com.trinity.sample.view.LineProgressView mLineView;
    private android.widget.ImageView mSwitchCamera;
    private android.widget.ImageView mFlash;
    private android.widget.FrameLayout mInsideBottomSheet;
    private com.trinity.sample.view.foucs.MarkerLayout mMarkerLayout;
    private final com.trinity.camera.Flash[] mFlashModes = null;
    private final java.lang.Integer[] mFlashImage = null;
    private int mFlashIndex;
    private final java.util.List<com.trinity.sample.entity.MediaItem> mMedias = null;
    private final java.util.List<java.lang.Integer> mRecordDurations = null;
    private int mCurrentRecordProgress;
    private int mCurrentRecordDuration;
    private boolean mHardwareEncode;
    private com.trinity.core.Frame mFrame;
    private java.lang.String mRecordResolution;
    private int mFrameRate;
    private int mChannels;
    private int mSampleRate;
    private int mVideoBitRate;
    private int mAudioBitRate;
    private int mRecordDuration;
    private com.trinity.sample.view.foucs.DefaultAutoFocusMarker mAutoFocusMarker;
    private boolean mPermissionDenied;
    private com.trinity.record.Speed mSpeed;
    private int mFilterId;
    private int mBeautyId;
    private int mIdentifyId;
    private static final java.lang.String SETTING_TAG = "setting_tag";
    private static final java.lang.String MUSIC_TAG = "music_tag";
    private static final java.lang.String MEDIA_TAG = "media_tag";
    private static final java.lang.String FILTER_TAG = "filter_tag";
    private static final java.lang.String BEAUTY_TAG = "beauty_tag";
    private static final java.lang.String EFFECT_TAG = "effect_tag";
    public static final com.trinity.sample.RecordActivity.Companion Companion = null;
    private java.util.HashMap _$_findViewCache;
    
    @android.annotation.SuppressLint(value = {"ClickableViewAccessibility"})
    @java.lang.Override()
    protected void onCreate(@org.jetbrains.annotations.Nullable()
    android.os.Bundle savedInstanceState) {
    }
    
    @java.lang.Override()
    public void dispatchOnFocusStart(@org.jetbrains.annotations.NotNull()
    android.graphics.PointF where) {
    }
    
    @java.lang.Override()
    public void dispatchOnFocusEnd(boolean success, @org.jetbrains.annotations.NotNull()
    android.graphics.PointF where) {
    }
    
    @java.lang.Override()
    public void dispatchOnPreviewCallback(@org.jetbrains.annotations.NotNull()
    byte[] data, int width, int height, int orientation) {
    }
    
    private final void setFrame() {
    }
    
    public final void onMediaResult(@org.jetbrains.annotations.NotNull()
    java.util.List<com.trinity.sample.entity.MediaItem> medias) {
    }
    
    private final void showEffect() {
    }
    
    private final void showBeauty() {
    }
    
    private final void showFilter() {
    }
    
    private final void showMedia() {
    }
    
    private final void showMusic() {
    }
    
    public final void closeBottomSheet() {
    }
    
    private final void showSetting() {
    }
    
    private final void setRate() {
    }
    
    private final void switchCamera() {
    }
    
    private final void flash() {
    }
    
    private final void deleteFile(android.view.View view) {
    }
    
    @java.lang.Override()
    public void onDown() {
    }
    
    @java.lang.Override()
    public void onUp() {
    }
    
    public final void setMusic(@org.jetbrains.annotations.NotNull()
    java.lang.String music) {
    }
    
    @java.lang.Override()
    public void onClick() {
    }
    
    @java.lang.Override()
    public void onRecording(int currentTime, int duration) {
    }
    
    @java.lang.Override()
    protected void onResume() {
    }
    
    @java.lang.Override()
    protected void onPause() {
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
    
    @java.lang.Override()
    public void onSharedPreferenceChanged(@org.jetbrains.annotations.NotNull()
    android.content.SharedPreferences sharedPreferences, @org.jetbrains.annotations.NotNull()
    java.lang.String key) {
    }
    
    private final void setPreviewResolution(java.lang.String resolution) {
    }
    
    @java.lang.Override()
    public void onBackPressed() {
    }
    
    public RecordActivity() {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0014\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0002\b\u0006\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0007\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\t\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\n"}, d2 = {"Lcom/trinity/sample/RecordActivity$Companion;", "", "()V", "BEAUTY_TAG", "", "EFFECT_TAG", "FILTER_TAG", "MEDIA_TAG", "MUSIC_TAG", "SETTING_TAG", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}