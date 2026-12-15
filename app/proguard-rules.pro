# HexBin R8 DEX Bytecode Optimization & Obfuscation Rules (AGP 9.1+)

# Mask local source filenames in stack traces while preserving Play Console mapping deobfuscation.
# (AGP 9.1 proguard-android-optimize.txt already keeps LineNumberTable, SourceFile, Signature,
#  InnerClasses, EnclosingMethod, and RuntimeVisible* annotations without RuntimeInvisibleAnnotations.)
-renamesourcefileattribute SourceFile

# Strip verbose and debug logs in release DEX bytecode while preserving warnings and errors.
-assumenosideeffects class android.util.Log {
  public static int v(...);
  public static int d(...);
}

# Preserve Firestore DTO field/accessor names for DocumentSnapshot.toObject() / set() reflection
# while still allowing R8 full-mode class name obfuscation and repackaging.
-keepclassmembers class com.example.model.CloudBinaryRecord { *; }
-keepclassmembers class com.example.model.CloudBookmarkRecord { *; }
-keepclassmembers class com.example.model.ProMemberRecord { *; }

# Suppress benign third-party warnings during R8 full-mode shrinking
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
