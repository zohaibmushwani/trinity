package com.trinity.sample.view;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000>\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0005\n\u0002\u0010\t\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0000\n\u0002\u0010\u0007\n\u0002\b\u000e\n\u0002\u0010\u000b\n\u0002\b\r\n\u0002\u0018\u0002\n\u0002\b\u0002\bf\u0018\u00002\u00020\u0001J\b\u0010\u0002\u001a\u00020\u0003H&J\b\u0010\u0004\u001a\u00020\u0005H&J\b\u0010\u0006\u001a\u00020\u0003H&J\b\u0010\u0007\u001a\u00020\u0003H&J\b\u0010\b\u001a\u00020\u0003H&J\b\u0010\t\u001a\u00020\u0003H&J\b\u0010\n\u001a\u00020\u000bH&J\b\u0010\f\u001a\u00020\u0003H&J\n\u0010\r\u001a\u0004\u0018\u00010\u000eH&J\b\u0010\u000f\u001a\u00020\u0010H&J\b\u0010\u0011\u001a\u00020\u000bH&J\n\u0010\u0012\u001a\u0004\u0018\u00010\u000eH&J\b\u0010\u0013\u001a\u00020\u0003H&J\b\u0010\u0014\u001a\u00020\u0003H&J\b\u0010\u0015\u001a\u00020\u0003H&J\b\u0010\u0016\u001a\u00020\u0010H&J\b\u0010\u0017\u001a\u00020\u0003H&J\b\u0010\u0018\u001a\u00020\u0003H&J\b\u0010\u0019\u001a\u00020\u0003H&J\n\u0010\u001a\u001a\u0004\u0018\u00010\u000eH&J\b\u0010\u001b\u001a\u00020\u0003H&J\b\u0010\u001c\u001a\u00020\u0003H&J\b\u0010\u001d\u001a\u00020\u0003H&J\b\u0010\u001e\u001a\u00020\u001fH&J\b\u0010 \u001a\u00020\u001fH&J\b\u0010!\u001a\u00020\u001fH&J\b\u0010\"\u001a\u00020\u001fH&J\b\u0010#\u001a\u00020\u001fH&J\b\u0010$\u001a\u00020\u0003H&J\u0010\u0010%\u001a\u00020\u00052\u0006\u0010&\u001a\u00020\u001fH&J\u0010\u0010\'\u001a\u00020\u00052\u0006\u0010(\u001a\u00020\u000bH&J\u0010\u0010)\u001a\u00020\u00052\u0006\u0010*\u001a\u00020\u000bH&J\u0010\u0010+\u001a\u00020\u00052\u0006\u0010,\u001a\u00020-H&J\u0010\u0010.\u001a\u00020\u00052\u0006\u0010&\u001a\u00020\u001fH&\u00a8\u0006/"}, d2 = {"Lcom/trinity/sample/view/PasteController;", "", "editCompleted", "", "editStart", "", "getConfigTextColor", "getConfigTextStrokeColor", "getPasteCenterX", "getPasteCenterY", "getPasteDuration", "", "getPasteHeight", "getPasteIconPath", "", "getPasteRotation", "", "getPasteStartTime", "getPasteTextFont", "getPasteTextHeight", "getPasteTextOffsetX", "getPasteTextOffsetY", "getPasteTextRotation", "getPasteTextWidth", "getPasteType", "getPasteWidth", "getText", "getTextBgLabelColor", "getTextColor", "getTextStrokeColor", "isOnlyApplyUI", "", "isPasteExists", "isPasteMirrored", "isRevert", "isTextHasStroke", "removePaste", "setOnlyApplyUI", "var1", "setPasteDuration", "duration", "setPasteStartTime", "start", "setPasteView", "baseView", "Lcom/trinity/sample/view/PasteBaseView;", "setRevert", "app_debug"})
public abstract interface PasteController {
    
    public abstract void setPasteView(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.view.PasteBaseView baseView);
    
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.String getText();
    
    public abstract int getTextColor();
    
    public abstract int getConfigTextColor();
    
    public abstract int getConfigTextStrokeColor();
    
    public abstract int getTextStrokeColor();
    
    public abstract boolean isTextHasStroke();
    
    public abstract int getTextBgLabelColor();
    
    public abstract int getPasteCenterY();
    
    public abstract int getPasteCenterX();
    
    public abstract int getPasteWidth();
    
    public abstract int getPasteHeight();
    
    public abstract float getPasteRotation();
    
    public abstract int getPasteTextOffsetX();
    
    public abstract int getPasteTextOffsetY();
    
    public abstract int getPasteTextWidth();
    
    public abstract int getPasteTextHeight();
    
    public abstract float getPasteTextRotation();
    
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.String getPasteTextFont();
    
    public abstract void editStart();
    
    public abstract int editCompleted();
    
    public abstract int removePaste();
    
    public abstract boolean isPasteExists();
    
    public abstract void setPasteStartTime(long start);
    
    public abstract void setPasteDuration(long duration);
    
    public abstract long getPasteStartTime();
    
    public abstract long getPasteDuration();
    
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.String getPasteIconPath();
    
    public abstract int getPasteType();
    
    public abstract boolean isPasteMirrored();
    
    public abstract void setOnlyApplyUI(boolean var1);
    
    public abstract boolean isOnlyApplyUI();
    
    public abstract void setRevert(boolean var1);
    
    public abstract boolean isRevert();
}