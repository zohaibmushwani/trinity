package com.trinity.sample.text;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000~\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\b\n\u0002\b\n\n\u0002\u0010\u000b\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0007\n\u0002\b\r\n\u0002\u0010\r\n\u0002\b\u000e\n\u0002\u0018\u0002\n\u0002\b\t\n\u0002\u0010\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u000f\n\u0002\u0018\u0002\n\u0002\b\n\n\u0002\u0018\u0002\n\u0002\b\u0011\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0007\n\u0002\u0018\u0002\n\u0000\b&\u0018\u00002\u00020\u0001B\u0005\u00a2\u0006\u0002\u0010\u0002J\u0006\u0010E\u001a\u00020FJ\b\u0010G\u001a\u00020FH\u0002J\u0010\u0010H\u001a\u00020F2\u0006\u0010I\u001a\u00020JH\u0016J\b\u0010K\u001a\u00020\fH\u0016J\b\u0010L\u001a\u00020\fH\u0016J\b\u0010M\u001a\u00020\fH\u0016J\b\u0010N\u001a\u0004\u0018\u00010<J\u0006\u0010O\u001a\u00020\u001fJ\u0010\u0010O\u001a\u00020\u001f2\u0006\u0010P\u001a\u00020\u001fH\u0002J\u0006\u0010Q\u001a\u00020\u001fJ\b\u0010R\u001a\u00020FH\u0004J\n\u0010S\u001a\u0004\u0018\u00010\u001dH&J\u001c\u0010T\u001a\u0004\u0018\u00010\u001d2\b\u0010U\u001a\u0004\u0018\u00010-2\u0006\u0010V\u001a\u00020\u001fH\u0004J\u0012\u0010T\u001a\u0004\u0018\u00010\u001d2\u0006\u0010V\u001a\u00020\u001fH\u0004J\u001a\u0010T\u001a\u0004\u0018\u00010\u001d2\u0006\u0010V\u001a\u00020\u001f2\u0006\u0010W\u001a\u00020\fH\u0004J\u0012\u0010X\u001a\u00020F2\b\u0010Y\u001a\u0004\u0018\u00010ZH\u0014J\u0010\u0010[\u001a\u00020F2\b\u0010\\\u001a\u0004\u0018\u00010\u0004J\u0010\u0010]\u001a\u00020F2\u0006\u0010^\u001a\u00020\fH\u0016J\u0010\u0010_\u001a\u00020F2\b\u0010`\u001a\u0004\u0018\u00010\nJ\u000e\u0010a\u001a\u00020F2\u0006\u0010b\u001a\u00020\fJ\u0012\u0010c\u001a\u00020F2\b\u0010d\u001a\u0004\u0018\u00010eH\u0016J\u000e\u0010f\u001a\u00020F2\u0006\u0010P\u001a\u00020\u0017J\u000e\u0010g\u001a\u00020F2\u0006\u0010b\u001a\u00020\fJ\u000e\u0010h\u001a\u00020F2\u0006\u0010i\u001a\u00020\fJ\u000e\u0010j\u001a\u00020F2\u0006\u0010P\u001a\u00020\u0017J\u0016\u0010k\u001a\u00020F2\u0006\u0010l\u001a\u00020\u001f2\u0006\u0010m\u001a\u00020\u001fJ\u000e\u0010n\u001a\u00020F2\u0006\u0010o\u001a\u00020\fJ\u0010\u0010p\u001a\u00020F2\b\u0010q\u001a\u0004\u0018\u00010<J\u0016\u0010r\u001a\u00020F2\u0006\u0010s\u001a\u00020\f2\u0006\u0010t\u001a\u00020\fJ\u0010\u0010u\u001a\u00020F2\b\u0010v\u001a\u0004\u0018\u00010wJ\u000e\u0010x\u001a\u00020F2\u0006\u0010b\u001a\u00020\fJ\u0010\u0010y\u001a\u00020F2\b\u0010z\u001a\u0004\u0018\u00010{J\u0010\u0010|\u001a\u00020F2\b\u0010U\u001a\u0004\u0018\u00010-J\u0016\u0010}\u001a\u00020F2\u0006\u0010~\u001a\u00020\f2\u0006\u0010\u007f\u001a\u00020\fJ\u0017\u0010\u0080\u0001\u001a\u00020F2\u0006\u0010s\u001a\u00020\f2\u0006\u0010t\u001a\u00020\fJ\u0013\u0010\u0081\u0001\u001a\u00020F2\n\u0010\u0082\u0001\u001a\u0005\u0018\u00010\u0083\u0001R\u001c\u0010\u0003\u001a\u0004\u0018\u00010\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0005\u0010\u0006\"\u0004\b\u0007\u0010\bR\u0010\u0010\t\u001a\u0004\u0018\u00010\nX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\r\u001a\u00020\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u001a\u0010\u000e\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u000f\u0010\u0010\"\u0004\b\u0011\u0010\u0012R\u001a\u0010\u0013\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0014\u0010\u0010\"\u0004\b\u0015\u0010\u0012R\u001a\u0010\u0016\u001a\u00020\u0017X\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0018\u0010\u0019\"\u0004\b\u001a\u0010\u001bR\u0010\u0010\u001c\u001a\u0004\u0018\u00010\u001dX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u001a\u0010\u001e\u001a\u00020\u001fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b \u0010!\"\u0004\b\"\u0010#R\u001a\u0010$\u001a\u00020\u001fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b%\u0010!\"\u0004\b&\u0010#R\u001a\u0010\'\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b(\u0010\u0010\"\u0004\b)\u0010\u0012R\u000e\u0010*\u001a\u00020\fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010+\u001a\u00020\u001fX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u001c\u0010,\u001a\u0004\u0018\u00010-X\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b.\u0010/\"\u0004\b0\u00101R\u001a\u00102\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b3\u0010\u0010\"\u0004\b4\u0010\u0012R\u001a\u00105\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b6\u0010\u0010\"\u0004\b7\u0010\u0012R\u001a\u00108\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b9\u0010\u0010\"\u0004\b:\u0010\u0012R\u0014\u0010;\u001a\u00020<X\u0084\u0004\u00a2\u0006\b\n\u0000\u001a\u0004\b=\u0010>R\u001a\u0010?\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b@\u0010\u0010\"\u0004\bA\u0010\u0012R\u001a\u0010B\u001a\u00020\fX\u0084\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bC\u0010\u0010\"\u0004\bD\u0010\u0012\u00a8\u0006\u0084\u0001"}, d2 = {"Lcom/trinity/sample/text/AbstractOutlineTextDrawable;", "Landroid/graphics/drawable/Drawable;", "()V", "mAlignment", "Landroid/text/Layout$Alignment;", "getMAlignment", "()Landroid/text/Layout$Alignment;", "setMAlignment", "(Landroid/text/Layout$Alignment;)V", "mBackgroundBitmap", "Landroid/graphics/Bitmap;", "mBackgroundColor", "", "mFillColor", "mFixTextSize", "getMFixTextSize", "()I", "setMFixTextSize", "(I)V", "mHeight", "getMHeight", "setMHeight", "mIncludeFontPadding", "", "getMIncludeFontPadding", "()Z", "setMIncludeFontPadding", "(Z)V", "mLayout", "Landroid/text/StaticLayout;", "mLineSpacingAdd", "", "getMLineSpacingAdd", "()F", "setMLineSpacingAdd", "(F)V", "mLineSpacingMultiplier", "getMLineSpacingMultiplier", "setMLineSpacingMultiplier", "mMaxLines", "getMMaxLines", "setMMaxLines", "mStrokeColor", "mStrokeWidth", "mText", "", "getMText", "()Ljava/lang/CharSequence;", "setMText", "(Ljava/lang/CharSequence;)V", "mTextHeight", "getMTextHeight", "setMTextHeight", "mTextOffSetX", "getMTextOffSetX", "setMTextOffSetX", "mTextOffsetY", "getMTextOffsetY", "setMTextOffsetY", "mTextPaint", "Landroid/text/TextPaint;", "getMTextPaint", "()Landroid/text/TextPaint;", "mTextWidth", "getMTextWidth", "setMTextWidth", "mWidth", "getMWidth", "setMWidth", "AbstractOutlineTextDrawable", "", "applyStrokeWidth", "draw", "canvas", "Landroid/graphics/Canvas;", "getIntrinsicHeight", "getIntrinsicWidth", "getOpacity", "getPaint", "getStrokeWidth", "value", "getTextSize", "invalidateLayout", "layout", "makeLayout", "text", "size", "width", "onBoundsChange", "bounds", "Landroid/graphics/Rect;", "setAlignment", "alignment", "setAlpha", "alpha", "setBackgroundBitmap", "bitmap", "setBackgroundColor", "color", "setColorFilter", "cf", "Landroid/graphics/ColorFilter;", "setFakeBoldText", "setFillColor", "setFixTextSize", "textSize", "setIncludeFontPadding", "setLineSpacing", "add", "mult", "setMaxLines", "maxLines", "setPaint", "paint", "setSize", "w", "h", "setStrokeCap", "cap", "Landroid/graphics/Paint$Cap;", "setStrokeColor", "setStrokeJoin", "join", "Landroid/graphics/Paint$Join;", "setText", "setTextOffSet", "offsetX", "offsetY", "setTextSize", "setTypeface", "face", "Landroid/graphics/Typeface;", "app_debug"})
public abstract class AbstractOutlineTextDrawable extends android.graphics.drawable.Drawable {
    private android.text.StaticLayout mLayout;
    @org.jetbrains.annotations.NotNull()
    private final android.text.TextPaint mTextPaint = null;
    private int mFillColor;
    private int mBackgroundColor;
    private android.graphics.Bitmap mBackgroundBitmap;
    private int mStrokeColor;
    private float mStrokeWidth;
    private float mLineSpacingAdd;
    private float mLineSpacingMultiplier;
    private boolean mIncludeFontPadding;
    private int mWidth;
    private int mHeight;
    private int mTextWidth;
    private int mTextHeight;
    private int mFixTextSize;
    private int mTextOffSetX;
    private int mTextOffsetY;
    private int mMaxLines;
    @org.jetbrains.annotations.Nullable()
    private java.lang.CharSequence mText;
    @org.jetbrains.annotations.Nullable()
    private android.text.Layout.Alignment mAlignment;
    
    @org.jetbrains.annotations.NotNull()
    protected final android.text.TextPaint getMTextPaint() {
        return null;
    }
    
    protected final float getMLineSpacingAdd() {
        return 0.0F;
    }
    
    protected final void setMLineSpacingAdd(float p0) {
    }
    
    protected final float getMLineSpacingMultiplier() {
        return 0.0F;
    }
    
    protected final void setMLineSpacingMultiplier(float p0) {
    }
    
    protected final boolean getMIncludeFontPadding() {
        return false;
    }
    
    protected final void setMIncludeFontPadding(boolean p0) {
    }
    
    protected final int getMWidth() {
        return 0;
    }
    
    protected final void setMWidth(int p0) {
    }
    
    protected final int getMHeight() {
        return 0;
    }
    
    protected final void setMHeight(int p0) {
    }
    
    protected final int getMTextWidth() {
        return 0;
    }
    
    protected final void setMTextWidth(int p0) {
    }
    
    protected final int getMTextHeight() {
        return 0;
    }
    
    protected final void setMTextHeight(int p0) {
    }
    
    protected final int getMFixTextSize() {
        return 0;
    }
    
    protected final void setMFixTextSize(int p0) {
    }
    
    protected final int getMTextOffSetX() {
        return 0;
    }
    
    protected final void setMTextOffSetX(int p0) {
    }
    
    protected final int getMTextOffsetY() {
        return 0;
    }
    
    protected final void setMTextOffsetY(int p0) {
    }
    
    protected final int getMMaxLines() {
        return 0;
    }
    
    protected final void setMMaxLines(int p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    protected final java.lang.CharSequence getMText() {
        return null;
    }
    
    protected final void setMText(@org.jetbrains.annotations.Nullable()
    java.lang.CharSequence p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final android.text.Layout.Alignment getMAlignment() {
        return null;
    }
    
    public final void setMAlignment(@org.jetbrains.annotations.Nullable()
    android.text.Layout.Alignment p0) {
    }
    
    public final void AbstractOutlineTextDrawable() {
    }
    
    @org.jetbrains.annotations.Nullable()
    public abstract android.text.StaticLayout layout();
    
    protected final void invalidateLayout() {
    }
    
    public final float getTextSize() {
        return 0.0F;
    }
    
    public final void setPaint(@org.jetbrains.annotations.Nullable()
    android.text.TextPaint paint) {
    }
    
    public final void setFakeBoldText(boolean value) {
    }
    
    public final void setStrokeJoin(@org.jetbrains.annotations.Nullable()
    android.graphics.Paint.Join join) {
    }
    
    public final void setStrokeCap(@org.jetbrains.annotations.Nullable()
    android.graphics.Paint.Cap cap) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final android.text.TextPaint getPaint() {
        return null;
    }
    
    public final void setTypeface(@org.jetbrains.annotations.Nullable()
    android.graphics.Typeface face) {
    }
    
    public final void setBackgroundColor(int color) {
    }
    
    public final void setBackgroundBitmap(@org.jetbrains.annotations.Nullable()
    android.graphics.Bitmap bitmap) {
    }
    
    public final void setFillColor(int color) {
    }
    
    public final void setStrokeColor(int color) {
    }
    
    private final float getStrokeWidth(float value) {
        return 0.0F;
    }
    
    public final float getStrokeWidth() {
        return 0.0F;
    }
    
    private final void applyStrokeWidth() {
    }
    
    public final void setAlignment(@org.jetbrains.annotations.Nullable()
    android.text.Layout.Alignment alignment) {
    }
    
    public final void setText(@org.jetbrains.annotations.Nullable()
    java.lang.CharSequence text) {
    }
    
    public final void setLineSpacing(float add, float mult) {
    }
    
    public final void setIncludeFontPadding(boolean value) {
    }
    
    @java.lang.Override()
    public int getIntrinsicWidth() {
        return 0;
    }
    
    @java.lang.Override()
    public int getIntrinsicHeight() {
        return 0;
    }
    
    public final void setSize(int w, int h) {
    }
    
    public final void setTextSize(int w, int h) {
    }
    
    public final void setFixTextSize(int textSize) {
    }
    
    public final void setTextOffSet(int offsetX, int offsetY) {
    }
    
    @java.lang.Override()
    protected void onBoundsChange(@org.jetbrains.annotations.Nullable()
    android.graphics.Rect bounds) {
    }
    
    @java.lang.Override()
    public void draw(@org.jetbrains.annotations.NotNull()
    android.graphics.Canvas canvas) {
    }
    
    @java.lang.Override()
    public void setAlpha(int alpha) {
    }
    
    @java.lang.Override()
    public void setColorFilter(@org.jetbrains.annotations.Nullable()
    android.graphics.ColorFilter cf) {
    }
    
    @java.lang.Override()
    public int getOpacity() {
        return 0;
    }
    
    @org.jetbrains.annotations.Nullable()
    protected final android.text.StaticLayout makeLayout(float size) {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    protected final android.text.StaticLayout makeLayout(float size, int width) {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    protected final android.text.StaticLayout makeLayout(@org.jetbrains.annotations.Nullable()
    java.lang.CharSequence text, float size) {
        return null;
    }
    
    public final void setMaxLines(int maxLines) {
    }
    
    public AbstractOutlineTextDrawable() {
        super();
    }
}