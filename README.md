# PizzeriaApp — Semana 7

Desarrollo App Móviles I (PMY2201) — Actividad formativa "Utilizando patrones en Aplicaciones Móviles".

Aplicación Android (Kotlin + Jetpack Compose) del sistema de pizzería trabajado desde la semana 1.
En la semana 7 se **reestructura con el patrón MVVM** (Model–View–ViewModel), aplicando **SOLID** y
**KISS**: repositorios detrás de interfaces, un ViewModel por pantalla principal y vistas que solo
presentan datos. La funcionalidad de la semana 6 (animaciones Fade In/Out, menú desplegable y
notificaciones de progreso) se mantiene.

> **Nota sobre el contexto:** las instrucciones (forma B) piden reestructurar "Clientes, Productos y
> Pedidos" y los formularios de registro de Cliente y Pedidos, por lo que se mantuvo el caso de la
> pizzería.

## Arquitectura MVVM

```
┌─ View (:ui, Jetpack Compose) ────────────────────────────────────────────────┐
│  AppPizzeria (barra, menú, progreso, avisos, animaciones)                    │
│  PantallaInicio · PantallaClientes · PantallaPedidos · PantallaProductos     │
└──── observa StateFlow ▲ ─────────────────────── │ eventos (funciones) ───────┘
┌─ ViewModel (:ui) ─────┴──────────────────────────▼───────────────────────────┐
│  MainViewModel        RegistroViewModel              ConsultaViewModel        │
│  (inicio y resumen)   (formularios cliente/pedido)   (catálogo e inventario)  │
└──── Flow ▲ ───────────────────────── │ suspend fun (solo interfaces) ─────────┘
┌─ Model (:datos) ─┴────────────────────▼──────────────────────────────────────┐
│  repositorio/        ClienteRepository · PedidoRepository ·                  │
│                      ProductoRepository · ResumenRepository   (interfaces)   │
│  repositorio/local/  *RepositoryLocal + FuenteDatosLocal       (internal)    │
│  datos/, modelo/,    RegistroClientes · RegistroPedidos · Despacho ·         │
│  inventario/ ...     Catalogo · Inventario · Pedido · Cliente · Producto     │
└──────────────────────────────────────────────────────────────────────────────┘
```

Las dependencias apuntan hacia abajo: el modelo no conoce a los ViewModels y los ViewModels no
conocen las pantallas ni la implementación de los repositorios.

### Model (`:datos`)

| Paquete | Clases | Responsabilidad |
|---|---|---|
| `modelo` | `Cliente`, `Producto` (y subclases), `Pedido`, `Catalogo`, `PedidoRegistrado` | Entidades y reglas (totales, descuentos, combinación de pedidos). `PedidoRegistrado` es la copia inmutable de un pedido que sale del modelo |
| `datos` | `RegistroClientes`, `RegistroPedidos`, `Despacho`, `ResumenPizzeria`, `DatosIniciales` | Una clase por responsabilidad: clientes sin duplicados, pedidos del día, ciclo de entrega, resumen y datos de demostración |
| `inventario` | `Inventario`, `NivelStock` | Stock, movimientos y la regla de alerta (normal / bajo / agotado) |
| `repositorio` | 4 interfaces + `ContenedorDatos` | Contratos de acceso a datos que usan los ViewModels, y el contenedor que los crea |
| `repositorio.local` | `FuenteDatosLocal`, `ClienteRepositoryLocal`, `PedidoRepositoryLocal`, `ProductoRepositoryLocal`, `ResumenRepositoryLocal` | Implementación en memoria. Son `internal`: fuera de `:datos` solo se pueden usar las interfaces |

- **`FuenteDatosLocal`** es la fuente compartida: ejecuta las operaciones de a una en un hilo de
  fondo, publica después de cada una una `Instantanea` inmutable (`StateFlow`), y carga los datos de
  demostración la primera vez que alguien los pide. Cada repositorio expone su parte como `Flow`.
- Los repositorios devuelven resultados tipados (`ResultadoCliente`, `ResultadoPedido`) en vez de
  lanzar excepciones: `PedidoRepositoryLocal` convierte los `require`/`check` del modelo en
  `ResultadoPedido.Rechazado`.

### ViewModel (`:ui`)

