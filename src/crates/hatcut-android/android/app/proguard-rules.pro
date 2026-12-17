# UniFFI's Kotlin bindings reach the Rust library through JNA, which finds the bindings' native
# functions and structures by reflection: keep both.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class online.aiwolfie.hatcut.core.** { *; }
# The JNI entry point the native library names: Java_online_aiwolfie_hatcut_NativeContext_init
-keep class online.aiwolfie.hatcut.NativeContext { native <methods>; }
-dontwarn java.awt.**
