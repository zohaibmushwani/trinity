package com.trinity.sample.entity;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000V\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0007\n\u0002\b\u000b\n\u0002\u0010\b\n\u0002\b\b\n\u0002\u0010\t\n\u0002\b\b\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\b\u0011\n\u0002\u0010\u000b\n\u0002\b\b\n\u0002\u0010\u000e\n\u0002\bJ\n\u0002\u0018\u0002\n\u0002\b$\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0005\u0018\u0000 \u00b4\u00012\u00020\u0001:\u0002\u00b4\u0001B\u0005\u00a2\u0006\u0002\u0010\u0002J\u0012\u0010\u00ad\u0001\u001a\u00030\u00ae\u00012\b\u0010\u00af\u0001\u001a\u00030\u00b0\u0001J\u0007\u0010\u00b1\u0001\u001a\u00020\u0010J\u0007\u0010\u00b2\u0001\u001a\u00020\u0010J\b\u0010:\u001a\u00020\u0010H\u0002J\u0007\u0010\u00b3\u0001\u001a\u000205R\u001a\u0010\u0003\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0005\u0010\u0006\"\u0004\b\u0007\u0010\bR\u001a\u0010\t\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\n\u0010\u0006\"\u0004\b\u000b\u0010\bR\u001a\u0010\f\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\r\u0010\u0006\"\u0004\b\u000e\u0010\bR\u001a\u0010\u000f\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0011\u0010\u0012\"\u0004\b\u0013\u0010\u0014R\u001a\u0010\u0015\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0016\u0010\u0006\"\u0004\b\u0017\u0010\bR\u001a\u0010\u0018\u001a\u00020\u0019X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001a\u0010\u001b\"\u0004\b\u001c\u0010\u001dR\u001a\u0010\u001e\u001a\u00020\u0019X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001f\u0010\u001b\"\u0004\b \u0010\u001dR \u0010!\u001a\b\u0012\u0004\u0012\u00020#0\"X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b$\u0010%\"\u0004\b&\u0010\'R\u001a\u0010(\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b)\u0010\u0006\"\u0004\b*\u0010\bR\u001a\u0010+\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b,\u0010\u0006\"\u0004\b-\u0010\bR\u001a\u0010.\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b/\u0010\u0006\"\u0004\b0\u0010\bR\u001a\u00101\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b2\u0010\u0006\"\u0004\b3\u0010\bR\u001a\u00104\u001a\u000205X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b6\u00107\"\u0004\b8\u00109R\u001a\u0010:\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b;\u0010\u0012\"\u0004\b<\u0010\u0014R\u001a\u0010=\u001a\u00020>X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b?\u0010@\"\u0004\bA\u0010BR\u001a\u0010C\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bD\u0010\u0012\"\u0004\bE\u0010\u0014R\u001a\u0010F\u001a\u00020>X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bG\u0010@\"\u0004\bH\u0010BR\u001a\u0010I\u001a\u00020>X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bJ\u0010@\"\u0004\bK\u0010BR\u001a\u0010L\u001a\u00020\u0019X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bM\u0010\u001b\"\u0004\bN\u0010\u001dR\u001a\u0010O\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bP\u0010\u0012\"\u0004\bQ\u0010\u0014R\u001a\u0010R\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bS\u0010\u0012\"\u0004\bT\u0010\u0014R\u001a\u0010U\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bV\u0010\u0012\"\u0004\bW\u0010\u0014R\u001a\u0010X\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bY\u0010\u0012\"\u0004\bZ\u0010\u0014R\u001a\u0010[\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\\\u0010\u0006\"\u0004\b]\u0010\bR\u001a\u0010^\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b_\u0010\u0012\"\u0004\b`\u0010\u0014R\u001a\u0010a\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bb\u0010\u0006\"\u0004\bc\u0010\bR\u001a\u0010d\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\be\u0010\u0006\"\u0004\bf\u0010\bR\u001a\u0010g\u001a\u00020>X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bh\u0010@\"\u0004\bi\u0010BR\u001a\u0010j\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bk\u0010\u0012\"\u0004\bl\u0010\u0014R\u001a\u0010m\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bn\u0010\u0006\"\u0004\bo\u0010\bR\u001a\u0010p\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bq\u0010\u0006\"\u0004\br\u0010\bR\u001a\u0010s\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bt\u0010\u0006\"\u0004\bu\u0010\bR\u001a\u0010v\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bw\u0010\u0006\"\u0004\bx\u0010\bR\u001a\u0010y\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bz\u0010\u0012\"\u0004\b{\u0010\u0014R\u001a\u0010|\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b}\u0010\u0006\"\u0004\b~\u0010\bR\u001c\u0010\u007f\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0080\u0001\u0010\u0006\"\u0005\b\u0081\u0001\u0010\bR\u001d\u0010\u0082\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0083\u0001\u0010\u0006\"\u0005\b\u0084\u0001\u0010\bR\u001d\u0010\u0085\u0001\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0086\u0001\u0010\u0012\"\u0005\b\u0087\u0001\u0010\u0014R$\u0010\u0088\u0001\u001a\t\u0012\u0005\u0012\u00030\u0089\u00010\"X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u008a\u0001\u0010%\"\u0005\b\u008b\u0001\u0010\'R\u001d\u0010\u008c\u0001\u001a\u00020\u0010X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u008d\u0001\u0010\u0012\"\u0005\b\u008e\u0001\u0010\u0014R\u001d\u0010\u008f\u0001\u001a\u000205X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0090\u0001\u00107\"\u0005\b\u0091\u0001\u00109R\u001d\u0010\u0092\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0093\u0001\u0010\u0006\"\u0005\b\u0094\u0001\u0010\bR\u001d\u0010\u0095\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0096\u0001\u0010\u0006\"\u0005\b\u0097\u0001\u0010\bR\u001d\u0010\u0098\u0001\u001a\u00020>X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u0099\u0001\u0010@\"\u0005\b\u009a\u0001\u0010BR\u001d\u0010\u009b\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u009c\u0001\u0010\u0006\"\u0005\b\u009d\u0001\u0010\bR\u001d\u0010\u009e\u0001\u001a\u00020>X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u009f\u0001\u0010@\"\u0005\b\u00a0\u0001\u0010BR\u001d\u0010\u00a1\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u00a2\u0001\u0010\u0006\"\u0005\b\u00a3\u0001\u0010\bR\u001d\u0010\u00a4\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u00a5\u0001\u0010\u0006\"\u0005\b\u00a6\u0001\u0010\bR\u001d\u0010\u00a7\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u00a8\u0001\u0010\u0006\"\u0005\b\u00a9\u0001\u0010\bR\u001d\u0010\u00aa\u0001\u001a\u00020\u0004X\u0086\u000e\u00a2\u0006\u0010\n\u0000\u001a\u0005\b\u00ab\u0001\u0010\u0006\"\u0005\b\u00ac\u0001\u0010\b\u00a8\u0006\u00b5\u0001"}, d2 = {"Lcom/trinity/sample/entity/DynamicImage;", "Ljava/io/Serializable;", "()V", "a", "", "getA", "()F", "setA", "(F)V", "c", "getC", "setC", "du", "getDu", "setDu", "extendSection", "", "getExtendSection", "()I", "setExtendSection", "(I)V", "fh", "getFh", "setFh", "fid", "", "getFid", "()J", "setFid", "(J)V", "fontId", "getFontId", "setFontId", "frameArray", "", "Lcom/trinity/sample/entity/Frame;", "getFrameArray", "()Ljava/util/List;", "setFrameArray", "(Ljava/util/List;)V", "fw", "getFw", "setFw", "fx", "getFx", "setFx", "fy", "getFy", "setFy", "h", "getH", "setH", "hasTextLabel", "", "getHasTextLabel", "()Z", "setHasTextLabel", "(Z)V", "kernelFrame", "getKernelFrame", "setKernelFrame", "n", "", "getN", "()Ljava/lang/String;", "setN", "(Ljava/lang/String;)V", "pExtend", "getPExtend", "setPExtend", "pText", "getPText", "setPText", "path", "getPath", "setPath", "pid", "getPid", "setPid", "strokeB", "getStrokeB", "setStrokeB", "strokeG", "getStrokeG", "setStrokeG", "strokeR", "getStrokeR", "setStrokeR", "strokeWidth", "getStrokeWidth", "setStrokeWidth", "tAngle", "getTAngle", "setTAngle", "tB", "getTB", "setTB", "tBegin", "getTBegin", "setTBegin", "tEnd", "getTEnd", "setTEnd", "tFont", "getTFont", "setTFont", "tG", "getTG", "setTG", "tHeight", "getTHeight", "setTHeight", "tLeft", "getTLeft", "setTLeft", "tMaxSize", "getTMaxSize", "setTMaxSize", "tMinSize", "getTMinSize", "setTMinSize", "tR", "getTR", "setTR", "tSize", "getTSize", "setTSize", "tTop", "getTTop", "setTTop", "tWidth", "getTWidth", "setTWidth", "textLabelColor", "getTextLabelColor", "setTextLabelColor", "timeArray", "Lcom/trinity/sample/entity/FrameTime;", "getTimeArray", "setTimeArray", "type", "getType", "setType", "variableLab", "getVariableLab", "setVariableLab", "variableLabHeight", "getVariableLabHeight", "setVariableLabHeight", "variableLabLeft", "getVariableLabLeft", "setVariableLabLeft", "variableLabText", "getVariableLabText", "setVariableLabText", "variableLabTop", "getVariableLabTop", "setVariableLabTop", "variableLabType", "getVariableLabType", "setVariableLabType", "variableLabWidth", "getVariableLabWidth", "setVariableLabWidth", "w", "getW", "setW", "x", "getX", "setX", "y", "getY", "setY", "fillPasteDescription", "", "descriptor", "Lcom/trinity/sample/entity/PasteDescriptor;", "getTextColor", "getTextStrokeColor", "validate", "Companion", "app_debug"})
public final class DynamicImage implements java.io.Serializable {
    @org.jetbrains.annotations.NotNull()
    private java.lang.String path;
    private long pid;
    private long fid;
    private float du;
    private int type;
    private float x;
    private float y;
    private float w;
    private float h;
    private float a;
    private float fx;
    private float fy;
    private float fw;
    private float fh;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String n;
    private float c;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String pText;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String tFont;
    private long fontId;
    private float tSize;
    private float tMaxSize;
    private float tMinSize;
    private float tAngle;
    private float tLeft;
    private float tTop;
    private float tWidth;
    private float tHeight;
    private int tR;
    private int tG;
    private int tB;
    private float tBegin;
    private float tEnd;
    private boolean hasTextLabel;
    private int textLabelColor;
    private boolean variableLab;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String variableLabType;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String variableLabText;
    private float variableLabLeft;
    private float variableLabTop;
    private float variableLabWidth;
    private float variableLabHeight;
    private int strokeR;
    private int strokeG;
    private int strokeB;
    private int strokeWidth;
    private int pExtend;
    private int extendSection;
    @org.jetbrains.annotations.NotNull()
    private java.util.List<com.trinity.sample.entity.Frame> frameArray;
    @org.jetbrains.annotations.NotNull()
    private java.util.List<com.trinity.sample.entity.FrameTime> timeArray;
    private int kernelFrame;
    public static final int TYPE_TEXT = 0;
    public static final int TYPE_FACE = 1;
    public static final int TYPE_NORMAL = 2;
    public static final com.trinity.sample.entity.DynamicImage.Companion Companion = null;
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getPath() {
        return null;
    }
    
