package com.trinity.sample.view;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u00006\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\t\n\u0002\b\u0007\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\u0010 \n\u0000\bf\u0018\u00002\u00020\u0001J\u0010\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u0005H&J \u0010\u0006\u001a\u00020\u00072\u0006\u0010\u0004\u001a\u00020\u00052\u0006\u0010\b\u001a\u00020\t2\u0006\u0010\n\u001a\u00020\tH&J\u0018\u0010\u000b\u001a\u00020\u00072\u0006\u0010\f\u001a\u00020\u00052\u0006\u0010\r\u001a\u00020\u0005H&J(\u0010\u000e\u001a\u00020\u00072\u0006\u0010\f\u001a\u00020\u00052\u0006\u0010\r\u001a\u00020\u00052\u0006\u0010\b\u001a\u00020\t2\u0006\u0010\n\u001a\u00020\tH&J\u0018\u0010\u000f\u001a\u00020\u00032\u0006\u0010\u0010\u001a\u00020\u00112\u0006\u0010\u0012\u001a\u00020\u0011H&J\"\u0010\u0013\u001a\u00020\u00032\u0018\u0010\u0014\u001a\u0014\u0012\n\u0012\b\u0012\u0004\u0012\u00020\u00070\u0016\u0012\u0004\u0012\u00020\u00030\u0015H&\u00a8\u0006\u0017"}, d2 = {"Lcom/trinity/sample/view/PasteManager;", "", "addPaste", "", "path", "", "addPasteWithStartTime", "Lcom/trinity/sample/view/PasteController;", "startTime", "", "duration", "addSubtitle", "text", "font", "addSubtitleWithStartTime", "setDisplaySize", "width", "", "height", "setOnPasteRestoreListener", "l", "Lkotlin/Function1;", "", "app_debug"})
public abstract interface PasteManager {
    
    public abstract void addPaste(@org.jetbrains.annotations.NotNull()
    java.lang.String path);
    
    @org.jetbrains.annotations.NotNull()
    public abstract com.trinity.sample.view.PasteController addPasteWithStartTime(@org.jetbrains.annotations.NotNull()
    java.lang.String path, long startTime, long duration);
    
    @org.jetbrains.annotations.NotNull()
    public abstract com.trinity.sample.view.PasteController addSubtitle(@org.jetbrains.annotations.NotNull()
    java.lang.String text, @org.jetbrains.annotations.NotNull()
    java.lang.String font);
    
    @org.jetbrains.annotations.NotNull()
    public abstract com.trinity.sample.view.PasteController addSubtitleWithStartTime(@org.jetbrains.annotations.NotNull()
    java.lang.String text, @org.jetbrains.annotations.NotNull()
    java.lang.String font, long startTime, long duration);
    
    public abstract void setDisplaySize(int width, int height);
    
    public abstract void setOnPasteRestoreListener(@org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.util.List<? extends com.trinity.sample.view.PasteController>, kotlin.Unit> l);
}