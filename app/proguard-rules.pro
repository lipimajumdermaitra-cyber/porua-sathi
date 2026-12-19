# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.poruasathi.app.**$$serializer { *; }
-keepclassmembers class com.poruasathi.app.** { *** Companion; }

# PdfBox-Android
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn org.bouncycastle.**

# Tesseract4Android
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }
