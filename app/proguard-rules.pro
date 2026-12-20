# Reglas de R8 para la versión release.

# Las funciones de la biblioteca estándar de Kotlin se compilan en clases "fachada" partidas en
# varias piezas (StringsKt__IndentKt, CollectionsKt__CollectionsKt, ...) que heredan unas de otras
# y no son públicas. R8 movía algunas de esas piezas a otro paquete y dejaba a su clase padre en el
# original; Android rechaza esa herencia (IllegalAccessError) y la app se cerraba al iniciar, cuando
# WorkManager crea su base Room. Conservar el nombre de esas clases evita que R8 las mueva; R8 puede
# igual eliminarlas si no se usan y optimizar su código.
-keep,allowshrinking,allowoptimization class kotlin.**Kt__**
