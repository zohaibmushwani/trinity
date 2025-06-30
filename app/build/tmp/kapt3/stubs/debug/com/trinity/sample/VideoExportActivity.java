package com.trinity.sample;

import java.lang.System;

/**
 * Created by wlanjie on 2019-07-30
 */
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000>\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0010\u0007\n\u0000\u0018\u00002\u00020\u00012\u00020\u0002B\u0005\u00a2\u0006\u0002\u0010\u0003J\u0012\u0010\n\u001a\u00020\u000b2\b\u0010\f\u001a\u0004\u0018\u00010\rH\u0014J\b\u0010\u000e\u001a\u00020\u000bH\u0014J\b\u0010\u000f\u001a\u00020\u000bH\u0016J\b\u0010\u0010\u001a\u00020\u000bH\u0016J\u0010\u0010\u0011\u001a\u00020\u000b2\u0006\u0010\u0012\u001a\u00020\u0013H\u0016J\u0010\u0010\u0014\u001a\u00020\u000b2\u0006\u0010\u0015\u001a\u00020\u0016H\u0016R\u000e\u0010\u0004\u001a\u00020\u0005X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0007X\u0082.\u00a2\u0006\u0002\n\u0000R\u000e\u0010\b\u001a\u00020\tX\u0082.\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0017"}, d2 = {"Lcom/trinity/sample/VideoExportActivity;", "Landroidx/appcompat/app/AppCompatActivity;", "Lcom/trinity/listener/OnExportListener;", "()V", "mProgressBar", "Lcom/timqi/sectorprogressview/ColorfulRingProgressView;", "mVideoExport", "Lcom/trinity/editor/VideoExport;", "mVideoView", "Landroid/widget/VideoView;", "onCreate", "", "savedInstanceState", "Landroid/os/Bundle;", "onDestroy", "onExportCanceled", "onExportComplete", "onExportFailed", "error", "", "onExportProgress", "progress", "", "app_debug"})
public final class VideoExportActivity extends androidx.appcompat.app.AppCompatActivity implements com.trinity.listener.OnExportListener {
    private com.timqi.sectorprogressview.ColorfulRingProgressView mProgressBar;
    private android.widget.VideoView mVideoView;
    private com.trinity.editor.VideoExport mVideoExport;
    private java.util.HashMap _$_findViewCache;
    
    @java.lang.Override()
    protected void onCreate(@org.jetbrains.annotations.Nullable()
    android.os.Bundle savedInstanceState) {
    }
    
    @java.lang.Override()
    public void onExportProgress(float progress) {
    }
    
    @java.lang.Override()
    public void onExportFailed(int error) {
    }
    
    @java.lang.Override()
    public void onExportCanceled() {
    }
    
    @java.lang.Override()
    public void onExportComplete() {
    }
    
    @java.lang.Override()
    protected void onDestroy() {
    }
    
    public VideoExportActivity() {
        super();
    }
}