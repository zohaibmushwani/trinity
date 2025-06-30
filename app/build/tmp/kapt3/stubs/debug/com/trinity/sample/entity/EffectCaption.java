package com.trinity.sample.entity;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u00008\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0005\n\u0002\u0010\t\n\u0002\b\u0014\n\u0002\u0010\u0007\n\u0002\b\u0005\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\u0010\u0010&\u001a\u00020\'2\u0006\u0010(\u001a\u00020)H\u0016J\b\u0010*\u001a\u00020\u0006H\u0016R\u001a\u0010\u0005\u001a\u00020\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0007\u0010\b\"\u0004\b\t\u0010\nR\u001a\u0010\u000b\u001a\u00020\fX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\r\u0010\u000e\"\u0004\b\u000f\u0010\u0010R\u001a\u0010\u0011\u001a\u00020\fX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0012\u0010\u000e\"\u0004\b\u0013\u0010\u0010R\u001a\u0010\u0014\u001a\u00020\fX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0015\u0010\u000e\"\u0004\b\u0016\u0010\u0010R\u001a\u0010\u0017\u001a\u00020\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0018\u0010\b\"\u0004\b\u0019\u0010\nR\u001a\u0010\u001a\u001a\u00020\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001b\u0010\b\"\u0004\b\u001c\u0010\nR\u001a\u0010\u001d\u001a\u00020\fX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001e\u0010\u000e\"\u0004\b\u001f\u0010\u0010R\u001a\u0010 \u001a\u00020!X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\"\u0010#\"\u0004\b$\u0010%\u00a8\u0006+"}, d2 = {"Lcom/trinity/sample/entity/EffectCaption;", "Lcom/trinity/sample/entity/EffectText;", "path", "", "(Ljava/lang/String;)V", "gifViewId", "", "getGifViewId", "()I", "setGifViewId", "(I)V", "preBegin", "", "getPreBegin", "()J", "setPreBegin", "(J)V", "preEnd", "getPreEnd", "setPreEnd", "textBegin", "getTextBegin", "setTextBegin", "textCenterX", "getTextCenterX", "setTextCenterX", "textCenterY", "getTextCenterY", "setTextCenterY", "textEnd", "getTextEnd", "setTextEnd", "textRotation", "", "getTextRotation", "()F", "setTextRotation", "(F)V", "copy", "", "base", "Lcom/trinity/sample/entity/EffectBase;", "getPasteType", "app_debug"})
public final class EffectCaption extends com.trinity.sample.entity.EffectText {
    private int gifViewId;
    private long textBegin;
    private long textEnd;
    private long preBegin;
    private long preEnd;
    private int textCenterX;
    private int textCenterY;
    private float textRotation;
    
    public final int getGifViewId() {
        return 0;
    }
    
    public final void setGifViewId(int p0) {
    }
    
    public final long getTextBegin() {
        return 0L;
    }
    
    public final void setTextBegin(long p0) {
    }
    
    public final long getTextEnd() {
        return 0L;
    }
    
    public final void setTextEnd(long p0) {
    }
    
    public final long getPreBegin() {
        return 0L;
    }
    
    public final void setPreBegin(long p0) {
    }
    
    public final long getPreEnd() {
        return 0L;
    }
    
    public final void setPreEnd(long p0) {
    }
    
    public final int getTextCenterX() {
        return 0;
    }
    
    public final void setTextCenterX(int p0) {
    }
    
    public final int getTextCenterY() {
        return 0;
    }
    
    public final void setTextCenterY(int p0) {
    }
    
    public final float getTextRotation() {
        return 0.0F;
    }
    
    public final void setTextRotation(float p0) {
    }
    
    @java.lang.Override()
    public int getPasteType() {
        return 0;
    }
    
    @java.lang.Override()
    public void copy(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.EffectBase base) {
    }
    
    public EffectCaption(@org.jetbrains.annotations.NotNull()
    java.lang.String path) {
        super(null);
    }
}