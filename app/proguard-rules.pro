# Room, Media3, Compose y WorkManager traen sus propias reglas.

# La página de la pantalla Mementos llama a estos métodos
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }

# Glance distingue los widgets por el nombre de su clase: si R8 funde o renombra las dos colas, ambas salen iguales
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { <init>(); }