| ViewModel | Pantalla | Depende de | Expone |
|---|---|---|---|
| `MainViewModel` | Inicio | `ResumenRepository` | `StateFlow<EstadoInicio?>`: texto del resumen y operación en curso. `generarResumen()` |
| `RegistroViewModel` | Clientes y Pedidos | `ClienteRepository`, `PedidoRepository`, `ProductoRepository` | `StateFlow<EstadoRegistro?>`: listas, formularios (campos, errores, cliente/producto elegido, cantidad) y qué botones están habilitados |
| `ConsultaViewModel` | Productos | `ProductoRepository` | `StateFlow<EstadoConsulta?>`: filas de catálogo y de stock con su alerta, últimos movimientos |

- Cada estado es `null` mientras se cargan los datos (la app muestra "Cargando datos...").
- Los estados se arman con `combine(...)` de los `Flow` de los repositorios y se publican con
  `stateIn(viewModelScope, WhileSubscribed(5_000))`. Por eso **un cambio hecho en un ViewModel llega
  solo a los otros**: al registrar un pedido en `RegistroViewModel`, el repositorio emite datos
  nuevos y `MainViewModel` (resumen) y `ConsultaViewModel` (stock) se actualizan sin conocerse.
- `ControlOperaciones` (en `ui/comun`) es el patrón común de las operaciones: publica el mensaje de
  progreso, espera al repositorio y publica el aviso. Ignora un doble toque mientras hay una
  operación en curso. Cada ViewModel tiene uno (composición en vez de herencia).
- Los ViewModels **no tienen referencias a la interfaz** (ni `Context`, ni Composables) y no
  contienen reglas de negocio: validan con `erroresCliente` de `:utilidades`, preguntan el nivel de
  stock a `nivelStock()` y la promoción a `esPromocionable()`; solo deciden cómo se muestra.
- Cada uno tiene una `fabrica(datos)` (`viewModelFactory`) que lo crea con sus repositorios.

### View (`:ui`)

| Archivo | Contenido |
|---|---|
| `AppPizzeria.kt` | Único Composable que conoce los ViewModels: observa sus estados con `collectAsStateWithLifecycle()`, muestra barra, menú, progreso, avisos y animaciones, y conecta los eventos con las funciones de cada ViewModel |
| `inicio/PantallaInicio.kt` | Bienvenida y resumen (con vista previa sin ViewModel) |
| `registro/PantallasRegistro.kt` | Formularios y listados de clientes y pedidos |
| `consulta/PantallaProductos.kt` | Catálogo e inventario |
| `comun/Componentes.kt` | `ListaPantalla`, `Seccion`, `CampoTexto`, `Titulo` |

Las pantallas reciben un estado y funciones (`AccionesCliente`, `AccionesPedido`); no validan, no
calculan y no guardan datos. Lo único que guarda la vista es la pantalla actual (estado de
navegación, con `rememberSaveable`).

### `:app`

- `PizzeriaApplication` crea **un** `ContenedorDatos` para toda la app (inyección manual de
  dependencias); se registra en `AndroidManifest.xml`.
- `MainActivity` obtiene los tres ViewModels con `by viewModels { XViewModel.fabrica(datos) }` y
  muestra `AppPizzeria`.

## Principios aplicados

| Principio | Dónde se ve |
|---|---|
| **S** — Responsabilidad única | `Pizzeria` (clientes, pedidos, combinaciones, repartidores y estados en una clase) se dividió en `RegistroClientes`, `RegistroPedidos` y `Despacho`. Un ViewModel por pantalla. La regla de alerta de stock pasó de la pantalla a `NivelStock` |
| **O** — Abierto/cerrado | Para guardar en una base de datos basta otra implementación de las interfaces y cambiar `ContenedorDatos`; ViewModels y pantallas no cambian |
| **L** — Sustitución de Liskov | Los repositorios falsos de las pruebas reemplazan a los reales sin que los ViewModels lo noten |
| **I** — Segregación de interfaces | Cuatro interfaces pequeñas. `MainViewModel` solo depende de `ResumenRepository`, no de clientes ni pedidos completos |
| **D** — Inversión de dependencias | Los ViewModels reciben interfaces por constructor; las implementaciones son `internal` en `:datos`, así que `:ui` no podría usarlas aunque quisiera |
| **KISS** | Inyección manual con un contenedor (sin Hilt, que agrega plugins y anotaciones sin aportar en una app de este tamaño). Datos en memoria. Pantallas sin lógica. `ControlOperaciones` por composición, sin clases base |
| **DRY** | `ControlOperaciones` (progreso + aviso), `nombreVisible()` (★) y los componentes de `ui/comun`, compartidos entre pantallas y ViewModels |

## Cambios por la retroalimentación de la Semana 6

