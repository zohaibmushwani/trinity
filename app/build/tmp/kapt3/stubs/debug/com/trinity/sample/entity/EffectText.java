package com.trinity.sample.entity;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000H\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\t\n\u0002\u0010\b\n\u0002\b\u000b\n\u0002\u0010\u000b\n\u0002\b\b\n\u0002\u0018\u0002\n\u0002\b,\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0002\b\u0016\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\u0010\u0010Q\u001a\u00020R2\u0006\u0010S\u001a\u00020TH\u0016J\u0006\u0010U\u001a\u00020\u0003J\u0010\u0010V\u001a\u00020\u00032\u0006\u0010W\u001a\u00020XH\u0002J\b\u0010Y\u001a\u00020\u0010H\u0016R\u001c\u0010\u0005\u001a\u0004\u0018\u00010\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0007\u0010\b\"\u0004\b\t\u0010\nR\u001a\u0010\u000b\u001a\u00020\u0003X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\f\u0010\r\"\u0004\b\u000e\u0010\u0004R\u001a\u0010\u000f\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0011\u0010\u0012\"\u0004\b\u0013\u0010\u0014R\u001a\u0010\u0015\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0016\u0010\u0012\"\u0004\b\u0017\u0010\u0014R\u001a\u0010\u0018\u001a\u00020\u0003X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0019\u0010\r\"\u0004\b\u001a\u0010\u0004R\u001a\u0010\u001b\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001d\u0010\u001e\"\u0004\b\u001f\u0010 R\u001a\u0010!\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\"\u0010\u001e\"\u0004\b#\u0010 R\u001a\u0010$\u001a\u00020%X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b&\u0010\'\"\u0004\b(\u0010)R\u001a\u0010*\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b+\u0010\u001e\"\u0004\b,\u0010 R\u001a\u0010-\u001a\u00020\u0003X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b.\u0010\r\"\u0004\b/\u0010\u0004R\u001a\u00100\u001a\u00020%X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b1\u0010\'\"\u0004\b2\u0010)R\u001a\u00103\u001a\u00020\u0003X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b4\u0010\r\"\u0004\b5\u0010\u0004R\u001a\u00106\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b7\u0010\u0012\"\u0004\b8\u0010\u0014R\u001a\u00109\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b:\u0010\u0012\"\u0004\b;\u0010\u0014R\u001a\u0010<\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b=\u0010\u0012\"\u0004\b>\u0010\u0014R\u001a\u0010?\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b@\u0010\u0012\"\u0004\bA\u0010\u0014R\u001a\u0010B\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bC\u0010\u0012\"\u0004\bD\u0010\u0014R\u001a\u0010E\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bF\u0010\u0012\"\u0004\bG\u0010\u0014R\u001a\u0010H\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bI\u0010\u0012\"\u0004\bJ\u0010\u0014R\u001a\u0010K\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bL\u0010\u0012\"\u0004\bM\u0010\u0014R\u001a\u0010N\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bO\u0010\u0012\"\u0004\bP\u0010\u0014\u00a8\u0006Z"}, d2 = {"Lcom/trinity/sample/entity/EffectText;", "Lcom/trinity/sample/entity/EffectPaste;", "path", "", "(Ljava/lang/String;)V", "backgroundBitmap", "Landroid/graphics/Bitmap;", "getBackgroundBitmap", "()Landroid/graphics/Bitmap;", "setBackgroundBitmap", "(Landroid/graphics/Bitmap;)V", "backgroundBitmapPath", "getBackgroundBitmapPath", "()Ljava/lang/String;", "setBackgroundBitmapPath", "dTextColor", "", "getDTextColor", "()I", "setDTextColor", "(I)V", "dTextStrokeColor", "getDTextStrokeColor", "setDTextStrokeColor", "font", "getFont", "setFont", "hasLabel", "", "getHasLabel", "()Z", "setHasLabel", "(Z)V", "hasStroke", "getHasStroke", "setHasStroke", "mTextAlignment", "Landroid/text/Layout$Alignment;", "getMTextAlignment", "()Landroid/text/Layout$Alignment;", "setMTextAlignment", "(Landroid/text/Layout$Alignment;)V", "needSaveBitmap", "getNeedSaveBitmap", "setNeedSaveBitmap", "text", "getText", "setText", "textAlignment", "getTextAlignment", "setTextAlignment", "textBmpPath", "getTextBmpPath", "setTextBmpPath", "textColor", "getTextColor", "setTextColor", "textHeight", "getTextHeight", "setTextHeight", "textLabelColor", "getTextLabelColor", "setTextLabelColor", "textMaxLines", "getTextMaxLines", "setTextMaxLines", "textPaddingX", "getTextPaddingX", "setTextPaddingX", "textPaddingY", "getTextPaddingY", "setTextPaddingY", "textSize", "getTextSize", "setTextSize", "textStrokeColor", "getTextStrokeColor", "setTextStrokeColor", "textWidth", "getTextWidth", "setTextWidth", "copy", "", "base", "Lcom/trinity/sample/entity/EffectBase;", "generateTextFinger", "getHash", "md5", "Ljava/security/MessageDigest;", "getPasteType", "app_debug"})
public class EffectText extends com.trinity.sample.entity.EffectPaste {
    @org.jetbrains.annotations.NotNull()
    private android.text.Layout.Alignment textAlignment;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String text;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String textBmpPath;
    private int textWidth;
    private int textHeight;
    private int textColor;
    private int dTextColor;
    private int textStrokeColor;
    private int dTextStrokeColor;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String font;
    private boolean hasStroke;
    private boolean hasLabel;
    private int textLabelColor;
    @org.jetbrains.annotations.Nullable()
    private android.graphics.Bitmap backgroundBitmap;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String backgroundBitmapPath;
    private int textSize;
    private int textPaddingX;
    private int textPaddingY;
    @org.jetbrains.annotations.NotNull()
    private android.text.Layout.Alignment mTextAlignment;
    private boolean needSaveBitmap;
    private int textMaxLines;
    
