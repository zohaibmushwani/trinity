package com.trinity.sample.entity;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000V\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\t\n\u0002\b\b\n\u0002\u0010\b\n\u0002\b\u0005\n\u0002\u0010\u000e\n\u0002\b\u0005\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\b\b\n\u0002\u0010\u000b\n\u0002\b\u0005\n\u0002\u0010\u0007\n\u0002\bd\n\u0002\u0018\u0002\n\u0002\b\u0012\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\u0018\u00002\u00020\u0001B\u0005\u00a2\u0006\u0002\u0010\u0002J\b\u0010\u00a0\u0001\u001a\u00030\u00a1\u0001J\u0012\u0010\u00a2\u0001\u001a\u00030\u00a3\u00012\b\u0010\u00a4\u0001\u001a\u00030\u00a1\u0001R\u001a\u0010\u0003\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0005\u0010\u0006\"\u0004\b\u0007\u0010\bR\u001a\u0010\t\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\n\u0010\u0006\"\u0004\b\u000b\u0010\bR\u001a\u0010\f\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u000e\u0010\u000f\"\u0004\b\u0010\u0010\u0011R\u001c\u0010\u0012\u001a\u0004\u0018\u00010\u0013X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0014\u0010\u0015\"\u0004\b\u0016\u0010\u0017R \u0010\u0018\u001a\b\u0012\u0004\u0012\u00020\u001a0\u0019X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001b\u0010\u001c\"\u0004\b\u001d\u0010\u001eR\u001a\u0010\u001f\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b \u0010\u000f\"\u0004\b!\u0010\u0011R\u001a\u0010\"\u001a\u00020#X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b$\u0010%\"\u0004\b&\u0010\'R\u001a\u0010(\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b*\u0010+\"\u0004\b,\u0010-R\u001a\u0010.\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b/\u0010\u000f\"\u0004\b0\u0010\u0011R\u001a\u00101\u001a\u00020#X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b1\u0010%\"\u0004\b2\u0010\'R\u001a\u00103\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b4\u0010\u000f\"\u0004\b5\u0010\u0011R\u001c\u00106\u001a\u0004\u0018\u00010\u0013X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b7\u0010\u0015\"\u0004\b8\u0010\u0017R\u001a\u00109\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b:\u0010+\"\u0004\b;\u0010-R\u001a\u0010<\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b=\u0010\u000f\"\u0004\b>\u0010\u0011R\u001a\u0010?\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b@\u0010\u000f\"\u0004\bA\u0010\u0011R\u001a\u0010B\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bC\u0010+\"\u0004\bD\u0010-R\u001a\u0010E\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bF\u0010+\"\u0004\bG\u0010-R\u001a\u0010H\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bI\u0010+\"\u0004\bJ\u0010-R\u001a\u0010K\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bL\u0010+\"\u0004\bM\u0010-R\u001a\u0010N\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bO\u0010+\"\u0004\bP\u0010-R\u001a\u0010Q\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bR\u0010+\"\u0004\bS\u0010-R\u001a\u0010T\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bU\u0010\u000f\"\u0004\bV\u0010\u0011R\u001a\u0010W\u001a\u00020#X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bX\u0010%\"\u0004\bY\u0010\'R\u001c\u0010Z\u001a\u0004\u0018\u00010\u0013X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b[\u0010\u0015\"\u0004\b\\\u0010\u0017R\u001a\u0010]\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b^\u0010\u0006\"\u0004\b_\u0010\bR\u001a\u0010`\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\ba\u0010\u000f\"\u0004\bb\u0010\u0011R\u001a\u0010c\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bd\u0010\u0006\"\u0004\be\u0010\bR\u001a\u0010f\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bg\u0010\u000f\"\u0004\bh\u0010\u0011R\u001a\u0010i\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bj\u0010+\"\u0004\bk\u0010-R\u001a\u0010l\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bm\u0010\u0006\"\u0004\bn\u0010\bR\u001c\u0010o\u001a\u0004\u0018\u00010\u0013X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bp\u0010\u0015\"\u0004\bq\u0010\u0017R\u001c\u0010r\u001a\u0004\u0018\u00010\u0013X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bs\u0010\u0015\"\u0004\bt\u0010\u0017R\u001a\u0010u\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bv\u0010\u000f\"\u0004\bw\u0010\u0011R\u001a\u0010x\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\by\u0010+\"\u0004\bz\u0010-R\u001a\u0010{\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b|\u0010\u000f\"\u0004\b}\u0010\u0011R\u001b\u0010~\u001a\u00020)X\u0086\u000e\u00a2\u0006\u000f\n\u0000\u001a\u0004\b\u007f\u0010+\"\u0005\b\u0080\u0001\u0010-R\u001d\u0010\u0081\u0001\u001a\u00020)X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0082\u0001\u0010+\"\u0005\b\u0083\u0001\u0010-R\u001d\u0010\u0084\u0001\u001a\u00020)X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0085\u0001\u0010+\"\u0005\b\u0086\u0001\u0010-R\u001d\u0010\u0087\u0001\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0088\u0001\u0010\u000f\"\u0005\b\u0089\u0001\u0010\u0011R\u001d\u0010\u008a\u0001\u001a\u00020)X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u008b\u0001\u0010+\"\u0005\b\u008c\u0001\u0010-R$\u0010\u008d\u0001\u001a\t\u0012\u0005\u0012\u00030\u008e\u00010\u0019X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u008f\u0001\u0010\u001c\"\u0005\b\u0090\u0001\u0010\u001eR\u001d\u0010\u0091\u0001\u001a\u00020\rX\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0092\u0001\u0010\u000f\"\u0005\b\u0093\u0001\u0010\u0011R\u001f\u0010\u0094\u0001\u001a\u0004\u0018\u00010\u0013X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0095\u0001\u0010\u0015\"\u0005\b\u0096\u0001\u0010\u0017R\u001d\u0010\u0097\u0001\u001a\u00020)X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0098\u0001\u0010+\"\u0005\b\u0099\u0001\u0010-R\u001d\u0010\u009a\u0001\u001a\u00020)X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u009b\u0001\u0010+\"\u0005\b\u009c\u0001\u0010-R\u001d\u0010\u009d\u0001\u001a\u00020)X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u009e\u0001\u0010+\"\u0005\b\u009f\u0001\u0010-\u00a8\u0006\u00a5\u0001"}, d2 = {"Lcom/trinity/sample/entity/PasteDescriptor;", "", "()V", "duration", "", "getDuration", "()J", "setDuration", "(J)V", "end", "getEnd", "setEnd", "faceId", "", "getFaceId", "()I", "setFaceId", "(I)V", "font", "", "getFont", "()Ljava/lang/String;", "setFont", "(Ljava/lang/String;)V", "frameArray", "", "Lcom/trinity/sample/entity/Frame;", "getFrameArray", "()Ljava/util/List;", "setFrameArray", "(Ljava/util/List;)V", "gifViewId", "getGifViewId", "setGifViewId", "hasTextLabel", "", "getHasTextLabel", "()Z", "setHasTextLabel", "(Z)V", "height", "", "getHeight", "()F", "setHeight", "(F)V", "id", "getId", "setId", "isTrack", "setTrack", "kernelFrame", "getKernelFrame", "setKernelFrame", "mBackgroundBmpPath", "getMBackgroundBmpPath", "setMBackgroundBmpPath", "mHeightRatio", "getMHeightRatio", "setMHeightRatio", "mTextAlignment", "getMTextAlignment", "setMTextAlignment", "mTextMaxLines", "getMTextMaxLines", "setMTextMaxLines", "mTextPaddingX", "getMTextPaddingX", "setMTextPaddingX", "mTextPaddingY", "getMTextPaddingY", "setMTextPaddingY", "mTextSize", "getMTextSize", "setMTextSize", "mWidthRatio", "getMWidthRatio", "setMWidthRatio", "mXRatio", "getMXRatio", "setMXRatio", "mYRatio", "getMYRatio", "setMYRatio", "maxTextSize", "getMaxTextSize", "setMaxTextSize", "mirror", "getMirror", "setMirror", "name", "getName", "setName", "preTextBegin", "getPreTextBegin", "setPreTextBegin", "preTextColor", "getPreTextColor", "setPreTextColor", "preTextEnd", "getPreTextEnd", "setPreTextEnd", "preTextStrokeColor", "getPreTextStrokeColor", "setPreTextStrokeColor", "rotation", "getRotation", "setRotation", "start", "getStart", "setStart", "text", "getText", "setText", "textBmpPath", "getTextBmpPath", "setTextBmpPath", "textColor", "getTextColor", "setTextColor", "textHeight", "getTextHeight", "setTextHeight", "textLabelColor", "getTextLabelColor", "setTextLabelColor", "textOffsetX", "getTextOffsetX", "setTextOffsetX", "textOffsetY", "getTextOffsetY", "setTextOffsetY", "textRotation", "getTextRotation", "setTextRotation", "textStrokeColor", "getTextStrokeColor", "setTextStrokeColor", "textWidth", "getTextWidth", "setTextWidth", "timeArray", "Lcom/trinity/sample/entity/FrameTime;", "getTimeArray", "setTimeArray", "type", "getType", "setType", "uri", "getUri", "setUri", "width", "getWidth", "setWidth", "x", "getX", "setX", "y", "getY", "setY", "getTexAlignment", "Landroid/text/Layout$Alignment;", "setTextAlignment", "", "alignment", "app_debug"})
public final class PasteDescriptor {
    @org.jetbrains.annotations.Nullable()
    private java.lang.String uri;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String name;
    private float mWidthRatio;
    private float mHeightRatio;
    private float mXRatio;
    private float mYRatio;
    private float width;
    private float height;
    private float y;
    private float x;
    private float rotation;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String text;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String textBmpPath;
    private int textColor;
    private int preTextColor;
    private int textLabelColor;
    private long start;
    private long end;
    private long duration;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String font;
    private int faceId;
    private int type;
    private boolean mirror;
    private boolean hasTextLabel;
    private int maxTextSize;
    private float textHeight;
    private int textStrokeColor;
    private int preTextStrokeColor;
    private float textWidth;
    private float textOffsetX;
    private float textOffsetY;
    private long preTextBegin;
    private long preTextEnd;
    private float textRotation;
    private int kernelFrame;
    @org.jetbrains.annotations.NotNull()
    private java.util.List<com.trinity.sample.entity.Frame> frameArray;
    @org.jetbrains.annotations.NotNull()
    private java.util.List<com.trinity.sample.entity.FrameTime> timeArray;
    private boolean isTrack;
    private int id;
    private int gifViewId;
    @org.jetbrains.annotations.Nullable()
    private java.lang.String mBackgroundBmpPath;
    private float mTextSize;
    private float mTextPaddingX;
    private float mTextPaddingY;
    private int mTextMaxLines;
    private int mTextAlignment;
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getUri() {
        return null;
    }
    
