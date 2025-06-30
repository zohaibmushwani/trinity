package com.trinity.sample.text;

import java.lang.System;

@kotlin.Metadata(mv = {1, 1, 16}, bv = {1, 0, 3}, k = 1, d1 = {"\u0000R\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\b\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0010\r\n\u0000\n\u0002\u0010\u000b\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0000\u0018\u00002\u00020\u0001B\u000f\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004B\u0019\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u00a2\u0006\u0002\u0010\u0007B!\b\u0016\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u0012\b\u0010\u0005\u001a\u0004\u0018\u00010\u0006\u0012\u0006\u0010\b\u001a\u00020\t\u00a2\u0006\u0002\u0010\nJ\u000e\u0010\u000b\u001a\u00020\f2\u0006\u0010\r\u001a\u00020\tJ\n\u0010\u000e\u001a\u0004\u0018\u00010\u000fH\u0016J\b\u0010\u0010\u001a\u00020\u0011H\u0014J\n\u0010\u0012\u001a\u0004\u0018\u00010\u0013H\u0014J\n\u0010\u0014\u001a\u0004\u0018\u00010\u0015H\u0016J\u0006\u0010\u0016\u001a\u00020\fJ\u0010\u0010\u0017\u001a\u00020\f2\u0006\u0010\u0018\u001a\u00020\u0019H\u0016J\u000e\u0010\u001a\u001a\u00020\f2\u0006\u0010\r\u001a\u00020\tJ\u0016\u0010\u001a\u001a\u00020\f2\u0006\u0010\u001b\u001a\u00020\t2\u0006\u0010\u001c\u001a\u00020\tJ\u001a\u0010\u001d\u001a\u00020\f2\u0006\u0010\u001e\u001a\u00020\u000f2\b\u0010\u001f\u001a\u0004\u0018\u00010 H\u0016\u00a8\u0006!"}, d2 = {"Lcom/trinity/sample/text/AutoResizingEditText;", "Lcom/trinity/sample/text/AutoResizingTextView;", "context", "Landroid/content/Context;", "(Landroid/content/Context;)V", "attrs", "Landroid/util/AttributeSet;", "(Landroid/content/Context;Landroid/util/AttributeSet;)V", "defStyleAttr", "", "(Landroid/content/Context;Landroid/util/AttributeSet;I)V", "extendSelection", "", "index", "getAccessibilityClassName", "", "getDefaultEditable", "", "getDefaultMovementMethod", "Landroid/text/method/MovementMethod;", "getText", "Landroid/text/Editable;", "selectAll", "setEllipsize", "ellipsis", "Landroid/text/TextUtils$TruncateAt;", "setSelection", "start", "stop", "setText", "text", "type", "Landroid/widget/TextView$BufferType;", "app_debug"})
public final class AutoResizingEditText extends com.trinity.sample.text.AutoResizingTextView {
    private java.util.HashMap _$_findViewCache;
    
    @java.lang.Override()
    protected boolean getDefaultEditable() {
        return false;
    }
    
    @org.jetbrains.annotations.Nullable()
    @java.lang.Override()
    protected android.text.method.MovementMethod getDefaultMovementMethod() {
        return null;
    }
    
    @org.jetbrains.annotations.Nullable()
    @java.lang.Override()
    public android.text.Editable getText() {
        return null;
    }
    
    @java.lang.Override()
    public void setText(@org.jetbrains.annotations.NotNull()
    java.lang.CharSequence text, @org.jetbrains.annotations.Nullable()
    android.widget.TextView.BufferType type) {
    }
    
    /**
     * Convenience for [Selection.setSelection].
     */
    public final void setSelection(int start, int stop) {
    }
    
    /**
     * Convenience for [Selection.setSelection].
     */
    public final void setSelection(int index) {
    }
    
    /**
     * Convenience for [Selection.selectAll].
     */
    public final void selectAll() {
    }
    
    /**
     * Convenience for [Selection.extendSelection].
     */
    public final void extendSelection(int index) {
    }
    
    @java.lang.Override()
    public void setEllipsize(@org.jetbrains.annotations.NotNull()
    android.text.TextUtils.TruncateAt ellipsis) {
    }
    
    @org.jetbrains.annotations.Nullable()
    @java.lang.Override()
    public java.lang.CharSequence getAccessibilityClassName() {
        return null;
    }
    
    public AutoResizingEditText(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        super(null);
    }
    
    public AutoResizingEditText(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs) {
        super(null);
    }
    
    public AutoResizingEditText(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.Nullable()
    android.util.AttributeSet attrs, int defStyleAttr) {
        super(null);
    }
}