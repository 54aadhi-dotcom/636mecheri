# 636mecheri Lean Release R8 Keep Rules (DCE Phase 4A)
-keepattributes *Annotation*

# Room Database (KSP generates AppDatabase_Impl instantiated via reflection)
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.mecheri636.offline.data.db.AppDatabase_Impl { *; }
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# CameraX (camera-camera2 DefaultProvider reflection hook; AAR consumer rules handle the rest)
-keep class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**

# ZXing (pure Java, zero reflection; suppress optional desktop warnings only)
-dontwarn com.google.zxing.**

# Fix Release R8 crash: CompositionLocal LocalLifecycleOwner not present (AndroidX b/336842920)
-keep class androidx.compose.ui.platform.AndroidCompositionLocals_androidKt { *; }
-keep class androidx.lifecycle.compose.LocalLifecycleOwnerKt { *; }
-keep class * extends androidx.lifecycle.ViewModel { public <init>(...); }
-keep class * extends androidx.lifecycle.AndroidViewModel { public <init>(...); }
