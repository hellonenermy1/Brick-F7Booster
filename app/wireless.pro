# Keep diagnostics and test names stable. Only remove unreachable classes.
-dontobfuscate
-dontoptimize
-keep class com.brick.** { *; }
-keep class f7.core.** { *; }
-keep class io.github.muntashirakon.adb.AbsAdbConnectionManager { *; }
-keep class org.conscrypt.** { *; }
-keep class io.github.muntashirakon.adb.SslUtils { *; }
-keep class androidx.test.** { *; }
-keep class org.junit.** { *; }
-keep class junit.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
# Conscrypt adapters for KitKat or older. Neither runs on minSdk 33.
-dontwarn com.android.org.conscrypt.SSLParametersImpl
-dontwarn org.apache.harmony.xnet.provider.jsse.SSLParametersImpl
-keep class io.github.muntashirakon.adb.PairingAuthCtx { *; }
-keep class io.github.muntashirakon.adb.PairingConnectionCtx { *; }
-keep class io.github.muntashirakon.crypto.spake2.** { *; }