| Observación | Cambio |
|---|---|
| La demora era un `delay` fijo de 800 ms en el ViewModel antes de consultar los datos | La latencia simulada (`LATENCIA_SIMULADA_MS`) pasó a la fuente de datos, donde estaría una base de datos o un servidor real. El ViewModel ya no espera: muestra el progreso, llama al repositorio y lo oculta cuando responde, así **el indicador dura lo que dura la operación completa**. Las pruebas usan latencia 0 |
| `ProgresoOperacion` asignaba `ultimoMensaje` durante la composición | Ahora se actualiza en un `LaunchedEffect(mensaje)`; la composición solo lee estado |
| Validación en un solo AVD | Las pruebas de la app se repitieron en un segundo dispositivo de otro tamaño y versión de Android (ver tabla de pruebas) |

Otros cambios de comportamiento:

- El formulario de cliente se limpia **solo si el registro tuvo éxito** (antes se limpiaba al
  presionar el botón, aunque el cliente fuera repetido).
- El cliente y el producto elegidos en el formulario de pedido **se conservan al girar** la
  pantalla (antes estaban en `remember` y se perdían).
- Un pedido de un cliente que no está registrado se rechaza con un aviso.

## Pruebas

### Pruebas unitarias y de integración (50) — `./gradlew test`

| Módulo | Clase | Pruebas | Tipo | Qué verifica |
|---|---|---|---|---|
| `utilidades` | `ValidacionesTest`, `ErroresClienteTest`, `ErroresTest` | 13 | Unitaria | Validaciones, formato y `intentar` |
| `datos` | `PedidoTest` | 8 | Unitaria | Totales, promociones, combinación de pedidos e inventario |
| `datos` | `ClientesTest` | 6 | Unitaria | Registro sin duplicados, resumen y último cliente |
| `datos` | `RepositoriosLocalesTest` | 7 | Integración (repositorio → modelo) | Carga inicial; un pedido registrado en `PedidoRepository` descuenta el stock que ve `ProductoRepository`; rechazos sin excepciones |
| `ui` | `MensajeResumenTest` | 2 | Unitaria | Texto del resumen (singular/plural) |
| `ui` | `RegistroViewModelTest` | 9 | Unitaria con repositorios falsos | Validación sin llamar al repositorio, limpieza del formulario, progreso mientras el repositorio no responde, doble toque, último cliente por defecto, faltantes, límites de cantidad |
| `ui` | `MainViewModelTest` | 2 | Unitaria con repositorio falso | El resumen cambia cuando el repositorio emite; progreso y aviso de "Generar resumen" |
| `ui` | `ConsultaViewModelTest` | 1 | Unitaria con repositorio falso | Filas con ★, alertas de stock y últimos movimientos |
| `ui` | `IntegracionViewModelsTest` | 2 | Integración (ViewModel → repositorio real → modelo) | La carga llega a los tres ViewModels; registrar cliente y pedido en `RegistroViewModel` actualiza `MainViewModel` y `ConsultaViewModel` |

Las pruebas de ViewModel usan `kotlinx-coroutines-test` y la regla `ReglaDespachadorMain`, que
reemplaza `Dispatchers.Main` (no existe en la JVM).

### Pruebas en dispositivos

| # | Prueba | Resultado esperado | Pixel 4 (API 36) | Pixel 2 (API 30) |
|---|---|---|---|---|
| 1 | Abrir la app | "Cargando datos..." y luego el inicio con Fade In | Pendiente | Correcto |
| 2 | Menú ⋮ → Clientes y registrar cliente válido | Barra "Registrando cliente..."; aviso; cliente primero en la lista; formulario vacío | Pendiente | Correcto: "Cliente Marta Diaz registrado.", formulario vacío, Clientes (3) |
| 3 | Registrar cliente con datos inválidos | Errores bajo el formulario al instante, sin barra de progreso | Pendiente | Correcto: 4 errores, sin barra de progreso |
| 4 | Registrar cliente repetido | Aviso de error; el formulario conserva lo escrito | Pendiente | Parcial: "Ana Perez" sin tilde se registró como cliente nuevo (ver Supuestos); al repetirlo, aviso de error y el formulario conservó lo escrito |
| 5 | Menú → Pedidos | El cliente recién registrado aparece elegido por defecto | Pendiente | Correcto: aparece elegido el último registrado |
| 6 | Registrar pedido | Barra "Registrando pedido..."; aviso con el total; pedido en la lista | Pendiente | Correcto: N° 1004, 2 x Napolitana, $22.586 |
| 7 | Menú → Inicio | El resumen ya muestra el cliente y el pedido nuevos (sin "Generar resumen") | Pendiente | Correcto: "Hay 4 clientes registrados y 3 pedidos realizados" |
| 8 | Menú → Productos | Stock descontado y movimiento del pedido nuevo | Pendiente | Correcto: tomate 1 y aceitunas 2 (stock bajo); movimiento "Pedido N° 1004" |
| 9 | Pedido sin ingredientes suficientes | Aviso de error con los faltantes | Pendiente | Correcto: "Faltan: pepperoni (1)" |
| 10 | Menú → Generar resumen | "Generando resumen..." y aviso | Pendiente | Correcto |
| 11 | Girar con el formulario a medio llenar | Se conservan pantalla, campos, cliente y producto elegidos | Pendiente | Correcto: se conservan el nombre a medio escribir, el cliente y el producto elegidos |

