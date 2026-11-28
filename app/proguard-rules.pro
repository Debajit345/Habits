-keep class com.habits.app.** { *; }
-keepattributes *Annotation*
-keepclasseswithmembernames class com.habits.app.nativecore.NativeHabitsEngine {
    native <methods>;
}
