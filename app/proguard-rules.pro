-keepattributes *Annotation*,Signature
-keep,includedescriptorclasses class com.example.registroincidencias.data.Incidencia { *; }
-keepclassmembers class **$$serializer { *; }
-keepclassmembers class kotlinx.serialization.** { *; }
-keep class com.example.registroincidencias.MainActivity { *; }
-keep class com.example.registroincidencias.**Location** { *; }

-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
