package com.trinity.sample.entity;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000F\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0010\t\n\u0002\b\b\n\u0002\u0010!\n\u0002\u0018\u0002\n\u0002\b\u0005\n\u0002\u0010\b\n\u0002\b\u0005\n\u0002\u0010\u0007\n\u0002\b\u0005\n\u0002\u0010\u000b\n\u0002\b\u0015\n\u0002\u0018\u0002\n\u0002\b\u0017\b\u0016\u0018\u0000 N2\u00020\u0001:\u0001NB\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\b\u0010M\u001a\u00020\u0016H\u0016R\u001a\u0010\u0005\u001a\u00020\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0007\u0010\b\"\u0004\b\t\u0010\nR\u001a\u0010\u000b\u001a\u00020\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\f\u0010\b\"\u0004\b\r\u0010\nR \u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\u00100\u000fX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0011\u0010\u0012\"\u0004\b\u0013\u0010\u0014R\u001a\u0010\u0015\u001a\u00020\u0016X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u0017\u0010\u0018\"\u0004\b\u0019\u0010\u001aR\u001a\u0010\u001b\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b\u001d\u0010\u001e\"\u0004\b\u001f\u0010 R\u000e\u0010!\u001a\u00020\"X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u001a\u0010#\u001a\u00020\"X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b#\u0010$\"\u0004\b%\u0010&R\u001a\u0010\'\u001a\u00020\u0016X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b(\u0010\u0018\"\u0004\b)\u0010\u001aR\u001a\u0010*\u001a\u00020\"X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b+\u0010$\"\u0004\b,\u0010&R\u001a\u0010-\u001a\u00020\u0003X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b.\u0010/\"\u0004\b0\u0010\u0004R\u001a\u00101\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b2\u0010\u001e\"\u0004\b3\u0010 R\u001a\u00104\u001a\u00020\u0006X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b5\u0010\b\"\u0004\b6\u0010\nR \u00107\u001a\b\u0012\u0004\u0012\u0002080\u000fX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b9\u0010\u0012\"\u0004\b:\u0010\u0014R\u001a\u0010;\u001a\u00020\u0016X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b<\u0010\u0018\"\u0004\b=\u0010\u001aR\u001a\u0010>\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\b?\u0010\u001e\"\u0004\b@\u0010 R\u001a\u0010A\u001a\u00020\u0016X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bB\u0010\u0018\"\u0004\bC\u0010\u001aR\u001a\u0010D\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bE\u0010\u001e\"\u0004\bF\u0010 R\u001a\u0010G\u001a\u00020\u0016X\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bH\u0010\u0018\"\u0004\bI\u0010\u001aR\u001a\u0010J\u001a\u00020\u001cX\u0086\u000e\u00a2\u0006\u000e\n\u0000\u001a\u0004\bK\u0010\u001e\"\u0004\bL\u0010 \u00a8\u0006O"}, d2 = {"Lcom/trinity/sample/entity/EffectPaste;", "Lcom/trinity/sample/entity/EffectBase;", "path", "", "(Ljava/lang/String;)V", "duration", "", "getDuration", "()J", "setDuration", "(J)V", "end", "getEnd", "setEnd", "frameArray", "", "Lcom/trinity/sample/entity/Frame;", "getFrameArray", "()Ljava/util/List;", "setFrameArray", "(Ljava/util/List;)V", "height", "", "getHeight", "()I", "setHeight", "(I)V", "heightRatio", "", "getHeightRatio", "()F", "setHeightRatio", "(F)V", "isPasteReady", "", "isTrack", "()Z", "setTrack", "(Z)V", "kernelFrame", "getKernelFrame", "setKernelFrame", "mirror", "getMirror", "setMirror", "name", "getName", "()Ljava/lang/String;", "setName", "rotation", "getRotation", "setRotation", "start", "getStart", "setStart", "timeArray", "Lcom/trinity/sample/entity/FrameTime;", "getTimeArray", "setTimeArray", "width", "getWidth", "setWidth", "widthRatio", "getWidthRatio", "setWidthRatio", "x", "getX", "setX", "xRatio", "getXRatio", "setXRatio", "y", "getY", "setY", "yRatio", "getYRatio", "setYRatio", "getPasteType", "Companion", "app_debug"})
public class EffectPaste extends com.trinity.sample.entity.EffectBase {
    private boolean isPasteReady;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String name;
    private int width;
    private int height;
    private long start;
    private long end;
    private int x;
    private int y;
    private float rotation;
    private long duration;
    private int kernelFrame;
    @org.jetbrains.annotations.NotNull()
    private java.util.List<com.trinity.sample.entity.Frame> frameArray;
    @org.jetbrains.annotations.NotNull()
    private java.util.List<com.trinity.sample.entity.FrameTime> timeArray;
    private float xRatio;
    private float yRatio;
    private float widthRatio;
    private float heightRatio;
    private boolean mirror;
    private boolean isTrack;
    public static final int PASTE_TYPE_GIF = 0;
    public static final int PASTE_TYPE_TEXT = 1;
    public static final int PASTE_TYPE_CAPTION = 2;
    public static final com.trinity.sample.entity.EffectPaste.Companion Companion = null;
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String getName() {
        return null;
    }
    
    public final void setName(@org.jetbrains.annotations.NotNull()
    java.lang.String p0) {
    }
    
    public final int getWidth() {
        return 0;
    }
    
    public final void setWidth(int p0) {
    }
    
    public final int getHeight() {
        return 0;
    }
    
    public final void setHeight(int p0) {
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
    
    public final int getX() {
        return 0;
    }
    
    public final void setX(int p0) {
    }
    
    public final int getY() {
        return 0;
    }
    
    public final void setY(int p0) {
    }
    
    public final float getRotation() {
        return 0.0F;
    }
    
    public final void setRotation(float p0) {
    }
    
    public final long getDuration() {
        return 0L;
    }
    
    public final void setDuration(long p0) {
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
    
    public final float getXRatio() {
        return 0.0F;
    }
    
    public final void setXRatio(float p0) {
    }
    
    public final float getYRatio() {
        return 0.0F;
    }
    
    public final void setYRatio(float p0) {
    }
    
    public final float getWidthRatio() {
        return 0.0F;
    }
    
    public final void setWidthRatio(float p0) {
    }
    
    public final float getHeightRatio() {
        return 0.0F;
    }
    
    public final void setHeightRatio(float p0) {
    }
    
    public final boolean getMirror() {
        return false;
    }
    
    public final void setMirror(boolean p0) {
    }
    
    public final boolean isTrack() {
        return false;
    }
    
    public final void setTrack(boolean p0) {
    }
    
    public int getPasteType() {
        return 0;
    }
    
    public EffectPaste(@org.jetbrains.annotations.NotNull()
    java.lang.String path) {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0014\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0003\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0086T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0007"}, d2 = {"Lcom/trinity/sample/entity/EffectPaste$Companion;", "", "()V", "PASTE_TYPE_CAPTION", "", "PASTE_TYPE_GIF", "PASTE_TYPE_TEXT", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}