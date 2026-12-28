# Sobrio Launcher

Pantalla de inicio minimalista para tablets con Android 6 o superior, sin dependencias ni servicios en segundo plano. Tiene dos estilos: clásico y puntos.

## Estilo de puntos

Se activa en Ajustes de Sobrio > **Estilo de inicio**. Mantén pulsado el fondo para añadir tarjetas o widgets de Android, y mantén pulsada una tarjeta para moverla, cambiar su tamaño o quitarla.

| Permiso | Para qué | Cuándo se usa |
|---|---|---|
| Internet | Clima de Open-Meteo, con la ciudad que escribas | Como mucho cada hora, solo con la tarjeta Clima a la vista |
| Calendario | Tarjeta Agenda | Si lo aceptas al tocar la tarjeta |
| Acceso al uso | Tarjeta Tiempo de pantalla | Si lo activas al tocar la tarjeta |

Open-Meteo es gratis para uso no comercial. Los datos de calendario y uso no salen de la tablet.

## Instalar

1. Copia `sobrio-launcher.apk` a la tablet y ábrelo. Android pedirá autorizar la instalación desde esa app.
2. Abre **Sobrio**, mantén pulsado el fondo y toca **Usar como pantalla de inicio**.

Para volver al launcher anterior: Ajustes de Android > Apps > Apps predeterminadas > App de inicio.

## Usar

| Gesto | Acción |
|---|---|
| Deslizar hacia arriba | Todas las apps |
| Deslizar hacia abajo | Buscar, con el teclado abierto |
| Mantener pulsado el fondo | Ajustes de Sobrio, o menú de tarjetas en el estilo de puntos |
| Mantener pulsada una app | Fijar, mover, renombrar, ocultar, información |
| Tocar el reloj | Alarmas |
| Escribir en un teclado físico | Buscar |

## Llevar la configuración a otra tablet

Ajustes de Sobrio > **Guardar configuración** crea `sobrio.json`. En la otra tablet usa **Cargar configuración**. Las apps favoritas que no estén instaladas se omiten y aparecen cuando las instales.

## Compilar

- Android Studio: abre esta carpeta y ejecuta. También sirve `./gradlew assembleRelease`.
- Sin Android Studio, en Ubuntu: `./build.sh`.
- Pruebas de la lógica: `./test.sh`.
- Ver las tarjetas sin tablet: `./preview.sh` las dibuja en `build/`.

`sobrio.keystore` es una clave de prueba (contraseña `sobrio123`). Consérvala para que las nuevas versiones se instalen sobre la anterior; crea una propia si vas a publicar la app.

## Código

| Archivo | Contenido |
|---|---|
| `HomeActivity` | Inicio y lista de apps |
| `SettingsActivity` | Ajustes |
| `Logic` | Definición de cada ajuste, búsqueda y orden |
| `Config` | Guardar, exportar e importar |
| `AppRepo` | Apps instaladas e iconos |
| `DotsHome` | Estilo de puntos: tarjetas, widgets, edición y dock |
| `CardArt`, `DotFont` | Dibujo de las tarjetas y letra de puntos |
| `CardFeed` | Datos: agenda, clima, uso, batería |
| `Cells`, `Palette`, `SwipeFrame` | Casillas, colores y gestos |

Para añadir un ajuste: decláralo en `Logic.SPECS`, añade su fila en `SettingsActivity.fill()` y léelo donde haga falta.
