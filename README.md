# PizzeriaApp — Semana 6

Desarrollo App Móviles I (PMY2201) — Actividad sumativa "Avanzando hacia Android Studio".

Aplicación Android (Kotlin + Jetpack Compose) que integra la lógica del sistema de pizzería de las
semanas 1 a 3, organizada en módulos Gradle. En la semana 6 se agregan **animaciones Fade In/Out**
entre pantallas, un **menú desplegable** en la barra superior y **notificaciones de progreso** con
mensajes mientras se cargan o procesan datos.

> **Nota sobre el contexto:** las instrucciones de la semana 6 (forma B) piden gestionar
> "clientes, productos y pedidos" y el "registro de pedidos", por lo que se mantuvo el caso de la
> pizzería trabajado desde la semana 1.

## Semana 6: animaciones, menú y progreso

Todo está en `ui/src/main/java/cl/duoc/pizzeriaapp/ui/AppPizzeria.kt`, salvo los mensajes de
progreso, que publica `PizzeriaViewModel`.

### Paso 1 — Animaciones Fade In/Out (`AnimatedVisibility`)

- Cada pantalla está dentro de un `AnimatedVisibility`; solo la elegida es visible.
- **Fade In al iniciar:** mientras se cargan los datos se muestra el indicador de carga; cuando el
  ViewModel publica el primer estado, la pantalla de inicio aparece con `fadeIn`.
- **Fade Out al cambiar de pantalla:** la pantalla anterior se desvanece con `fadeOut` (250 ms) y la
  nueva aparece con `fadeIn` (400 ms) con un retraso igual al Fade Out, así no se mezclan.
- La barra de progreso también aparece y desaparece con Fade In/Out.

### Paso 2 — Menú desplegable (`DropdownMenu`)

- Botón ⋮ (`MoreVert`) en la `TopAppBar`. Opciones con ícono: **Inicio** (`Home`), **Clientes**
  (`Person`), **Productos** (`List`) y **Pedidos** (`ShoppingCart`), más **Generar resumen** (`Refresh`).
- La opción de la pantalla actual aparece deshabilitada; "Generar resumen" se deshabilita mientras
  hay una operación en curso.
- Fuera del inicio, la flecha ← de la barra vuelve a la pantalla principal.
- Los íconos vienen de `material-icons-core` (agregado al catálogo y a `ui/build.gradle.kts`).

### Paso 3 — Notificaciones de progreso

| Momento | Indicador | Mensaje |
|---|---|---|
| Al abrir la app | `CircularProgressIndicator` centrado | Cargando datos... |
| Registrar cliente | `LinearProgressIndicator` bajo la barra | Registrando cliente... |
| Registrar pedido | `LinearProgressIndicator` bajo la barra | Registrando pedido... |
| Menú → Generar resumen | `LinearProgressIndicator` bajo la barra | Generando resumen... |

- El ViewModel publica el mensaje en `EstadoPantalla.mensajeCarga` (LiveData). La pantalla muestra
  el indicador mientras no es `null`; al terminar la operación se publica un estado sin mensaje y el
  indicador se oculta. Mientras tanto los botones de registro quedan deshabilitados.
- **Demora simulada:** los datos están en memoria y responden al instante, por lo que el ViewModel
  espera `DEMORA_DATOS_MS` (800 ms) antes de consultar el módulo `:datos`, como lo haría con una base
  de datos o un servidor. La espera es una corrutina (`delay`) en el hilo principal, que no lo
  bloquea; la lógica sigue ejecutándose en el hilo de datos.

### Paso 4 — Integración

- El menú navega a las pantallas que usan las funciones ya implementadas: registro y listado de
  clientes, catálogo e inventario, registro y listado de pedidos.
- Cada navegación activa las animaciones; cada registro muestra el progreso y, al terminar, el aviso
  (Snackbar) con el resultado.
- "Generar resumen" lleva al inicio, muestra "Generando resumen..." y actualiza el resumen.

