# kotlinx.serialization genera serializadores por reflexión sobre los nombres
# de los campos: si R8 los renombra, el JSON de la API deja de parsear.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class pe.gaudi.admin.datos.remoto.** {
    *** Companion;
    <fields>;
}
-keepclasseswithmembers class pe.gaudi.admin.datos.remoto.** {
    kotlinx.serialization.KSerializer serializer(...);
}