    public final void setUri(@org.jetbrains.annotations.Nullable()
    java.lang.String p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getName() {
        return null;
    }
    
    public final void setName(@org.jetbrains.annotations.Nullable()
    java.lang.String p0) {
    }
    
    public final float getMWidthRatio() {
        return 0.0F;
    }
    
    public final void setMWidthRatio(float p0) {
    }
    
    public final float getMHeightRatio() {
        return 0.0F;
    }
    
    public final void setMHeightRatio(float p0) {
    }
    
    public final float getMXRatio() {
        return 0.0F;
    }
    
    public final void setMXRatio(float p0) {
    }
    
    public final float getMYRatio() {
        return 0.0F;
    }
    
    public final void setMYRatio(float p0) {
    }
    
    public final float getWidth() {
        return 0.0F;
    }
    
    public final void setWidth(float p0) {
    }
    
    public final float getHeight() {
        return 0.0F;
    }
    
    public final void setHeight(float p0) {
    }
    
    public final float getY() {
        return 0.0F;
    }
    
    public final void setY(float p0) {
    }
    
    public final float getX() {
        return 0.0F;
    }
    
    public final void setX(float p0) {
    }
    
    public final float getRotation() {
        return 0.0F;
    }
    
    public final void setRotation(float p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getText() {
        return null;
    }
    
    public final void setText(@org.jetbrains.annotations.Nullable()
    java.lang.String p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getTextBmpPath() {
        return null;
    }
    
    public final void setTextBmpPath(@org.jetbrains.annotations.Nullable()
    java.lang.String p0) {
    }
    
    public final int getTextColor() {
        return 0;
    }
    
    public final void setTextColor(int p0) {
    }
    
    public final int getPreTextColor() {
        return 0;
    }
    
    public final void setPreTextColor(int p0) {
    }
    
    public final int getTextLabelColor() {
        return 0;
    }
    
    public final void setTextLabelColor(int p0) {
    }
    
    public final long getStart() {
        return 0L;
    }
    
    public final void setStart(long p0) {
    }
    
    public final long getEnd() {
        return 0L;
    }
    
    public final void setEnd(long p0) {
    }
    
    public final long getDuration() {
        return 0L;
    }
    
    public final void setDuration(long p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getFont() {
        return null;
    }
    
    public final void setFont(@org.jetbrains.annotations.Nullable()
    java.lang.String p0) {
    }
    
    public final int getFaceId() {
        return 0;
    }
    
    public final void setFaceId(int p0) {
    }
    
    public final int getType() {
        return 0;
    }
    
    public final void setType(int p0) {
    }
    
    public final boolean getMirror() {
        return false;
    }
    
    public final void setMirror(boolean p0) {
    }
    
    public final boolean getHasTextLabel() {
        return false;
    }
    
    public final void setHasTextLabel(boolean p0) {
    }
    
    public final int getMaxTextSize() {
        return 0;
    }
    
    public final void setMaxTextSize(int p0) {
    }
    
    public final float getTextHeight() {
        return 0.0F;
    }
    
    public final void setTextHeight(float p0) {
    }
    
    public final int getTextStrokeColor() {
        return 0;
    }
    
    public final void setTextStrokeColor(int p0) {
    }
    
    public final int getPreTextStrokeColor() {
        return 0;
    }
    
    public final void setPreTextStrokeColor(int p0) {
    }
    
    public final float getTextWidth() {
        return 0.0F;
    }
    
    public final void setTextWidth(float p0) {
    }
    
    public final float getTextOffsetX() {
        return 0.0F;
    }
    
    public final void setTextOffsetX(float p0) {
    }
    
    public final float getTextOffsetY() {
        return 0.0F;
    }
    
    public final void setTextOffsetY(float p0) {
    }
    
    public final long getPreTextBegin() {
        return 0L;
    }
    
    public final void setPreTextBegin(long p0) {
    }
    
    public final long getPreTextEnd() {
        return 0L;
    }
    
    public final void setPreTextEnd(long p0) {
    }
    
    public final float getTextRotation() {
        return 0.0F;
    }
    
    public final void setTextRotation(float p0) {
    }
    
    public final int getKernelFrame() {
        return 0;
    }
    
    public final void setKernelFrame(int p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.trinity.sample.entity.Frame> getFrameArray() {
        return null;
    }
    
    public final void setFrameArray(@org.jetbrains.annotations.NotNull()
    java.util.List<com.trinity.sample.entity.Frame> p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.util.List<com.trinity.sample.entity.FrameTime> getTimeArray() {
        return null;
    }
    
    public final void setTimeArray(@org.jetbrains.annotations.NotNull()
    java.util.List<com.trinity.sample.entity.FrameTime> p0) {
    }
    
    public final boolean isTrack() {
        return false;
    }
    
    public final void setTrack(boolean p0) {
    }
    
    public final int getId() {
        return 0;
    }
    
    public final void setId(int p0) {
    }
    
    public final int getGifViewId() {
        return 0;
    }
    
    public final void setGifViewId(int p0) {
    }
    
    @org.jetbrains.annotations.Nullable()
    public final java.lang.String getMBackgroundBmpPath() {
        return null;
    }
    
    public final void setMBackgroundBmpPath(@org.jetbrains.annotations.Nullable()
    java.lang.String p0) {
    }
    
    public final float getMTextSize() {
        return 0.0F;
    }
    
    public final void setMTextSize(float p0) {
    }
    
    public final float getMTextPaddingX() {
        return 0.0F;
    }
    
    public final void setMTextPaddingX(float p0) {
    }
    
    public final float getMTextPaddingY() {
        return 0.0F;
    }
    
    public final void setMTextPaddingY(float p0) {
    }
    
    public final int getMTextMaxLines() {
        return 0;
    }
    
    public final void setMTextMaxLines(int p0) {
    }
    
    public final int getMTextAlignment() {
        return 0;
    }
    
    public final void setMTextAlignment(int p0) {
    }
    
    public final void setTextAlignment(@org.jetbrains.annotations.NotNull()
    android.text.Layout.Alignment alignment) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final android.text.Layout.Alignment getTexAlignment() {
        return null;
    }
    
    public PasteDescriptor() {
        super();
    }
}