### Paso 5 — Pruebas en el AVD

| # | Prueba | Resultado esperado | Resultado |
|---|---|---|---|
| 1 | Abrir la app | "Cargando datos..." con indicador circular; luego el inicio aparece con Fade In | Correcto (capturas 1 y 2) |
| 2 | Abrir el menú ⋮ | Se despliegan 5 opciones con ícono; "Inicio" deshabilitada | Correcto (captura 3) |
| 3 | Menú → Clientes | El inicio se desvanece y aparece Clientes; título y flecha ← en la barra | Correcto (la captura 4 muestra la transición inversa, Clientes → Inicio) |
| 4 | Registrar cliente válido | Barra "Registrando cliente..."; luego aviso y cliente al inicio de la lista | Correcto (captura 5) |
| 5 | Registrar cliente repetido | Barra de progreso; luego aviso de error, sin duplicar | Correcto: aviso de error, no se duplicó |
| 6 | Menú → Pedidos y registrar pedido | Barra "Registrando pedido..."; luego aviso y pedido en la lista | Correcto (captura 6) |
| 7 | Pedido sin ingredientes suficientes | Barra de progreso; luego aviso de error con los faltantes | Correcto (captura 7) |
| 8 | Menú → Productos | Catálogo e inventario actualizado tras el pedido | Correcto (capturas 8 y 9) |
| 9 | Menú → Generar resumen | Vuelve al inicio, "Generando resumen..." y resumen actualizado | Correcto (captura 10) |
| 10 | Flecha ← | Vuelve al inicio con Fade Out/In | Correcto |
| 11 | Girar la pantalla | Se conservan la pantalla actual y los datos | Correcto (captura 11) |

## Entorno

| Elemento | Configuración |
|---|---|
| Sistema operativo | CachyOS (Arch Linux) |
| IDE | Android Studio Rabbit 2 (2026.2.2 Patch 1) |
| Build | Gradle 9.6.0 con Kotlin DSL, catálogo de versiones (`gradle/libs.versions.toml`), AGP 9.5.1 |
| Kotlin | 2.2.10 |
| SDK mínimo / compilación / destino | API 24 / API 37 / API 37 |
| AVD | Pixel 4, imagen x86_64 API 36 Google APIs |

## Ejecución

1. Abrir la carpeta del proyecto en Android Studio y esperar el *Gradle sync*.
2. Elegir el AVD y presionar **Run ▶** (configuración `app`).

Pruebas unitarias de todos los módulos: `./gradlew test` (30 pruebas).

## Estructura modular

```
:app ──▶ :ui ──▶ :datos ──▶ :utilidades
              └──────────────▶ :utilidades
```

Las dependencias van en un solo sentido: la lógica no conoce la interfaz, y las utilidades no
dependen de ningún otro módulo. Están declaradas en `settings.gradle.kts`.

| Módulo | Tipo | Contenido |
|---|---|---|
| `app` | Aplicación | `MainActivity` y `AndroidManifest.xml`. Genera el APK y conecta el ViewModel con la pantalla |
| `ui` | Android Library + Compose | `AppPizzeria` (barra, menú, progreso y animaciones), `Pantallas` (inicio, clientes, productos, pedidos), `PizzeriaViewModel`, `EstadoPantalla`, `mensajeResumen`, tema |
| `datos` | Android Library | Paquetes `modelo` (`Cliente`, `Producto` y subclases, `Pedido`, `Catalogo`), `promociones`, `inventario`, `reflexion` y `datos` (`Pizzeria`, `RegistroClientes`, `ResumenPizzeria`, datos iniciales) |
| `utilidades` | Android Library | Validaciones con regex, formato de montos y fechas, `erroresCliente`, manejo de errores (`Resultado`, `intentar`) |

`datos` y `utilidades` no usan APIs de Android; se dejaron como Android Library (y no como módulos
Kotlin puros) para compilarlos igual que `app`, con el mismo JDK y desugaring de `java.time`.

