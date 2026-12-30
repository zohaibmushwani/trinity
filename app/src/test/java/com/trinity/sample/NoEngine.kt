package com.trinity.sample

import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.util.ReflectionHelpers

/** Tests of the view model run without the C++ engine, which is not built for this computer. Its calls do nothing. */
@Implements(className = "com.trinity.sample.engine.NativeEngine")
class NoEngine {
    companion object {
        @JvmStatic
        @Implementation
        @Suppress("FunctionName")
        fun __staticInitializer__() {
            val engine = Class.forName("com.trinity.sample.engine.NativeEngine", false, NoEngine::class.java.classLoader)
            ReflectionHelpers.setStaticField(engine, "INSTANCE", Shadow.newInstanceOf(engine))
        }
    }
}