    @org.jetbrains.annotations.NotNull()
    public final android.text.Layout.Alignment getTextAlignment() {
        return null;
    }
    
    public final void setTextAlignment(@org.jetbrains.annotations.NotNull()
    android.text.Layout.Alignment p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getText() {
        return null;
    }
    
    public final void setText(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getTextBmpPath() {
        return null;
    }
    
    public final void setTextBmpPath(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final int getTextWidth() {
        return 0;
    }
    
    public final void setTextWidth(int p0) {
    }
    
    public final int getTextHeight() {
        return 0;
    }
    
    public final void setTextHeight(int p0) {
    }
    
    public final int getTextColor() {
        return 0;
    }
    
    public final void setTextColor(int p0) {
    }
    
    public final int getDTextColor() {
        return 0;
    }
    
    public final void setDTextColor(int p0) {
    }
    
    public final int getTextStrokeColor() {
        return 0;
    }
    
    public final void setTextStrokeColor(int p0) {
    }
    
    public final int getDTextStrokeColor() {
        return 0;
    }
    
    public final void setDTextStrokeColor(int p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getFont() {
        return null;
    }
    
    public final void setFont(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final boolean getHasStroke() {
        return false;
    }
    
    public final void setHasStroke(boolean p0) {
    }
    
    public final boolean getHasLabel() {
        return false;
    }
    
    public final void setHasLabel(boolean p0) {
    }
    
    public final int getTextLabelColor() {
        return 0;
    }
    
    public final void setTextLabelColor(int p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final android.graphics.Bitmap getBackgroundBitmap() {
        return null;
    }
    
    public final void setBackgroundBitmap(@org.jetbrains.annotations.Nullable()
    android.graphics.Bitmap p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getBackgroundBitmapPath() {
        return null;
    }
    
    public final void setBackgroundBitmapPath(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final int getTextSize() {
        return 0;
    }
    
    public final void setTextSize(int p0) {
    }
    
    public final int getTextPaddingX() {
        return 0;
    }
    
    public final void setTextPaddingX(int p0) {
    }
    
    public final int getTextPaddingY() {
        return 0;
    }
    
    public final void setTextPaddingY(int p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final android.text.Layout.Alignment getMTextAlignment() {
        return null;
    }
    
    public final void setMTextAlignment(@org.jetbrains.annotations.NotNull()
    android.text.Layout.Alignment p0) {
    }
    
    public final boolean getNeedSaveBitmap() {
        return false;
    }
    
    public final void setNeedSaveBitmap(boolean p0) {
    }
    
    public final int getTextMaxLines() {
        return 0;
    }
    
    public final void setTextMaxLines(int p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String generateTextFinger() {
        return null;
    }
    
    private final java.lang.String getHash(java.security.MessageDigest md5) {
        return null;
    }
    
    @java.lang.Override()
    public int getPasteType() {
        return 0;
    }
    
    @java.lang.Override()
    public void copy(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.EffectBase base) {
    }
    
    public EffectText(@org.jetbrains.annotations.NotNull()
    java.lang.String path) {
        super(null);
    }
}