En el Pixel 2 (pantalla de 5"), en horizontal el formulario requiere desplazarse y las listas de
clientes y productos se desplazan horizontalmente; no hay contenido cortado ni inaccesible.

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

Pruebas unitarias y de integración de todos los módulos: `./gradlew test` (50 pruebas).

## Estructura modular

```
:app ──▶ :ui ──▶ :datos ──▶ :utilidades
              └──────────────▶ :utilidades
```

| Módulo | Capa MVVM | Contenido |
|---|---|---|
| `app` | — | `PizzeriaApplication` (contenedor de datos), `MainActivity` y `AndroidManifest.xml` |
| `ui` | View + ViewModel | Paquetes `inicio`, `registro`, `consulta` (ViewModel y pantallas de cada uno), `comun` (`ControlOperaciones`, componentes), `theme` y `AppPizzeria` |
| `datos` | Model | Paquetes `modelo`, `datos`, `inventario`, `promociones`, `reflexion`, `repositorio` (interfaces) y `repositorio.local` (implementación) |
| `utilidades` | Model (apoyo) | Validaciones con regex, formato de montos y fechas, `erroresCliente`, `Resultado` e `intentar` |

## Dependencias (catálogo `gradle/libs.versions.toml`)

| Librería | Versión | Módulo | Uso |
|---|---|---|---|
| Jetpack Compose (BOM) | 2026.02.01 | `ui`, `app` | `ui`, `material3`, `material-icons-core`, `ui-tooling-preview` |
| Lifecycle ViewModel | 2.11.0 | `ui` (`api`) | `ViewModel`, `viewModelScope`, `viewModelFactory` |
| Lifecycle Runtime Compose | 2.11.0 | `ui` | `collectAsStateWithLifecycle()` |
| Activity KTX / Compose | 1.8.0 | `app` | `by viewModels { fabrica }`, `setContent` |
| Kotlin Coroutines | 1.11.0 | `datos` (`api`, core), `ui` (android) | `Flow`, `StateFlow`, `suspend`, `Mutex` |
| Kotlin Coroutines Test | 1.11.0 | `ui` (pruebas) | `runTest`, `Dispatchers.setMain` |
| kotlin-reflect | 2.2.10 | `datos` | Lectura de `@Promocionable` |
| desugar_jdk_libs | 2.1.5 | todos | `java.time` desde la API 24 |

Se eliminaron LiveData (`lifecycle-livedata-ktx`) y `compose-runtime-livedata`: los ViewModels
exponen `StateFlow`, como en el ejemplo MVVM de la guía de la semana.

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


## Capturas

`capturas/capturas_desarrollo_mobile_s7.pdf` (capturas de la app en el AVD Pixel 2, API 30):

1. **Estructura MVVM** (capturas 1–3): módulos `:datos` (repositorios e implementación `internal`),
   `:ui` (un paquete por pantalla con su ViewModel) y `:app` (`PizzeriaApplication`, `MainActivity`)
2. **Carga inicial y validación** (4–5): "Cargando datos..." y errores del formulario al instante
3. **Registro de cliente** (6–7): registro exitoso con formulario vacío; cliente repetido con el formulario conservado
4. **Registro de pedido** (8–9): último cliente elegido por defecto; barra "Registrando pedido..." y pedido N° 1004
5. **Comunicación entre ViewModels** (10–11): Inicio y Productos actualizados solos tras el pedido
6. **Rechazo y resumen** (12–13): pedido sin ingredientes; "Generando resumen..."
7. **Giro de pantalla** (14–17): Clientes y Pedidos conservan lo escrito y lo elegido
8. **Pruebas** (18–20): reportes de Gradle de `:utilidades` (13), `:datos` (21) y `:ui` (16), 50 de 50 exitosas
