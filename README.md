# PizzeriaApp — Evaluación Final Transversal

Desarrollo App Móviles I (PMY2201) — Semana 9, Evaluación Final Transversal (forma B: pizzería).

Aplicación Android nativa (Kotlin + Jetpack Compose + Material 3) que digitaliza la operación de
una pizzería: el **personal** inicia sesión para gestionar pedidos, clientes y repartidores, y los
**clientes** consultan sus pedidos, su historial y las promociones. Es la evolución del proyecto
trabajado desde la semana 1. En la EFT se agregaron persistencia con **Room**, autenticación con
recuperación de contraseña, CRUD completo con filtros, registro de actividad, notificaciones
automáticas con **WorkManager** y un portal para clientes. La arquitectura sigue siendo **MVVM** en
cuatro módulos.

## Contenido

- [Cuentas de demostración](#cuentas-de-demostración)
- [Dónde se cumple cada criterio de la pauta](#dónde-se-cumple-cada-criterio-de-la-pauta)
- [Requerimientos del sistema](#requerimientos-del-sistema)
- [Arquitectura](#arquitectura)
- [Autenticación y seguridad](#autenticación-y-seguridad)
- [Base de datos (Room)](#base-de-datos-room)
- [Registro de actividad](#registro-de-actividad)
- [Notificaciones automáticas](#notificaciones-automáticas)
- [Interfaz, animaciones, errores y optimización](#interfaz-animaciones-errores-y-optimización)
- [Componentes de Android (semana 8)](#componentes-de-android-semana-8)
- [Principios aplicados](#principios-aplicados)
- [Pruebas](#pruebas)
- [Entorno, ejecución y estructura](#entorno-ejecución-y-estructura)
- [Supuestos](#supuestos)
- [Cambios de la EFT](#cambios-de-la-eft)

## Cuentas de demostración

Se crean solas la primera vez que se abre la app, junto con los datos de demostración
(2 clientes, 2 pedidos, 3 repartidores, inventario).

| Rol | Correo | Contraseña | Observación |
|---|---|---|---|
| Personal | `admin@pizzeria.cl` | `Pizza2026` | Acceso a todas las pantallas del local |
| Cliente | `ana@mail.cl` | `Cliente2026` | Cuenta ya activada |
| Cliente | `luis@mail.cl` | — | Registrado por el local, **sin cuenta activada**: sirve para mostrar cómo un cliente activa su acceso con "¿Olvidaste tu contraseña o eres cliente nuevo?" |

En la base de datos solo se guarda el hash de cada contraseña. Estas contraseñas aparecen en el
código únicamente para cargar la demostración (`datos/DatosIniciales.kt`).

## Dónde se cumple cada criterio de la pauta

| Criterio (puntos) | Implementación | Archivos principales |
|---|---|---|
| **Autenticación segura con recuperación** (10) | Inicio de sesión por rol; contraseñas con PBKDF2-SHA256 y sal; bloqueo de 5 min tras 5 intentos fallidos; mensaje genérico ante credenciales inválidas; recuperación con código de 6 dígitos (hash, vence en 10 min, 5 intentos, un solo uso); sesión de 12 h; cada pantalla verifica el rol | `seguridad/Contrasenas.kt`, `repositorio/room/AutenticacionRepositoryRoom.kt`, `ui/acceso/`, `actividades/AccesoActivity.kt`, `ActividadBase.kt` |
| **CRUD con organización en listas y categorías** (15) | **Pedidos**: crear (carrito con tamaño, ingredientes extra y preferencia de entrega), avanzar estado, cancelar y eliminar; filtro por estado con conteo, búsqueda por cliente o N° y 4 órdenes. **Clientes**: crear, editar, eliminar, preferencias de compra; búsqueda y 4 órdenes. Productos con su categoría | `ui/pedidos/`, `ui/clientes/`, `repositorio/room/PedidoRepositoryRoom.kt`, `ClienteRepositoryRoom.kt` |
| **Registro detallado, seguimiento en tiempo real y filtros avanzados** (15) | Tabla `eventos` con cada acción (qué, cuándo, sobre qué pedido o cliente, quién). Pantalla **Actividad** con filtros por categoría, período y texto. Seguimiento de cada pedido como línea de tiempo. Todas las listas se actualizan solas (`Flow` de Room) | `modelo/Evento.kt`, `repositorio/room/EventoRepositoryRoom.kt`, `ui/actividad/`, `ui/pedidos/ListaPedidos.kt` |
| **Notificaciones automáticas con recordatorios y alertas** (10) | Seis reglas predefinidas (pedido atrasado, listo sin salir, entrega programada, stock bajo, listo para retiro, promoción) evaluadas por **WorkManager** cada 15 min, al cambiar los datos y 30 min antes de cada entrega programada; sin repetir alertas. Avisos al cliente: en camino, **por llegar** y entregado | `alertas/ReglasAlertas.kt`, `repositorio/room/AlertaRepositoryRoom.kt`, `servicios/RevisionAlertasWorker.kt`, `PlanificadorAlertas.kt`, `SeguimientoReparto.kt` |
| **Interfaz simple, efectiva e intuitiva** (10) | Material 3 con `TopAppBar`, tarjetas, chips, formularios con validación en tiempo real, diálogos de confirmación; diseño adaptable (ancho máximo 720 dp) | `ui/comun/`, una carpeta por pantalla en `ui/` |
| **Animaciones con transiciones suaves** (10) | Fade in/out de la carga y de los pasos del acceso; elementos de lista que entran, salen y se reordenan animados; historial y seguimiento desplegables; barra de avance animada en el portal | ver [Animaciones](#animaciones) |
| **Manejo de errores robusto** (10) | Validación en cada capa, resultados tipados (`sealed interface`) en vez de excepciones, transacciones que se deshacen ante un error, `ControlOperaciones` que convierte cualquier excepción en un aviso | ver [Manejo de errores](#manejo-de-errores) |
| **Optimización** (5) | Consultas indexadas, lecturas consistentes en una transacción, trabajo de CPU fuera del hilo principal, `LazyColumn` con claves estables, release con R8 | ver [Optimización](#optimización) |
| **Video** (10) | Guion por tramos según los 7 puntos del paso 9 | Entrega aparte (Kaltura) |
| **Organización, documentación y APK** (5) | Este README, comentarios en el código, 176 pruebas automatizadas, APK release | — |

## Requerimientos del sistema

| Requerimiento del enunciado | Cómo lo resuelve la app |
|---|---|
| El personal autorizado inicia sesión y recupera su contraseña | Pantalla de acceso con login, bloqueo por intentos y recuperación por código. Las pantallas del local exigen el rol **Personal** |
| Registrar pedidos, actualizar su estado y eliminarlos, con tipo de pizza, ingredientes, tamaño y preferencias de entrega | Carrito con varias líneas: pizza y **tamaño** (individual, mediana, familiar), **ingredientes extra** como productos, bebidas y combos. Entrega: **despacho** (dirección del cliente u otra) o **retiro en el local**, con **hora programada** opcional. Estados: En preparación → Listo → En camino → Entregado (retiro: Listo → Entregado). Eliminar solo pedidos terminados |
| Agregar, actualizar o eliminar clientes con nombre, teléfono, dirección y preferencias de compra | Formulario de alta y edición; eliminar solo sin pedidos en curso (el botón muestra el motivo); si el cliente tiene cuenta, su correo de acceso se actualiza con él |
| Coordinar entregas asignando repartidores y actualizando en tiempo real | Al enviar a reparto se asigna el repartidor disponible más cercano (`Despacho`), que queda ocupado hasta la entrega. La pantalla Repartidores, la de Pedidos y el portal del cliente se actualizan solas |
| Notificaciones automáticas al cliente sobre el estado y las promociones, incluido un aviso cuando el pedido está próximo a ser entregado | Servicio de seguimiento: "va en camino", "**está por llegar**" (a mitad del trayecto) y "llegó". WorkManager: promoción vigente una vez al día y "tu pedido está listo para retirar" |
| Los clientes consultan el estado de sus pedidos, su historial y las promociones | **Portal del cliente**: pedidos en curso con barra de avance y seguimiento, historial con total en compras, promociones vigentes con precio con descuento y sus datos |

## Arquitectura

```
┌─ :app ── Android ──────────────────────────────────────────────────────────────────────┐
│  actividades/  AccesoActivity (lanzador) ─▶ MainActivity (personal) ─▶ Pedidos/Clientes/ │
│                Repartidores/Productos/Actividad · PortalClienteActivity (cliente)        │
│                ActividadBase: tema, contenedor de datos, control de acceso por rol       │
│  servicios/    SeguimientoPedidoService ─▶ SeguimientoReparto (lógica pura)              │
│                RevisionAlertasWorker + PlanificadorAlertas (WorkManager) · Notificaciones │
│  proveedor/    PedidosProvider · receptores/ ConexionWifiReceiver                        │
│  PizzeriaApplication: ContenedorDatos único, canales, revisión de alertas al cambiar datos│
└───────────────────────────────────── usan solo interfaces ──────────────────────────────┘
┌─ :ui ── Vista (Compose) + ViewModel ───────────────────────────────────────────────────┐
│  acceso · inicio · pedidos · clientes · repartidores · consulta · actividad · portal     │
│  Cada paquete: un ViewModel (StateFlow de estado inmutable) y su pantalla               │
│  comun/: MarcoPantalla, ControlOperaciones, componentes compartidos                     │
└────────────────────────── Flow ▲ │ suspend fun ───────────────────────────────────────┘
┌─ :datos ── Modelo + repositorios ─┴─▼──────────────────────────────────────────────────┐
│  modelo/ (Pedido, Cliente, Despacho, Evento...) · alertas/ (reglas puras) · seguridad/   │
│  repositorio/ 8 interfaces ─▶ repositorio/room/ implementaciones internal              │
│  bd/ Room: 11 tablas, DAOs, conversores · ContenedorDatos (inyección manual)            │
└──────────────────────────────────────────────────────────────────────────────────────────┘
:utilidades — validaciones (regex), formato de montos, fechas y horas, Resultado/intentar
```

### Recorrido de un pedido, de la pantalla a la base de datos

1. **Vista** (`PantallaPedidos`): el usuario toca "Confirmar pedido". La pantalla no valida ni
   calcula: solo llama a `viewModel.registrar()`.
2. **ViewModel** (`PedidosViewModel`): lee el formulario, valida con las reglas de `:utilidades`
   (cantidad, hora, dirección) y llama a `pedidos.registrar(...)` dentro de `ControlOperaciones`,
   que muestra el progreso y convierte el resultado en un aviso.
3. **Repositorio** (`PedidoRepositoryRoom`): abre una **transacción** de Room y aplica las reglas
   del modelo: cliente existente, máximo de pedidos del día, total válido y stock suficiente
   (`Inventario`). Guarda el pedido y sus líneas, descuenta el stock, registra el movimiento de
   inventario y el **evento** "Pedido creado". Si algo falla, Room deshace todo.
4. **Room** avisa que cambiaron las tablas: los `Flow` vuelven a emitir y la lista de pedidos, el
   resumen de la principal, el inventario, la actividad y el portal del cliente se actualizan
   solos, sin recargar.
5. **PizzeriaApplication** observa el cambio y pide a **WorkManager** una revisión de alertas
   (por ejemplo, stock bajo) y, si el pedido tiene hora programada, el aviso 30 minutos antes.

### Decisiones de diseño

| Decisión | Por qué | Alternativa descartada |
|---|---|---|
| **Room** detrás de las mismas interfaces de repositorio | Los datos (y la sesión) sobreviven al cierre de la app; consultas validadas al compilar; `Flow` reactivo. Las interfaces no cambiaron, así que los ViewModels tampoco | Archivo JSON (sin consultas ni transacciones); Firebase (exige cuenta, internet y configuración externa) |
| Las **reglas de negocio quedan en el modelo** (`Pedido`, `Despacho`, `Inventario`) | Cada operación arma el modelo desde la base, aplica la regla y guarda el resultado: las reglas se prueban sin Android ni base de datos | Reglas en SQL o en los DAOs |
| **Lecturas que combinan tablas** en un solo `Flow` y una transacción de lectura | Combinar un `Flow` por tabla mostraba estados intermedios (un movimiento nuevo con el stock anterior) | `combine` de varios `Flow` de Room |
| **Autenticación local** con PBKDF2 | Funciona sin internet ni cuentas externas y permite mostrar bloqueo, sal y recuperación | Firebase Authentication |
| **Eventos sin claves foráneas** | Una bitácora no debe perderse al eliminar el pedido o el cliente que registra | Eventos con `CASCADE` |
| **Reglas de alertas como funciones puras** | Se prueban con JUnit; WorkManager solo decide cuándo correrlas | Lógica dentro del `Worker` |
| **WorkManager** | Corre con la app cerrada, sobrevive a reinicios y respeta el ahorro de batería | `AlarmManager` (más permisos y manejo manual) |
| **Inyección manual** (`ContenedorDatos`) | Simple y suficiente para este tamaño | Hilt (plugins y anotaciones sin beneficio aquí) |

## Autenticación y seguridad

| Medida | Detalle | Dónde |
|---|---|---|
| Hash de contraseñas | PBKDF2-HMAC-SHA256, 120 000 iteraciones, sal aleatoria de 16 bytes por usuario (`SecureRandom`); se guardan hash, sal e iteraciones, nunca la contraseña | `seguridad/Contrasenas.kt` |
| Comparación en tiempo constante | `MessageDigest.isEqual`: el tiempo de respuesta no revela cuántos bytes coinciden | `Contrasenas.verificar` |
| Bloqueo por intentos | 5 intentos fallidos bloquean la cuenta 5 minutos | `AutenticacionRepositoryRoom` |
| Sin enumeración de cuentas | Correo inexistente y contraseña incorrecta dan el mismo mensaje, y se calcula un hash igual para que el tiempo de respuesta tampoco los distinga. Pedir un código responde lo mismo exista o no el correo | `iniciarSesion`, `solicitarCodigo` |
| Recuperación por código | 6 dígitos con `SecureRandom`; se guarda su hash; vence en 10 min; 5 intentos; se usa una vez; cambiar la contraseña desbloquea la cuenta. Como no hay servidor de correo, llega en una notificación que simula el correo | `restablecer`, `Notificaciones.avisarCodigo` |
| Activación de clientes | El local registra al cliente; el cliente pide un código con su correo y define su contraseña (mismo flujo que la recuperación) | `solicitarCodigo` |
| Reglas de contraseña | 8 a 64 caracteres, con letras y números, sin espacios al inicio ni al final; ayuda visible mientras se escribe | `utilidades/Validaciones.kt` |
| Sesión y roles | Sesión guardada en Room, vence a las 12 h. `ActividadBase` verifica en cada `onStart` que haya sesión con el rol de la pantalla; si no, vuelve al acceso (también al abrir desde una notificación o un enlace) | `ActividadBase.kt` |
| Datos fuera del respaldo | `allowBackup="false"` y reglas que excluyen la base de datos del respaldo en la nube y de la copia a otro teléfono | `AndroidManifest.xml`, `res/xml/` |
| Auditoría | Inicios de sesión, intentos fallidos, bloqueos y cambios de contraseña quedan en el registro de actividad | `modelo/Evento.kt` |

**Requisito de versión:** `PBKDF2WithHmacSHA256` existe en Android desde la API 26, por eso el
`minSdk` es 26 (Android 8.0).

## Base de datos (Room)

`bd/BaseDatosPizzeria.kt`, versión 5, archivo `pizzeria.db`.

| Tabla | Contenido | Relaciones e índices |
|---|---|---|
| `clientes` | Nombre, teléfono, correo, dirección, preferencias | Correo único sin distinguir mayúsculas (`COLLATE NOCASE`) |
| `pedidos` | Cliente, fecha, estado, repartidor, notas, combinación, tipo de entrega, dirección, hora programada, momentos de creación y cambio | `clienteId` → clientes (CASCADE), `repartidorId` → repartidores (SET NULL); índices en `clienteId`, `repartidorId`, `estado` |
| `lineas_pedido` | Producto, cantidad, tamaño | `pedidoId` → pedidos (CASCADE) |
| `repartidores` | Nombre, vehículo, distancia, disponibilidad | — |
| `inventario`, `movimientos_inventario` | Stock por ingrediente y su historial de cambios | — |
| `usuarios` | Correo, rol, hash, sal, iteraciones, intentos, bloqueo | `clienteId` → clientes (CASCADE); correo único |
| `codigos_recuperacion` | Hash del código vigente, vencimiento, intentos | `usuarioId` → usuarios (CASCADE) |
| `sesion` | Sesión iniciada en el teléfono y su vencimiento | `usuarioId` → usuarios (CASCADE) |
| `eventos` | Registro de actividad | Sin claves foráneas (a propósito); índices en `momento`, `pedidoId`, `clienteId` |
| `alertas_enviadas` | Claves de las alertas ya avisadas | — |

- **Transacciones** (`FuenteDatosRoom.transaccion`): cada operación se confirma completa o se
  deshace (por ejemplo, el pedido y el descuento de stock).
- **Datos de demostración**: se cargan la primera vez reutilizando las clases del modelo de las
  semanas anteriores, que aplican sus reglas (cliente repetido, combinación de pedidos, stock).
- **Cambios de versión**: `fallbackToDestructiveMigration` borra y recrea la base con la
  demostración. Es aceptable porque la app no tiene datos reales que conservar; en producción se
  escribirían migraciones.

## Registro de actividad

Cada acción importante se escribe en `eventos` **en la misma transacción** que la acción: si la
acción falla, no queda un evento falso.

| Categoría | Eventos |
|---|---|
| Pedidos | Creado (con productos y total), cambio de estado (con repartidor), cancelado, eliminado |
| Clientes | Registrado, editado (con los campos que cambiaron), eliminado |
| Acceso | Inicio de sesión, intento fallido, cuenta bloqueada, código enviado, contraseña cambiada o cuenta activada, cierre de sesión |
| Alertas | Cada alerta automática enviada y a quién |

- **Pantalla Actividad** (personal): filtros por categoría (con conteo), período (hoy, últimos
  7 días, todo) y búsqueda sin tildes por N° de pedido, cliente o usuario. Muestra los últimos 500.
- **Seguimiento de cada pedido**: "Ver seguimiento" en la tarjeta del pedido y en el portal del
  cliente (al cliente no se le muestran las alertas internas ni quién hizo cada cambio).
- **Historial de cada cliente**: desplegable en su tarjeta, con fecha, estado y total.
- **Tiempo real**: todo sale de `Flow` de Room; una acción en una pantalla aparece al instante en
  las demás.

## Notificaciones automáticas

### Reglas predefinidas (`alertas/ReglasAlertas.kt`)

| Regla | Condición | Para |
|---|---|---|
| Pedido atrasado | Más de 20 minutos en preparación | Personal |
| Pedido esperando | Listo hace más de 15 minutos sin salir a reparto o sin retirarse | Personal |
| Entrega programada | La hora programada es hoy, en 30 minutos o menos, y el pedido todavía no sale | Personal |
| Stock bajo o agotado | Un ingrediente con 3 unidades o menos (si sigue bajando, se avisa de nuevo) | Personal |
| Listo para retirar | Pedido de retiro en estado Listo | El cliente dueño |
| Promoción vigente | Una vez al día durante la promoción; el texto sale de las anotaciones `@Promocionable` | Clientes |

### Cuándo se revisan (`servicios/PlanificadorAlertas.kt`)

1. **Periódica**, cada 15 minutos (el mínimo de Android), también con la app cerrada.
2. **Inmediata**, cuando cambian los pedidos o la sesión (con 2 s de espera para agrupar cambios
   seguidos).
3. **Puntual**, 30 minutos antes de cada entrega programada.
4. **Manual**, con la campana de la pantalla Actividad, que informa el resultado ("2 alertas
   nuevas", "No hay alertas nuevas" o "Activa las notificaciones…").

`AlertaRepository.revisar()` entrega solo las alertas **nuevas** para quien tiene la sesión: guarda
las claves enviadas en `alertas_enviadas` y registra cada una en la actividad. Sin permiso de
notificaciones no revisa, para no marcar alertas que nadie vería, y al conceder el permiso revisa
de inmediato. Canales separados: "Alertas del local" y "Promociones y avisos".

### Avisos del reparto al cliente (`servicios/SeguimientoReparto.kt`)

Al enviar un pedido a reparto, el servicio en primer plano avisa: "va en camino con Pedro" →
"**está por llegar**" (a mitad del trayecto) → "llegó". Si la entrega se confirma antes en la app,
se omite el aviso intermedio.

## Interfaz, animaciones, errores y optimización

### Pantallas

| Pantalla | Rol | Contenido |
|---|---|---|
| Acceso | Público | Login, recuperación y activación de cuenta (tres pasos animados) |
| Principal | Personal | Logo, resumen y un botón por sección; cerrar sesión |
| Pedidos | Personal | Carrito, entrega, lista con filtros y acciones por estado, seguimiento, compartir y exportar |
| Clientes | Personal | Alta y edición, búsqueda, orden, historial y eliminar |
| Repartidores | Personal | Disponibilidad y pedido en curso de cada uno |
| Productos | Personal | Catálogo con la categoría de cada producto (★ en promoción) e inventario con niveles |
| Actividad | Personal | Registro con filtros y campana de alertas |
| Portal | Cliente | Pedidos en curso con avance, historial, promociones y datos |

Componentes de Material 3: `TopAppBar`, `Card`, `FilterChip`, `OutlinedTextField` con error y
ayuda, `Button`/`OutlinedButton`/`TextButton`, `AlertDialog`, `Snackbar`,
`LinearProgressIndicator`, `Image` (logo vectorial). Layouts: `Column`, `Row`, `Box`,
`LazyColumn`, `LazyRow` y `BoxWithConstraints` (botones de a dos en pantallas anchas).

### Animaciones

| Animación | Dónde | API de Compose |
|---|---|---|
| Fade in/out de la carga y de los avisos | Todas las pantallas (`MarcoPantalla`) | `AnimatedVisibility` + `fadeIn`/`fadeOut` |
| Fade entre los pasos del acceso | Login → recuperar → nueva contraseña | `AnimatedContent` |
| Elementos que entran, salen y se reordenan al filtrar, ordenar o eliminar | Pedidos, clientes, actividad, portal | `Modifier.animateItem()` |
| Historial y seguimiento desplegables | Tarjetas de clientes y pedidos, portal | `AnimatedVisibility` + `expandVertically`/`shrinkVertically` + fade |
| Barra de avance del pedido | Portal del cliente | `animateFloatAsState` |

Las animaciones son de Compose (se calculan en el hilo de interfaz, sin trabajo extra en la
lógica) y duran entre 300 y 600 ms.

### Manejo de errores

- **Validación en tiempo real** en los formularios: el campo se marca en rojo con el motivo debajo,
  y el botón se habilita solo sin errores. Bajo el botón se indica qué falta ("Elige un cliente.").
- **Resultados tipados**: los repositorios devuelven `sealed interface` (`ResultadoPedido`,
  `ResultadoLogin`, `ResultadoEliminacion`...) en vez de lanzar excepciones; cada caso tiene su
  mensaje.
- **Reglas del modelo** con `require`/`check`, convertidas en mensajes por `intentar` (`Resultado`).
- **Transacciones**: si una operación falla a mitad de camino, Room deshace todo.
- **`ControlOperaciones`**: cualquier excepción inesperada se muestra como aviso de error, sin
  cerrar la app ni dejar el progreso pegado; la cancelación de corrutinas se deja pasar.
- **Botones que explican**: "Eliminar" deshabilitado con el motivo; confirmación antes de
  cancelar o eliminar.
- **Tareas en segundo plano**: el worker reintenta hasta 3 veces; el servicio y el receptor
  registran el error en el log sin cerrar la app.
- **Sesión ilegible o vencida**: se trata como cerrada (lo seguro) y se vuelve al acceso.

### Optimización

- **Base de datos**: índices en las columnas de filtro y unión; `COUNT` y `LIMIT` para el resumen;
  la actividad lee solo los últimos 500 eventos; lecturas consistentes en una transacción.
- **Hilos**: Room trabaja fuera del hilo principal; armar los pedidos (catálogo y totales por
  reflection) corre en `Dispatchers.Default`; el hash de contraseñas se calcula fuera de la
  transacción para no retener la base.
- **Interfaz**: `LazyColumn` y `LazyRow` con claves estables (solo dibujan lo visible y conservan
  el estado al reordenar); estado inmutable en `StateFlow` con `WhileSubscribed(5 s)`, que deja de
  observar la base cuando la pantalla no está visible.
- **Se eliminó la latencia simulada** de 800 ms de las semanas anteriores.
- **Release** con R8 (minificación y optimización). R8 movía algunas clases internas de la biblioteca
  estándar de Kotlin a otro paquete y la versión release se cerraba al iniciar
  (`IllegalAccessError`); `app/proguard-rules.pro` lo evita. Se detectó al instalar el APK
  firmado en el emulador.

## Componentes de Android (semana 8)

Siguen vigentes y ahora conviven con el control de acceso:

- **Service** `SeguimientoPedidoService` (`shortService`): sigue los pedidos en camino y avisa al
  cliente. La lógica está en `SeguimientoReparto` (pura, probada con JUnit).
- **Content Provider** `PedidosProvider`: pedidos de solo lectura en
  `content://cl.duoc.pizzeriaapp.pedidos/pedidos[/N°]`, protegido con el permiso propio
  `LEER_PEDIDOS` (`signature`). El botón "Exportar" de Pedidos lo usa para compartir un CSV.
- **Broadcast Receiver** `ConexionWifiReceiver`: al pasar a Wi-Fi, sincroniza y avisa. Escucha
  `CONNECTIVITY_ACTION`, que está obsoleta desde la API 28 y desde Android 7 solo llega a
  receptores registrados en código, por eso se registra en `PizzeriaApplication`. Se mantiene
  porque la semana 8 pide un Broadcast Receiver; en una app de producción se usaría
  `ConnectivityManager.NetworkCallback`, que avisa los cambios de red sin broadcasts.
- **Intents**: explícitos entre Activities; implícito `ACTION_SEND` para compartir; intent filter
  `pizzeriaapp://pedido/1001` (exige sesión del personal).

```bash
adb shell am start -a android.intent.action.VIEW -d "pizzeriaapp://pedido/1003"
adb shell svc wifi disable && adb shell svc wifi enable
adb shell content query --uri content://cl.duoc.pizzeriaapp.pedidos/pedidos   # rechazado: falta el permiso
```

## Principios aplicados

| Principio | Dónde se ve |
|---|---|
| **MVVM** | Vista (Compose) sin lógica → ViewModel con estado inmutable en `StateFlow` → repositorios (interfaces) → Room. Los ViewModels no conocen Android ni las Activities |
| **S** — Responsabilidad única | Un ViewModel por pantalla; reglas de alertas, seguimiento, filas del proveedor y detección de Wi-Fi en clases puras separadas de las de Android; `FuenteDatosRoom` concentra transacciones y lecturas |
| **O** — Abierto/cerrado | La EFT pasó los datos de la memoria a Room cambiando solo las implementaciones y `ContenedorDatos`; ViewModels y pantallas no cambiaron |
| **L** — Sustitución de Liskov | Los repositorios falsos de las pruebas reemplazan a los reales sin que los ViewModels lo noten |
| **I** — Segregación de interfaces | Ocho interfaces pequeñas: `MainViewModel` solo depende de `ResumenRepository`, `ActividadViewModel` solo de `EventoRepository` |
| **D** — Inversión de dependencias | Los ViewModels reciben interfaces; las implementaciones Room son `internal` en `:datos` |
| **KISS / DRY** | Inyección manual; componentes compartidos (`SelectorChips`, `CampoContrasena`, `MarcoPantalla`, `ControlOperaciones`); funciones puras para filtros y textos reutilizadas entre pantallas |

Control de flujo y colecciones de Kotlin en toda la lógica: `when` exhaustivo sobre estados y
resultados, `filter`/`map`/`groupBy`/`associate`/`sortedWith`, mapas de stock y de ingredientes,
conjuntos (tarjetas desplegadas), destructuring y funciones de extensión.

## Pruebas

**176 pruebas automatizadas**: 155 en la JVM y 21 instrumentadas.

### JVM — `./gradlew test` (155)

Las pruebas de repositorios usan **Room de verdad** sobre una base en memoria, con el SQLite
compilado para la JVM (`sqlite-bundled-jvm`), sin emulador.

| Módulo | Clases | Pruebas | Qué verifican |
|---|---|---|---|
| `utilidades` | `ValidacionesTest`, `ValidacionesAccesoTest`, `ErroresClienteTest`, `ErroresTest` | 17 | Validaciones (contraseña, código, correo, hora), formato, `intentar` |
| `datos` | `PedidoTest`, `PedidoAmpliadoTest`, `ClientesTest` | 21 | Totales, promociones, tamaño, retiro, hora programada, combinación |
| `datos` | `ReglasAlertasTest` | 6 | Las seis reglas de alertas, con umbrales exactos |
| `datos` | `AutenticacionTest` | 11 | Hash y sal, login por rol, mensaje genérico, bloqueo, vencimiento, recuperación, código de un solo uso, activación de cliente |
| `datos` | `RepositoriosRoomTest`, `CicloPedidoTest`, `PedidosAmpliadosTest`, `ClientesCrudRoomTest`, `EventosTest`, `AlertasRoomTest` | 31 | Repositorios Room: stock, estados y repartidores, carrito y entrega, eliminar, CRUD de clientes con su cuenta, eventos y auditoría, alertas por rol y sin repetir |
| `ui` | `PedidosViewModelTest` | 18 | Validación en tiempo real, carrito, tamaño, entrega, filtros, orden, eliminar, seguimiento |
| `ui` | `AccesoViewModelTest`, `ClientesViewModelTest`, `ClientesCrudTest`, `ActividadViewModelTest`, `PortalClienteViewModelTest` | 29 | Acceso, clientes, actividad y portal |
| `ui` | `MainViewModelTest`, `ConsultaViewModelTest`, `MensajeResumenTest`, `RepartidoresViewModelTest`, `ControlOperacionesTest` | 9 | Resumen, catálogo, repartidores y errores inesperados |
| `ui` | `IntegracionViewModelsTest` | 3 | ViewModels de distintas pantallas sobre el mismo contenedor Room |
| `app` | `SeguimientoRepartoTest`, `PlanificadorAlertasTest`, `MensajeRevisionTest`, `FilasPedidosTest`, `DetectorWifiTest` | 10 | Avisos del reparto, programación de alertas, componentes de la S8 |

### Instrumentadas — `./gradlew connectedDebugAndroidTest` (21)

| Clase | Pruebas | Qué verifica |
|---|---|---|
| `AccesoActivityTest` | 4 | Login fallido con mensaje genérico, login exitoso con intent explícito, errores de campos vacíos, paso de recuperación |
| `PortalClienteActivityTest` | 2 | Portal del cliente; un cliente no puede abrir la pantalla del personal |
| `MainActivityTest` | 2 | Principal e intents explícitos |
| `PedidosActivityTest` | 5 | Validación, intent implícito, Content Provider, intent filter |
| `PedidosProviderTest` | 4 | Consultas, tipos MIME, solo lectura y permiso |
| `DisenoAdaptableTest` | 2 | Diseño en 360 dp y 1000 dp |
| `SeguimientoPedidoServiceTest` | 1 | El Service pasa a primer plano y muestra los avisos reales "en camino", "por llegar" y "entregado"; el pedido queda entregado |
| `ConexionWifiReceiverTest` | 1 | Apaga y enciende el Wi-Fi: el broadcast del sistema llega al receptor y aparece su notificación |

Las pruebas instrumentadas usan la base de datos real de la app: si se cambió a mano la
contraseña de una cuenta de demostración, desinstalar la app antes de correrlas. La prueba del
servicio registra un pedido de prueba y lo elimina al terminar; la del receptor apaga el Wi-Fi
unos segundos y lo vuelve a encender.

### Prueba manual en el emulador (EFT)

| Prueba | Resultado |
|---|---|
| Login del personal, intento fallido y bloqueo tras 5 intentos | Correcto; los tres quedan en Actividad |
| Activar la cuenta de un cliente con el código de la notificación y entrar | Correcto (Luis y Ana re-registrada) |
| Pedido con carrito (pizza familiar + bebida), retiro en el local, avanzar hasta entregado | Correcto |
| Hora programada después del cierre | Rechazada con el mensaje de horario (regla esperada) |
| Filtros, búsqueda sin tildes, orden; cancelar y eliminar | Correcto |
| Editar cliente; eliminar con pedido en curso | Correcto; botón deshabilitado con el motivo |
| Alerta de stock al registrar un pedido; campana sin alertas nuevas | Correcto ("No hay alertas nuevas") |
| Notificación de promoción al entrar como cliente | Correcto |
| Cerrar la app desde Recientes y volver a abrirla o abrir una notificación | Entra donde estaba, con la sesión y los datos intactos |

## Entorno, ejecución y estructura

| Elemento | Configuración |
|---|---|
| Sistema operativo | CachyOS (Arch Linux) |
| IDE | Android Studio Rabbit 2 (2026.2.2 Patch 1) |
| Build | Gradle 9.6.0, Kotlin DSL, catálogo de versiones, AGP 9.5.1, KSP 2.3.15 |
| Kotlin / JDK | 2.2.10 / JDK 25 (toolchain de Gradle) |
| SDK mínimo / compilación / destino | API 26 / API 37 / API 37 |
| AVD | Pixel 4, imagen x86_64 API 36 Google APIs |

**Ejecutar:** abrir la carpeta en Android Studio, esperar el *Gradle sync*, elegir el AVD y
presionar **Run ▶**. APK release: `./gradlew assembleRelease`.

```
:app ──▶ :ui ──▶ :datos ──▶ :utilidades
```

| Módulo | Contenido |
|---|---|
| `app` | `PizzeriaApplication`, manifest, `actividades`, `servicios` (seguimiento, WorkManager, notificaciones), `proveedor`, `receptores` |
| `ui` | `PantallasApp` (entrada de cada Activity) y un paquete por pantalla con su ViewModel; `comun`; `theme` |
| `datos` | `modelo`, `alertas`, `seguridad`, `inventario`, `promociones`, `reflexion`, `bd` (Room), `repositorio` (interfaces) y `repositorio.room` (implementaciones), `ContenedorDatos` |
| `utilidades` | Validaciones con regex, formato de montos, fechas y horas, `Resultado` e `intentar` |

| Librería | Versión | Uso |
|---|---|---|
| Jetpack Compose (BOM) + Material 3 | 2026.02.01 | Interfaz y animaciones |
| Lifecycle (ViewModel, Runtime Compose) | 2.11.0 | `ViewModel`, `viewModelScope`, `collectAsStateWithLifecycle` |
| **Room** (runtime, ktx, compiler con KSP) | 2.8.4 | Base de datos local, `Flow`, transacciones |
| **WorkManager** (`work-runtime-ktx`) | 2.12.0 | Notificaciones automáticas |
| Kotlin Coroutines (+ Test) | 1.11.0 | `Flow`, `Channel`, `runTest` |
| `sqlite-bundled-jvm` (pruebas) | 2.6.2 | Room en las pruebas de la JVM |
| Activity, Core KTX, Espresso (+ Intents) | 1.8.0 / 1.10.1 / 3.5.1 | Activities, notificaciones, pruebas instrumentadas |
| kotlin-reflect | 2.2.10 | Lectura de `@Promocionable` |
| desugar_jdk_libs | 2.1.5 | APIs de Java más nuevas que las de Android 8 |

## Supuestos

- **Un mismo teléfono** sirve de terminal del local y de teléfono del cliente: no hay servidor,
  así que las notificaciones "al cliente" y el "correo" con el código llegan al mismo dispositivo.
  Cada alerta se muestra a quien tiene la sesión (el personal ve las del local; un cliente, las
  suyas).
- Los clientes **los registra el local**; cada cliente activa después su cuenta con su correo.
- La entrega se simula: si nadie la confirma, el servicio la marca entregada a los 20 s y avisa
  "por llegar" a los 10 s.
- Horario para programar entregas: entre 12:00 y 23:00, con 30 minutos de anticipación y solo para
  el día de hoy. La alerta de pedido atrasado necesita 20 minutos reales.
- Tamaño: el precio del catálogo es el de la pizza mediana; individual ×0,75 y familiar ×1,5,
  también en los ingredientes que se descuentan (redondeados hacia arriba).
- Eliminar un pedido solo si está entregado o cancelado; un cliente, solo sin pedidos en curso (se
  borran también su historial y su cuenta). Cancelar no devuelve ingredientes al inventario.
- Promoción "Temporada de verano" del 01-12-2026 al 28-02-2027. IVA 19 % y descuentos de las
  semanas anteriores.
- Un cliente se identifica por su correo, sin distinguir mayúsculas.

## Cambios de la EFT

| Commit | Contenido |
|---|---|
| Corrección | `PedidosViewModel.registrar()` leía un estado derivado que podía ir atrasado: el pedido no se registraba sin avisar. Ahora lee la fuente del formulario |
| Etapa 1 | Persistencia con Room detrás de los repositorios; lecturas consistentes |
| Etapa 2 | Inicio de sesión, recuperación de contraseña y control de acceso por rol |
| Etapa 3 | Pedidos con tamaño, carrito y preferencia de entrega; eliminar, filtrar y ordenar |
| Etapa 4 | CRUD de clientes con preferencias, búsqueda, orden e historial |
| Etapa 5 | Registro de actividad y seguimiento de cada pedido |
| Etapa 6 | Notificaciones automáticas con WorkManager y reglas predefinidas |
| Etapa 7 | Portal del cliente |
| Correcciones | Tras la prueba en el emulador: alertas que se perdían sin permiso, resultado de la campana, botón Eliminar con motivo, texto de activación, `minSdk` 26 |
| Aviso "por llegar" | Aviso al cliente cuando su pedido está próximo a ser entregado |
| Feedback de la S8 | Pruebas instrumentadas del Service y del Broadcast Receiver con notificaciones reales; explicación de `CONNECTIVITY_ACTION` frente a `NetworkCallback`; capturas separadas por semana |

Las capturas de las semanas anteriores están en `capturas/semana7/` y `capturas/semana8/`. La
evidencia de la EFT es el video.