    public final void setPath(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final long getPid() {
        return 0L;
    }
    
    public final void setPid(long p0) {
    }
    
    public final long getFid() {
        return 0L;
    }
    
    public final void setFid(long p0) {
    }
    
    public final float getDu() {
        return 0.0F;
    }
    
    public final void setDu(float p0) {
    }
    
    public final int getType() {
        return 0;
    }
    
    public final void setType(int p0) {
    }
    
    public final float getX() {
        return 0.0F;
    }
    
    public final void setX(float p0) {
    }
    
    public final float getY() {
        return 0.0F;
    }
    
    public final void setY(float p0) {
    }
    
    public final float getW() {
        return 0.0F;
    }
    
    public final void setW(float p0) {
    }
    
    public final float getH() {
        return 0.0F;
    }
    
    public final void setH(float p0) {
    }
    
    public final float getA() {
        return 0.0F;
    }
    
    public final void setA(float p0) {
    }
    
    public final float getFx() {
        return 0.0F;
    }
    
    public final void setFx(float p0) {
    }
    
    public final float getFy() {
        return 0.0F;
    }
    
    public final void setFy(float p0) {
    }
    
    public final float getFw() {
        return 0.0F;
    }
    
    public final void setFw(float p0) {
    }
    
    public final float getFh() {
        return 0.0F;
    }
    
    public final void setFh(float p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getN() {
        return null;
    }
    
    public final void setN(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final float getC() {
        return 0.0F;
    }
    
    public final void setC(float p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getPText() {
        return null;
    }
    
    public final void setPText(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getTFont() {
        return null;
    }
    
    public final void setTFont(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final long getFontId() {
        return 0L;
    }
    
    public final void setFontId(long p0) {
    }
    
    public final float getTSize() {
        return 0.0F;
    }
    
    public final void setTSize(float p0) {
    }
    
    public final float getTMaxSize() {
        return 0.0F;
    }
    
    public final void setTMaxSize(float p0) {
    }
    
    public final float getTMinSize() {
        return 0.0F;
    }
    
    public final void setTMinSize(float p0) {
    }
    
    public final float getTAngle() {
        return 0.0F;
    }
    
    public final void setTAngle(float p0) {
    }
    
    public final float getTLeft() {
        return 0.0F;
    }
    
    public final void setTLeft(float p0) {
    }
    
    public final float getTTop() {
        return 0.0F;
    }
    
    public final void setTTop(float p0) {
    }
    
    public final float getTWidth() {
        return 0.0F;
    }
    
    public final void setTWidth(float p0) {
    }
    
    public final float getTHeight() {
        return 0.0F;
    }
    
    public final void setTHeight(float p0) {
    }
    
    public final int getTR() {
        return 0;
    }
    
    public final void setTR(int p0) {
    }
    
    public final int getTG() {
        return 0;
    }
    
    public final void setTG(int p0) {
    }
    
    public final int getTB() {
        return 0;
    }
    
    public final void setTB(int p0) {
    }
    
    public final float getTBegin() {
        return 0.0F;
    }
    
    public final void setTBegin(float p0) {
    }
    
    public final float getTEnd() {
        return 0.0F;
    }
    
    public final void setTEnd(float p0) {
    }
    
    public final boolean getHasTextLabel() {
        return false;
    }
    
    public final void setHasTextLabel(boolean p0) {
    }
    
    public final int getTextLabelColor() {
        return 0;
    }
    
    public final void setTextLabelColor(int p0) {
    }
    
    public final boolean getVariableLab() {
        return false;
    }
    
    public final void setVariableLab(boolean p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getVariableLabType() {
        return null;
    }
    
    public final void setVariableLabType(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getVariableLabText() {
        return null;
    }
    
    public final void setVariableLabText(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final float getVariableLabLeft() {
        return 0.0F;
    }
    
    public final void setVariableLabLeft(float p0) {
    }
    
    public final float getVariableLabTop() {
        return 0.0F;
    }
    
    public final void setVariableLabTop(float p0) {
    }
    
    public final float getVariableLabWidth() {
        return 0.0F;
    }
    
    public final void setVariableLabWidth(float p0) {
    }
    
    public final float getVariableLabHeight() {
        return 0.0F;
    }
    
    public final void setVariableLabHeight(float p0) {
    }
    
    public final int getStrokeR() {
        return 0;
    }
    
    public final void setStrokeR(int p0) {
    }
    
    public final int getStrokeG() {
        return 0;
    }
    
    public final void setStrokeG(int p0) {
    }
    
    public final int getStrokeB() {
        return 0;
    }
    
    public final void setStrokeB(int p0) {
    }
    
    public final int getStrokeWidth() {
        return 0;
    }
    
    public final void setStrokeWidth(int p0) {
    }
    
    public final int getPExtend() {
        return 0;
    }
    
    public final void setPExtend(int p0) {
    }
    
    public final int getExtendSection() {
        return 0;
    }
    
    public final void setExtendSection(int p0) {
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
    
    public final int getKernelFrame() {
        return 0;
    }
    
    public final void setKernelFrame(int p0) {
    }
    
    public final boolean validate() {
        return false;
    }
    
    private final int kernelFrame() {
        return 0;
    }
    
    public final int getTextColor() {
        return 0;
    }
    
    public final int getTextStrokeColor() {
        return 0;
    }
    
    public final void fillPasteDescription(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.PasteDescriptor descriptor) {
    }
    
    public DynamicImage() {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u001a\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0000\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J\u0006\u0010\u0007\u001a\u00020\bR\u000e\u0010\u0003\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\t"}, d2 = {"Lcom/trinity/sample/entity/DynamicImage$Companion;", "", "()V", "TYPE_FACE", "", "TYPE_NORMAL", "TYPE_TEXT", "getTextOnlyConfig", "Lcom/trinity/sample/entity/DynamicImage;", "app_debug"})
    public static final class Companion {
        
        @org.jetbrains.annotations.NotNull()
        public final com.trinity.sample.entity.DynamicImage getTextOnlyConfig() {
            return null;
        }
        
        private Companion() {
            super();
        }
    }
}