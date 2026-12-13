# PizzeriaApp — Semana 8

Desarrollo App Móviles I (PMY2201) — Actividad sumativa "Aplicando Android UI" (forma B).

Aplicación Android (Kotlin + Jetpack Compose + Material 3) del sistema de pizzería trabajado desde
la semana 1. En la semana 8 la app pasa a **una Activity por pantalla** conectadas con **intents
explícitos**, y se agregan los componentes fundamentales de Android: un **Service** en primer plano
que avisa al cliente cuando su pedido va en camino y cuando llega, un **Content Provider** con
permiso propio para compartir los pedidos, un **Broadcast Receiver** que sincroniza al conectarse a
Wi-Fi, un **intent implícito** para compartir pedidos y un **intent filter** para abrir la app desde
un enlace de confirmación. La arquitectura MVVM de la semana 7 se mantiene.

> **Nota sobre el contexto:** se mantuvo el caso de la pizzería de las semanas anteriores; las
> instrucciones de la forma B hablan de pedidos, clientes y repartidores.

## Dónde está cada requisito

| Criterio de la pauta | Implementación | Archivo(s) |
|---|---|---|
| **Activity** | 5 Activities: principal, pedidos, clientes, repartidores y productos | `app/.../actividades/` |
| **Service** | Servicio en primer plano (`shortService`) que sigue los pedidos en camino y notifica "en camino" y "entregado", aunque la app esté en segundo plano | `servicios/SeguimientoPedidoService.kt`, `SeguimientoReparto.kt`, `Notificaciones.kt` |
| **Content Provider** | Pedidos de solo lectura en `content://cl.duoc.pizzeriaapp.pedidos/pedidos[/N°]`, protegido con el permiso `LEER_PEDIDOS` (`signature`). Botón "Exportar" (CSV) | `proveedor/PedidosProvider.kt`, `ContratoPedidos.kt`, `AndroidManifest.xml` |
| **Broadcast Receiver** | Escucha `CONNECTIVITY_ACTION` con un `IntentFilter`; al pasar a Wi-Fi sincroniza y avisa | `receptores/ConexionWifiReceiver.kt`, `DetectorWifi.kt` |
| **UI con Compose y Material 3** | Pantalla principal con logo (`Image`), resumen (`Text`) y botones (`Button`) en `Column`/`Row`/`Box`; formulario con `OutlinedTextField` y validación en tiempo real; `LazyColumn` de pedidos con cliente, estado y botones | `ui/inicio/PantallaInicio.kt`, `ui/pedidos/PantallaPedidos.kt` |
| **Diseño adaptable** | Contenido con ancho máximo de 720 dp centrado; en pantallas anchas los botones de la principal van de a dos | `ui/comun/Componentes.kt`, `PantallaInicio.kt` |
| **Intents explícitos** | `Intent(this, PedidosActivity::class.java)` desde la principal; también hacia el servicio | `actividades/MainActivity.kt`, `SeguimientoPedidoService.iniciar` |
| **Intent implícito** | `ACTION_SEND` + `createChooser` para compartir un pedido o el CSV de todos | `actividades/PedidosActivity.kt` |
| **Intent filter** | `pizzeriaapp://pedido/1001` abre Pedidos, destaca el pedido y avisa su estado | `AndroidManifest.xml`, `PedidosActivity.atenderEnlace` |
| **Pruebas** | 77 unitarias y de integración (JVM) + 13 instrumentadas (emulador) | ver [Pruebas](#pruebas) |

## Arquitectura

```
┌─ :app ─────────────────────────────────────────────────────────────────────────────┐
│  actividades/  MainActivity ─(intent explícito)─▶ Pedidos/Clientes/Repartidores/    │
│                ProductosActivity (todas heredan de ActividadBase)                   │
│  servicios/    SeguimientoPedidoService ─▶ SeguimientoReparto (lógica pura)         │
│  proveedor/    PedidosProvider ─▶ FilasPedidos (lógica pura)                        │
│  receptores/   ConexionWifiReceiver ─▶ DetectorWifi (lógica pura)                   │
│  PizzeriaApplication: ContenedorDatos único, canales de notificación, receptor      │
└───────────── todos leen y escriben en el mismo ContenedorDatos ─────────────────────┘
┌─ :ui ── View (Compose) + ViewModel ─────────────────────────────────────────────────┐
│  PantallasApp (AppInicio, AppPedidos...) · MarcoPantalla · una pantalla por paquete  │
│  MainViewModel · PedidosViewModel · ClientesViewModel · RepartidoresViewModel ·      │
│  ConsultaViewModel                                                                   │
└───────────────────────── Flow ▲ │ suspend fun (solo interfaces) ────────────────────┘
┌─ :datos ── Model ───────────────┴─▼─────────────────────────────────────────────────┐
│  Cliente/Pedido/Producto/Repartidor · RegistroClientes · RegistroPedidos · Despacho  │
│  5 interfaces de repositorio + implementación en memoria (internal)                  │
└──────────────────────────────────────────────────────────────────────────────────────┘
:utilidades — validaciones (erroresCliente, errorCantidad, errorNotas), formato, Resultado
```

- **Un `ContenedorDatos` para todo** (en `PizzeriaApplication`): las Activities, el servicio, el
  proveedor y el receptor ven los mismos datos. Un pedido enviado a reparto en Pedidos aparece de
  inmediato en Repartidores, en el resumen de la principal y en el CSV del proveedor.
- **`:ui` no conoce las Activities**: avisa a dónde ir (`Destino`) o qué compartir, y la Activity
  arma el intent. Así las pantallas siguen siendo funciones de su estado y se prueban sin Android.
- **Componentes de Android delgados**: el Service, el Provider y el Receiver solo hacen lo propio de
  Android (ciclo de vida, Cursor, notificaciones); la lógica está en clases puras probadas con JUnit.

### Activities e intents

| Activity | Muestra | Se abre con |
|---|---|---|
| `MainActivity` | Logo, bienvenida, resumen y un botón por pantalla | Lanzador (`MAIN`/`LAUNCHER`) |
| `PedidosActivity` | Formulario de pedido y lista con avanzar, cancelar y compartir; botón Exportar | Intent explícito, notificación o enlace `pizzeriaapp://pedido/N°` |
| `ClientesActivity` | Formulario de cliente y lista | Intent explícito |
| `RepartidoresActivity` | Disponibilidad y pedido en curso de cada repartidor | Intent explícito |
| `ProductosActivity` | Catálogo e inventario | Intent explícito |

- Solo `MainActivity` y `PedidosActivity` (por el enlace) son `exported="true"`. `PedidosActivity`
  valida el esquema, el host y el número del enlace antes de usarlo.
- `ActividadBase.volver()`: si la pantalla se abrió desde un enlace (sin la principal debajo), la
  flecha abre la principal en vez de salir de la app. Las notificaciones usan `TaskStackBuilder`
  con `parentActivityName` para el mismo efecto.

### Service: `SeguimientoPedidoService`

1. Al tocar "Enviar a reparto", `PedidosViewModel` emite un evento (`Channel`) y `PedidosActivity`
   inicia el servicio con el N° del pedido.
2. El servicio pasa a primer plano (notificación fija "1 pedido en camino") y avisa: *"Luis Soto,
   tu pedido va en camino con Pedro."*
3. Espera la entrega: si se confirma en la app, la toma al instante; si no, la simula a los 20 s.
   Avisa *"tu pedido llegó"* y, si no quedan pedidos en camino, se detiene.

**Tipo `shortService`** (Android 14+): para tareas cortas que no deben interrumpirse, sin permisos
adicionales. Límite de unos 3 minutos: al cumplirse, `onTimeout` lo detiene y los pedidos que
sigan en camino se confirman a mano. Se descartaron `dataSync` y `specialUse` porque piden un
permiso más y no describen el uso. `START_NOT_STICKY`: los datos están en memoria y se pierden
con el proceso, así que recrear el servicio no tendría pedidos que seguir.

Notificaciones: tres canales (estado de los pedidos, seguimiento, sincronización) y el permiso
`POST_NOTIFICATIONS`, que se pide al entrar a Pedidos en Android 13+. Sin permiso, el servicio
funciona igual pero los avisos no se muestran.

### Content Provider: `PedidosProvider`

| URI | Devuelve |
|---|---|
| `content://cl.duoc.pizzeriaapp.pedidos/pedidos` | Todos los pedidos del día |
| `content://cl.duoc.pizzeriaapp.pedidos/pedidos/1001` | El pedido N° 1001 |

Columnas: `_id`, `cliente`, `correo`, `productos`, `total`, `estado`, `repartidor`, `fecha`.

- **Permiso propio `cl.duoc.pizzeriaapp.permission.LEER_PEDIDOS`**, `protectionLevel="signature"`:
  solo lo obtiene una app firmada con la misma llave (por ejemplo, una app de gestión de la misma
  empresa). Se eligió `signature` y no `dangerous` porque los pedidos traen nombres y correos de
  clientes: no basta con que el usuario acepte un diálogo.
- **Solo lectura**: `insert`, `update` y `delete` lanzan `UnsupportedOperationException`, y además
  exigen el permiso (`writePermission`).
- **Exportar** (barra de Pedidos): la app consulta su propio proveedor y comparte un CSV (separador
  `;`) con un intent implícito.

### Broadcast Receiver: `ConexionWifiReceiver`

- **Intent Filter** con `ConnectivityManager.CONNECTIVITY_ACTION`, registrado por código en
  `PizzeriaApplication` con `RECEIVER_NOT_EXPORTED` (otras apps no pueden enviarle broadcasts
  falsos).
- **Por qué por código y no en el manifest:** desde Android 7 los receptores del manifest ya no
  reciben `CONNECTIVITY_ACTION`. La alternativa moderna es `ConnectivityManager.NetworkCallback`,
  pero la actividad pide un Broadcast Receiver. Por lo mismo, el aviso funciona mientras el proceso
  de la app esté vivo.
- `DetectorWifi` avisa solo al **pasar** de "sin Wi-Fi" a "con Wi-Fi": el broadcast llega varias
  veces (al registrarse, al cambiar los datos móviles) y no se quiere un aviso por cada uno.

### UI con Material 3

- `MarcoPantalla` (común a todas las Activities): `TopAppBar` con título, flecha para volver y
  acciones; barra de progreso de la operación en curso; avisos en `Snackbar`; fade de la carga.
- **Formulario de pedido**: chips de cliente y producto (sin selección por defecto; bajo el botón
  se indica qué falta elegir), `OutlinedTextField` de cantidad y notas.
  Los errores se recalculan con cada letra (`errorCantidad`, `errorNotas` de `:utilidades`): el
  campo se pone rojo con el error debajo; sin error, muestra la ayuda o el contador `12/100`. El
  botón "Confirmar pedido" solo se habilita sin errores.
- **Lista de pedidos** (`LazyColumn`): N° de pedido, cliente (título), estado (descripción breve,
  por ejemplo "En camino con Pedro"), productos y total. El botón principal cambia según el estado
  ("Marcar listo", "Enviar a reparto", "Confirmar entrega"); "Cancelar" pide confirmación con un
  `AlertDialog`; el ícono comparte el pedido.
- **Diseño adaptable**: el contenido tiene un ancho máximo de 720 dp y queda centrado (en una
  tableta o en horizontal no hay líneas larguísimas); `BoxWithConstraints` pone los botones de la
  principal de a dos cuando hay al menos 480 dp de ancho.

## Principios aplicados

| Principio | Dónde se ve |
|---|---|
| **S** — Responsabilidad única | `Pizzeria` se dividió en `RegistroClientes`, `RegistroPedidos` y `Despacho` (S7). En la S8, `RegistroViewModel` se separó en `ClientesViewModel` y `PedidosViewModel` (uno por Activity), y la lógica del servicio, del proveedor y del receptor está en clases puras (`SeguimientoReparto`, `FilasPedidos`, `DetectorWifi`) separadas de las clases de Android |
| **O** — Abierto/cerrado | Para guardar en una base de datos basta otra implementación de las interfaces y cambiar `ContenedorDatos`; ViewModels y pantallas no cambian |
| **L** — Sustitución de Liskov | Los repositorios falsos de las pruebas reemplazan a los reales sin que los ViewModels lo noten |
| **I** — Segregación de interfaces | Cinco interfaces pequeñas (S8: `RepartidorRepository`, solo lectura). `MainViewModel` solo depende de `ResumenRepository`, no de clientes ni pedidos completos |
| **D** — Inversión de dependencias | Los ViewModels reciben interfaces por constructor; las implementaciones son `internal` en `:datos`, así que `:ui` no podría usarlas aunque quisiera |
| **KISS** | Inyección manual con un contenedor (sin Hilt, que agrega plugins y anotaciones sin aportar en una app de este tamaño). Datos en memoria. Pantallas sin lógica. `ControlOperaciones` por composición, sin clases base |
| **DRY** | `ControlOperaciones` (progreso + aviso), `nombreVisible()` (★) y los componentes de `ui/comun`, compartidos entre pantallas y ViewModels |

## Cambios por la retroalimentación de la Semana 7

| Observación | Cambio |
|---|---|
| `ControlOperaciones.ejecutar` tenía `try/finally` sin `catch`: una excepción no controlada cerraba la app | Ahora captura la excepción y la muestra como aviso de error ("Ocurrió un error inesperado... Intenta de nuevo."), sin dejar el progreso pegado. La cancelación de corrutinas (`CancellationException`) se deja pasar porque no es un error. El mismo criterio se aplicó a las corrutinas nuevas de la S8: el servicio de seguimiento y el receptor de Wi-Fi registran el error en el log sin cerrar la app, y Exportar avisa con un mensaje. Pruebas: `ControlOperacionesTest` |
| En `FormularioPedido`, cliente `null` significaba "el último registrado": una regla implícita | Ya no hay selección por defecto: cliente y producto son `null` hasta que el usuario los elige, "Confirmar pedido" se habilita solo con ambos y bajo el botón se indica qué falta ("Elige un cliente."). Pruebas: `PedidosViewModelTest` y `PedidosActivityTest` |
| Revisar si inventario, promociones y `Despacho` son necesarios (KISS) | Se mantienen porque hoy los usa la app: `Despacho` asigna y libera repartidores para el servicio de seguimiento y la pantalla Repartidores (S8); el inventario alimenta Productos y el rechazo de pedidos sin ingredientes; las promociones marcan los productos con ★. Vienen de requisitos de semanas anteriores; eliminarlos quitaría funciones visibles |
| `AppPizzeria.kt` (328 líneas) recibía los tres ViewModels | Se eliminó al pasar a una Activity por pantalla. `PantallasApp.kt` tiene un Composable de entrada por Activity que recibe solo su ViewModel, y la estructura común (barra, progreso, avisos) está en `MarcoPantalla.kt`. `RegistroViewModel` también se dividió en `ClientesViewModel` y `PedidosViewModel` |

## Pruebas

### Unitarias y de integración en la JVM (77) — `./gradlew test`

| Módulo | Clase | Pruebas | Qué verifica |
|---|---|---|---|
| `utilidades` | `ValidacionesTest`, `ErroresClienteTest`, `ErroresTest` | 15 | Validaciones (S8: cantidad y notas del pedido), formato, `intentar` |
| `datos` | `PedidoTest`, `ClientesTest` | 14 | Totales, promociones, combinación, clientes sin duplicados |
| `datos` | `RepositoriosLocalesTest` | 7 | Repositorios reales: carga, stock, rechazos sin excepciones |
| `datos` | `CicloPedidoTest` (S8) | 5 | Avanzar estado con asignación y liberación del repartidor más cercano; cancelar solo antes del reparto; notas |
| `ui` | `PedidosViewModelTest` (S8) | 11 | Validación en tiempo real, selección explícita de cliente y producto, botones por estado, avanzar/cancelar, evento de salida a reparto, enlace de confirmación, texto para compartir |
| `ui` | `ClientesViewModelTest` | 6 | Formulario de cliente (venía de `RegistroViewModelTest`) |
| `ui` | `RepartidoresViewModelTest` (S8) | 2 | Filas con distancia en formato chileno; se actualiza solo |
| `ui` | `MainViewModelTest`, `ConsultaViewModelTest`, `MensajeResumenTest` | 5 | Resumen, catálogo e inventario |
| `ui` | `ControlOperacionesTest` (S8) | 2 | Una excepción inesperada se muestra como aviso de error y se puede volver a operar |
| `ui` | `IntegracionViewModelsTest` | 3 | ViewModels de distintas Activities sobre el mismo contenedor: un cliente registrado aparece en el formulario de pedidos; un pedido en reparto ocupa al repartidor en Repartidores y lo libera al entregarse |
| `app` | `SeguimientoRepartoTest` (S8) | 3 | Lógica del servicio: entrega simulada, entrega confirmada en la app, pedido que no está en camino |
| `app` | `FilasPedidosTest` (S8) | 2 | Filas del Content Provider y formato CSV |
| `app` | `DetectorWifiTest` (S8) | 2 | Aviso solo al pasar a Wi-Fi |

### Instrumentadas en el emulador (13) — `./gradlew connectedDebugAndroidTest`

| Clase | Pruebas | Qué verifica |
|---|---|---|
| `MainActivityTest` | 2 | Logo, resumen y botones visibles; cada botón lanza un **intent explícito** a su Activity (Espresso Intents) |
| `PedidosActivityTest` | 5 | Validación en tiempo real en la pantalla real; compartir = **intent implícito** `ACTION_SEND`; Exportar lee el **Content Provider** y comparte un CSV; el **intent filter** resuelve `pizzeriaapp://pedido/1003` a `PedidosActivity`; el enlace muestra el estado del pedido |
| `PedidosProviderTest` | 4 | Consultas al **Content Provider** (lista, un pedido, columnas pedidas, N° inexistente), tipos MIME, solo lectura y permiso `signature` configurado |
| `DisenoAdaptableTest` | 2 | Con 360 dp los botones de la principal van uno bajo otro; con 1000 dp van de a dos y el contenido no pasa de 720 dp |

El Service y el Broadcast Receiver se prueban por su lógica (clases puras, arriba) y en el
dispositivo con los comandos de la sección siguiente: Android no deja que una app envíe
`CONNECTIVITY_ACTION`, y el servicio depende del tiempo y de las notificaciones del sistema.

### Pruebas en dispositivos

En la semana 8 las pruebas manuales se hicieron en el AVD Pixel 4 (API 36, Android 16). Las capturas
citadas están en `capturas/capturas_desarrollo_mobile_s8.pdf`.

| # | Prueba | Resultado esperado | Resultado (Pixel 4, API 36) |
|---|---|---|---|
| 1 | Abrir la app | Logo, bienvenida, resumen y 4 botones + "Generar resumen" | Correcto (captura 1) |
| 2 | Tocar cada botón y volver con la flecha | Se abre la Activity correspondiente y se vuelve a la principal | Correcto. Los cuatro intents explícitos también los verifica `MainActivityTest` |
| 3 | Pedidos: escribir `0`, `abc` y `12` en Cantidad | Error al instante, campo en rojo, "Confirmar pedido" deshabilitado | Correcto con `12` (captura 2). `abc` y `0`: `PedidosActivityTest` y `PedidosViewModelTest` |
| 4 | Elegir cliente y producto y registrar un pedido | Sin elegir, el botón está deshabilitado y dice qué falta; el pedido aparece primero en la lista y el resumen de la principal lo cuenta | Correcto: N° 1004, 3 x Cuatro Quesos, primero en la lista (captura 3); el resumen cuenta 3 pedidos (captura 8) |
| 5 | Enviar un pedido a reparto | Notificación fija y "en camino"; en Repartidores, el más cercano queda en reparto | Correcto con el 1004: Pedro "En reparto: pedido N° 1004" (capturas 4 y 5) |
| 6 | No confirmar la entrega y esperar 20 s | Llega "entregado" y el servicio se detiene | Correcto: "Pedido N° 1004 entregado" y desaparece la notificación fija (captura 6) |
| 7 | Cancelar un pedido | Diálogo de confirmación; queda "Cancelado" sin botones | Correcto: el 1001 quedó "Cancelado" sin botones (captura 3) |
| 8 | Compartir un pedido / Exportar | Selector de apps con el texto del pedido / con el CSV | Verificado por `PedidosActivityTest` (intent `ACTION_SEND` con el texto y con el CSV del Content Provider) |
| 9 | `adb shell svc wifi disable` y luego `enable` | "Wi-Fi conectado: pedidos sincronizados" | Correcto (captura 7) |
| 10 | `adb shell am start -a android.intent.action.VIEW -d "pizzeriaapp://pedido/1003"` | Se abre Pedidos con el 1003 destacado y su estado en un aviso | Verificado por `PedidosActivityTest` (resolución del intent filter y aviso del enlace) |
| 11 | `adb shell content query --uri content://cl.duoc.pizzeriaapp.pedidos/pedidos` | `SecurityException: Permission Denial` (adb no tiene el permiso `signature`) | Correcto: `SecurityException: Permission Denial ... requires cl.duoc.pizzeriaapp.permission.LEER_PEDIDOS` (captura 11). La configuración del permiso también la verifica `PedidosProviderTest` |
| 12 | Girar a horizontal la pantalla principal | Contenido centrado con ancho máximo; botones de a dos | Correcto (captura 8) |

## Comandos útiles

```bash
# Enlace de confirmación (intent filter)
adb shell am start -a android.intent.action.VIEW -d "pizzeriaapp://pedido/1003"

# Broadcast Receiver: cortar y volver a conectar el Wi-Fi del emulador
adb shell svc wifi disable
adb shell svc wifi enable

# Content Provider desde fuera de la app: debe rechazarse por el permiso
adb shell content query --uri content://cl.duoc.pizzeriaapp.pedidos/pedidos
```

## Entorno

| Elemento | Configuración |
|---|---|
| Sistema operativo | CachyOS (Arch Linux) |
| IDE | Android Studio Rabbit 2 (2026.2.2 Patch 1) |
| Build | Gradle 9.6.0 con Kotlin DSL, catálogo de versiones (`gradle/libs.versions.toml`), AGP 9.5.1 |
| Kotlin | 2.2.10 |
| SDK mínimo / compilación / destino | API 24 / API 37 / API 37 |
| AVD principal | Pixel 4, imagen x86_64 API 36 Google APIs |
| Segundo dispositivo | Pixel 2, 5", imagen x86_64 API 30 Google APIs |

## Ejecución

1. Abrir la carpeta del proyecto en Android Studio y esperar el *Gradle sync*.
2. Elegir el AVD y presionar **Run ▶** (configuración `app`).

- Pruebas en la JVM de todos los módulos: `./gradlew test` (77).
- Pruebas instrumentadas, con un emulador encendido: `./gradlew connectedDebugAndroidTest` (13).

## Estructura modular

```
:app ──▶ :ui ──▶ :datos ──▶ :utilidades
              └──────────────▶ :utilidades
```

| Módulo | Contenido |
|---|---|
| `app` | `PizzeriaApplication`, `AndroidManifest.xml` y los paquetes `actividades`, `servicios`, `proveedor` y `receptores` |
| `ui` | `PantallasApp` (entrada de cada Activity), paquetes `inicio`, `pedidos`, `clientes`, `repartidores`, `consulta` (ViewModel y pantalla de cada uno), `comun` (`MarcoPantalla`, `ControlOperaciones`, componentes) y `theme`. Logo en `res/drawable/logo_pizzeria.xml` |
| `datos` | Paquetes `modelo`, `datos`, `inventario`, `promociones`, `reflexion`, `repositorio` (interfaces) y `repositorio.local` (implementación) |
| `utilidades` | Validaciones con regex, formato de montos y fechas, `Resultado` e `intentar` |

## Dependencias (catálogo `gradle/libs.versions.toml`)

| Librería | Versión | Módulo | Uso |
|---|---|---|---|
| Jetpack Compose (BOM) | 2026.02.01 | `ui`, `app` | `ui`, `material3`, `material-icons-core`, `ui-tooling-preview`, `ui-test-junit4` |
| Lifecycle (ViewModel, Runtime, Runtime Compose) | 2.11.0 | `ui`, `app` | `ViewModel`, `viewModelScope`, `collectAsStateWithLifecycle`, `repeatOnLifecycle` |
| Activity KTX / Compose | 1.8.0 | `app` | `by viewModels`, `setContent`, `registerForActivityResult` |
| AndroidX Core KTX | 1.10.1 | `app` | `NotificationCompat`, `ContextCompat.registerReceiver`, `TaskStackBuilder` |
| Kotlin Coroutines (+ Test) | 1.11.0 | `datos`, `ui` | `Flow`, `Channel`, `runTest` |
| Espresso Core / **Intents** (S8) | 3.5.1 | `app` (pruebas) | Verificar intents explícitos e implícitos |
| kotlin-reflect | 2.2.10 | `datos` | Lectura de `@Promocionable` |
| desugar_jdk_libs | 2.1.5 | todos | `java.time` desde la API 24 |

## Supuestos

- Los datos se guardan en memoria, en el `ContenedorDatos` de `PizzeriaApplication`: se conservan
  al girar la pantalla, pero se pierden al cerrar la app.
- Cada operación de datos tarda `LATENCIA_SIMULADA_MS` (800 ms) para representar una fuente real.
- Al abrir la app se cargan datos de demostración: 2 clientes y 2 pedidos (uno combinado).
- "Último cliente registrado" es el último en registrarse, no el del último pedido. Un cliente
  repetido (mismo nombre y correo) no se duplica ni cambia el último.
- "Pedidos realizados" cuenta los pedidos guardados; dos pedidos combinados cuentan como uno.
- Desde el formulario, cada pedido tiene un producto (1 a 10 unidades) con la fecha de hoy.
- Promoción vigente del 01-11-2026 al 30-11-2026. Las reglas de negocio (IVA 19 %, descuentos,
  rangos) son las de semanas anteriores.
- La igualdad de clientes (desde la semana 2) ignora mayúsculas y espacios, pero no tildes:
  "Ana Perez" y "Ana Pérez" se registran como clientes distintos.
- Cancelar un pedido solo se permite antes de que salga a reparto, y los ingredientes no vuelven
  al inventario (se asume que ya se usaron). Los pedidos cancelados no suman a lo vendido.
- La entrega se simula: si nadie la confirma en la app, el servicio la marca como entregada a los
  20 s. Las notificaciones "a los clientes" se muestran en el mismo dispositivo (no hay servidor).
- "Sincronizar pedidos" al conectarse a Wi-Fi vuelve a consultar la fuente de datos en memoria;
  no hay un servidor real con el que sincronizar.


## Capturas

`capturas/capturas_desarrollo_mobile_s8.pdf` (AVD Pixel 4, API 36), ordenado según el paso 5 de
las instrucciones:

1. **Actividades principales** (capturas 1–4): principal con logo y botones; Pedidos con error de
   validación en tiempo real; lista con pedidos en distintos estados; Repartidores con un pedido en reparto
2. **Servicio en acción** (5–6): notificación fija y aviso "en camino"; aviso "entregado" y el
   servicio detenido
3. **Broadcast Receiver en acción** (7): aviso "Wi-Fi conectado: pedidos sincronizados"; y
   **Content Provider protegido** (11): `adb shell content query` rechazado por falta del permiso `LEER_PEDIDOS`
4. **UI adaptable** (8): pantalla principal en horizontal, centrada y con botones de a dos
5. **Pruebas** (9–10): reportes de Gradle de las 13 pruebas instrumentadas y de las 29 del módulo `:ui`
