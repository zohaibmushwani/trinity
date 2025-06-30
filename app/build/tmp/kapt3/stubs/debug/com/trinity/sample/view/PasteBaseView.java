package com.trinity.sample.view;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000>\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0010\u0007\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\t\n\u0002\u0010\u000b\n\u0002\b\u0004\bf\u0018\u00002\u00020\u0001J\n\u0010\u0002\u001a\u0004\u0018\u00010\u0003H&J\b\u0010\u0004\u001a\u00020\u0005H&J\b\u0010\u0006\u001a\u00020\u0005H&J\b\u0010\u0007\u001a\u00020\u0005H&J\b\u0010\b\u001a\u00020\tH&J\n\u0010\n\u001a\u0004\u0018\u00010\u000bH&J\b\u0010\f\u001a\u00020\u0005H&J\b\u0010\r\u001a\u00020\u0005H&J\b\u0010\u000e\u001a\u00020\u0005H&J\b\u0010\u000f\u001a\u00020\tH&J\b\u0010\u0010\u001a\u00020\u0005H&J\n\u0010\u0011\u001a\u0004\u0018\u00010\u0012H&J\b\u0010\u0013\u001a\u00020\u0005H&J\n\u0010\u0014\u001a\u0004\u0018\u00010\u000bH&J\n\u0010\u0015\u001a\u0004\u0018\u00010\u0016H&J\b\u0010\u0017\u001a\u00020\u0005H&J\b\u0010\u0018\u001a\u00020\u0005H&J\b\u0010\u0019\u001a\u00020\u0005H&J\b\u0010\u001a\u001a\u00020\u0005H&J\b\u0010\u001b\u001a\u00020\u0005H&J\b\u0010\u001c\u001a\u00020\u0005H&J\b\u0010\u001d\u001a\u00020\u0005H&J\n\u0010\u001e\u001a\u0004\u0018\u00010\u0012H&J\b\u0010\u001f\u001a\u00020 H&J\b\u0010!\u001a\u00020 H&J\b\u0010\"\u001a\u00020 H&J\n\u0010#\u001a\u0004\u0018\u00010\u0003H&\u00a8\u0006$"}, d2 = {"Lcom/trinity/sample/view/PasteBaseView;", "", "getBackgroundBitmap", "Landroid/graphics/Bitmap;", "getPasteCenterX", "", "getPasteCenterY", "getPasteHeight", "getPasteRotation", "", "getPasteTextFont", "", "getPasteTextHeight", "getPasteTextOffsetX", "getPasteTextOffsetY", "getPasteTextRotation", "getPasteTextWidth", "getPasteView", "Landroid/view/View;", "getPasteWidth", "getText", "getTextAlign", "Landroid/text/Layout$Alignment;", "getTextBgLabelColor", "getTextColor", "getTextFixSize", "getTextMaxLines", "getTextPaddingX", "getTextPaddingY", "getTextStrokeColor", "getTextView", "isPasteMirrored", "", "isTextHasLabel", "isTextHasStroke", "transToImage", "app_debug"})
public abstract interface PasteBaseView {
    
    public abstract int getTextMaxLines();
    
    @org.jetbrains.annotations.Nullable()
    public abstract android.text.Layout.Alignment getTextAlign();
    
    public abstract int getTextPaddingX();
    
    public abstract int getTextPaddingY();
    
    public abstract int getTextFixSize();
    
    @org.jetbrains.annotations.Nullable()
    public abstract android.graphics.Bitmap getBackgroundBitmap();
    
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.String getText();
    
    public abstract int getTextColor();
    
    public abstract int getTextStrokeColor();
    
    public abstract boolean isTextHasStroke();
    
    public abstract boolean isTextHasLabel();
    
    public abstract int getTextBgLabelColor();
    
    public abstract int getPasteTextOffsetX();
    
    public abstract int getPasteTextOffsetY();
    
    public abstract int getPasteTextWidth();
    
    public abstract int getPasteTextHeight();
    
    public abstract float getPasteTextRotation();
    
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.String getPasteTextFont();
    
    public abstract int getPasteWidth();
    
    public abstract int getPasteHeight();
    
    public abstract int getPasteCenterY();
    
    public abstract int getPasteCenterX();
    
    public abstract float getPasteRotation();
    
    @org.jetbrains.annotations.Nullable()
    public abstract android.graphics.Bitmap transToImage();
    
    @org.jetbrains.annotations.Nullable()
    public abstract android.view.View getPasteView();
    
    @org.jetbrains.annotations.Nullable()
    public abstract android.view.View getTextView();
    
    public abstract boolean isPasteMirrored();
}