### Dependencias entre módulos (`api` vs `implementation`)

- `:ui` declara `api(project(":datos"))` porque el ViewModel y la pantalla exponen tipos de `:datos`
  (`Cliente`, `Producto`, `ResumenPizzeria`), que `MainActivity` también necesita ver.
- `:ui` declara `implementation(project(":utilidades"))` porque solo la usa internamente.
- `:datos` declara `implementation(project(":utilidades"))` y `implementation(libs.kotlin.reflect)`.

## Dependencias (catálogo `gradle/libs.versions.toml`)

| Librería | Versión | Módulo | Uso |
|---|---|---|---|
| Jetpack Compose (BOM) | 2026.02.01 | `ui`, `app` | `ui`, `material3`, `material-icons-core`, `ui-tooling-preview` |
| Lifecycle ViewModel / LiveData | 2.11.0 | `ui` (`api`) | `PizzeriaViewModel`, `viewModelScope`, `MutableLiveData` |
| Compose runtime-livedata | (BOM) | `app` | `observeAsState()` en `MainActivity` |
| Activity KTX | 1.8.0 | `app` | `by viewModels()` |
| Kotlin Coroutines (Android) | 1.11.0 | `ui` | `launch`, `withContext`, `Dispatchers` |
| kotlin-reflect | 2.2.10 | `datos` | Lectura de `@Promocionable` |
| desugar_jdk_libs | 2.1.5 | todos | `java.time` desde la API 24 |

Todas las versiones de Lifecycle se unificaron en 2.11.0 (antes `lifecycle-runtime-ktx` estaba en 2.6.1).

## Flujo de datos

```
Usuario ─▶ AppPizzeria ─(onRegistrarCliente / onRegistrarPedido / onGenerarResumen)─▶ MainActivity ─▶ PizzeriaViewModel
                ▲                                                                          │
                └──── observeAsState ◀──── LiveData<EstadoPantalla> ◀── corrutina ◀── Pizzeria (:datos)
```

- **`AppPizzeria`** y las pantallas no guardan datos ni llaman a la lógica: recibe un `EstadoPantalla` y avisa de
  las acciones del usuario mediante funciones.
- **`PizzeriaViewModel`** ejecuta la lógica en una corrutina sobre un único hilo de fondo
  (`Dispatchers.Default.limitedParallelism(1)`): el hilo principal queda libre para la interfaz y
  las operaciones se ejecutan de a una, por lo que nunca modifican las listas al mismo tiempo.
  Después publica un `EstadoPantalla` nuevo en su `LiveData`.
- **`EstadoPantalla`** es una copia inmutable de los datos (no las instancias mutables de `Pedido`
  o `Inventario`), así la pantalla nunca lee datos a medio modificar.
- **`MainActivity`** obtiene el ViewModel con `by viewModels()`, observa el `LiveData` con
  `observeAsState()` y conecta las acciones de la pantalla con los métodos del ViewModel.

## Pantallas

| Pantalla | Contenido |
|---|---|
| **Inicio** | Mensaje de bienvenida (`Greeting`, texto en `ui/src/main/res/values/strings.xml`) y **resumen**: *"Hay N clientes registrados y M pedidos realizados. Último cliente registrado: X."*, que se recalcula con cada estado que publica el ViewModel |
| **Clientes** | Formulario **Registrar cliente** (nombre, teléfono, correo y dirección; valida al instante con `erroresCliente` de `:utilidades`, y `:datos` vuelve a validar al registrar) y lista de clientes, los más recientes primero |
| **Productos** | Catálogo con precio y categoría (★ = en promoción) e **inventario** con alertas de stock y los últimos movimientos |
| **Pedidos** | Formulario **Nuevo pedido** (cliente, por defecto el último registrado; producto; cantidad) y lista de pedidos, los más recientes primero |

Las confirmaciones y los rechazos (cliente repetido, ingredientes insuficientes) se muestran con
un Snackbar de Material Design.

## Manejo de errores

