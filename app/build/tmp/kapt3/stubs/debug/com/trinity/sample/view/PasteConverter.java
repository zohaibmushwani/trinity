package com.trinity.sample.view;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000@\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0003\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u000b\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0006\u0018\u0000 \u001a2\u00020\u0001:\u0001\u001aB\u0005\u00a2\u0006\u0002\u0010\u0002J\u0016\u0010\u0007\u001a\u00020\b2\u0006\u0010\t\u001a\u00020\n2\u0006\u0010\u000b\u001a\u00020\fJ\u0016\u0010\r\u001a\u00020\b2\u0006\u0010\u000e\u001a\u00020\u000f2\u0006\u0010\u000b\u001a\u00020\fJ\u001e\u0010\u0010\u001a\u00020\b2\u0006\u0010\u000e\u001a\u00020\u000f2\u0006\u0010\u000b\u001a\u00020\f2\u0006\u0010\u0011\u001a\u00020\u0012J\u0016\u0010\u0013\u001a\u00020\b2\u0006\u0010\u0014\u001a\u00020\u00152\u0006\u0010\u000b\u001a\u00020\fJ\u0006\u0010\u0016\u001a\u00020\u0012J\u0016\u0010\u0017\u001a\u00020\b2\u0006\u0010\u0018\u001a\u00020\u00042\u0006\u0010\u0019\u001a\u00020\u0004R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0006\u001a\u00020\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u001b"}, d2 = {"Lcom/trinity/sample/view/PasteConverter;", "", "()V", "mDisplayHeight", "", "mDisplayWidth", "pasteWidth", "fillCaption", "", "caption", "Lcom/trinity/sample/entity/EffectCaption;", "descriptor", "Lcom/trinity/sample/entity/PasteDescriptor;", "fillDescription", "paste", "Lcom/trinity/sample/entity/EffectPaste;", "fillPaste", "restore", "", "fillText", "text", "Lcom/trinity/sample/entity/EffectText;", "isValid", "setConvertWidthAndHeight", "w", "h", "Companion", "app_debug"})
public final class PasteConverter {
    private int mDisplayWidth;
    private int mDisplayHeight;
    private int pasteWidth;
    private static final int DEFAULT_EDIT_SIZE = 640;
    public static final com.trinity.sample.view.PasteConverter.Companion Companion = null;
    
    public final void setConvertWidthAndHeight(int w, int h) {
    }
    
    public final void fillDescription(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.EffectPaste paste, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.PasteDescriptor descriptor) {
    }
    
    public final void fillPaste(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.EffectPaste paste, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.PasteDescriptor descriptor, boolean restore) {
    }
    
    public final void fillText(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.EffectText text, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.PasteDescriptor descriptor) {
    }
    
    public final void fillCaption(@org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.EffectCaption caption, @org.jetbrains.annotations.NotNull()
    com.trinity.sample.entity.PasteDescriptor descriptor) {
    }
    
    public final boolean isValid() {
        return false;
    }
    
    public PasteConverter() {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000\u0012\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\b\n\u0000\b\u0086\u0003\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000\u00a8\u0006\u0005"}, d2 = {"Lcom/trinity/sample/view/PasteConverter$Companion;", "", "()V", "DEFAULT_EDIT_SIZE", "", "app_debug"})
    public static final class Companion {
        
        private Companion() {
            super();
        }
    }
}