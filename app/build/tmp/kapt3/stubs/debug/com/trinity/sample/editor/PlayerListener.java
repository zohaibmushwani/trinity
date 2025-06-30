package com.trinity.sample.editor;

import java.lang.System;

/**
 * Created by wlanjie on 2019-07-27
 */
@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u001a\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\t\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0002\b\u0002\bf\u0018\u00002\u00020\u0001J\b\u0010\u0002\u001a\u00020\u0003H&J\b\u0010\u0004\u001a\u00020\u0003H&J\u0010\u0010\u0005\u001a\u00020\u00062\u0006\u0010\u0007\u001a\u00020\u0003H&\u00a8\u0006\b"}, d2 = {"Lcom/trinity/sample/editor/PlayerListener;", "", "getCurrentDuration", "", "getDuration", "updateDuration", "", "duration", "app_debug"})
public abstract interface PlayerListener {
    
    public abstract long getCurrentDuration();
    
    public abstract long getDuration();
    
    public abstract void updateDuration(long duration);
}