- La lógica rechaza datos con `require` / `check` (excepciones).
- `intentar { }` (`:utilidades`) convierte esos rechazos en `Resultado.Fallo(mensaje)`, que la
  pantalla muestra en vez de cerrar la app. No captura `CancellationException` (rompería la
  cancelación de corrutinas) ni otros errores de programación, para que queden visibles en Logcat.
- El registro de clientes y pedidos devuelve tipos sellados (`ResultadoCliente`,
  `ResultadoRegistro`) que la interfaz revisa con `when`.

## Pruebas unitarias (30)

| Módulo | Clase | Pruebas | Qué verifica |
|---|---|---|---|
| `utilidades` | `ValidacionesTest` | 7 | Teléfono, correo, fechas y formato de montos |
| `utilidades` | `ErroresClienteTest` | 2 | Validación del formulario de cliente |
| `utilidades` | `ErroresTest` | 4 | `intentar`: éxito, fallos, cancelación y errores de programación |
| `datos` | `PedidoTest` | 8 | Totales, promociones, combinación de pedidos e inventario |
| `datos` | `ClientesTest` | 6 | Registro sin duplicados, resumen y último cliente |
| `ui` | `MensajeResumenTest` | 3 | Texto del resumen (singular/plural, sin datos, demostración) |

## Mejoras por la retroalimentación de la Semana 4

- **Organización del código:** el proyecto pasó de paquetes dentro de `app` a cuatro módulos Gradle
  con responsabilidades separadas. Se corrigió `PantallaPizzeria.kt`, que estaba en la carpeta
  `theme` con `package ...ui`.
- **Ejecución y verificación:** además de compilar, cada módulo tiene pruebas y la app se probó en
  el AVD (ver capturas).
- **Configuración de dependencias:** versiones centralizadas en el catálogo, una sola versión de
  Lifecycle y `api`/`implementation` según lo que cada módulo expone.

## Supuestos

- Los datos se guardan en memoria. Gracias al ViewModel **se conservan al girar la pantalla**
  (en la semana 4 se perdían), pero se pierden al cerrar la app.
- Al abrir la app se cargan datos de demostración: 2 clientes y 2 pedidos (uno combinado).
- "Último cliente registrado" es el último en registrarse, no el del último pedido. Un cliente
  repetido (mismo nombre y correo) no se duplica ni cambia el último.
- "Pedidos realizados" cuenta los pedidos guardados; dos pedidos combinados cuentan como uno.
- Desde el formulario, cada pedido tiene un producto (1 a 10 unidades) con la fecha de hoy.
- Promoción vigente del 01-11-2026 al 30-11-2026. Las reglas de negocio (IVA 19 %, descuentos,
  rangos) son las de semanas anteriores.

## Capturas

`capturas/capturas_desarrollo_mobile_s6.pdf` (AVD Pixel 4, API 36) contiene:

1. Carga inicial: indicador circular con "Cargando datos..."
2. Pantalla de inicio apareciendo con Fade In (a mitad de la animación)
3. Menú ⋮ desplegado con sus íconos
4. Transición de Clientes a Inicio (Fade Out/In a mitad de la animación)
5. Registro de cliente: barra "Registrando cliente..." y aviso de éxito
6. Registro de pedido: barra "Registrando pedido..." y pedido N° 1004 en la lista
7. Pedido rechazado por falta de ingredientes (aviso de error)
8. Productos: catálogo
9. Productos: inventario actualizado y últimos movimientos
10. Generar resumen: "Generando resumen..." y resumen actualizado
11. Pantalla y datos conservados después de girar el teléfono
12. Pruebas unitarias: 30 de 30 exitosas (reportes de Gradle por módulo)

Para capturar las animaciones a mitad de camino se usó la escala de duración de animador del
emulador en 10x (Opciones para desarrolladores), y para los indicadores de progreso se aumentó
temporalmente `DEMORA_DATOS_MS`. Ambos se volvieron a sus valores normales (1x y 800 ms).
