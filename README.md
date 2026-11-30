# SensorPark

App Android que muestra en tiempo real qué lugares están libres en estacionamientos, permite
reservarlos y avisa con notificaciones los cambios que le importan al conductor. La ocupación de
cada cochera la informa un sensor, que en este proyecto se simula por software.

Kotlin · Jetpack Compose · Material 3 · Hilt · Navigation Compose · Firebase (Auth, Firestore,
Cloud Functions, FCM) · Google Maps.

## En la tienda

Así se presentaría SensorPark en Google Play.

**Nombre:** SensorPark: estacioná sin vueltas

**Descripción corta:** Mirá en vivo qué lugares están libres, reservá el tuyo y llegá sin dar vueltas.

**Descripción completa:**

> ¿Cansado de dar vueltas buscando dónde estacionar? SensorPark te muestra en tiempo real qué
> lugares están libres en los estacionamientos cerca tuyo, gracias a sensores en cada cochera.
>
> **Encontrá lugar antes de salir**
> - Estacionamientos cercanos en el mapa o en una lista ordenada por distancia.
> - Filtrá por lugares libres, por tipo de lugar (común, moto, carga eléctrica o preferencial) y
    >   por tus favoritos.
> - Mirá el plano del estacionamiento: cada lugar cambia de color en el momento en que se ocupa o
    >   se libera.
>
> **Reservá en segundos**
> - Tocá un lugar libre en el plano, elegí a qué hora llegás y por cuánto tiempo: de 15 minutos a
    >   8 horas.
> - Seguí tus reservas con su cuenta regresiva y cancelá cuando quieras.
> - ¿Está todo lleno? Anotate en la lista de espera y te avisamos apenas se libere un lugar.
>
> **Llegá tranquilo**
> - Con "Cómo llegar" abrís la ruta en Google Maps.
> - Te avisamos antes de la hora de llegada, cuando entrás al estacionamiento y si tu reserva está
    >   por vencer o por terminar.
> - Hacé check-in al llegar y check-out al irte, con el tiempo de estadía y el importe.
>
> **Pensado para todos**
> - Lugares preferenciales para personas embarazadas o con movilidad reducida.
> - Tus favoritos y tu historial se ven aunque no tengas conexión.
> - Elegí qué avisos querés recibir.
>
> **¿Administrás un estacionamiento?**
> Registrate como administrador y cargá tu estacionamiento: horario, tarifa, tolerancia y lugares
> por tipo. Subí el plano, ubicá cada lugar sobre él y seguí la ocupación del día en vivo.

**Categoría:** Mapas y navegación.

## Capturas

Tomadas en un emulador con los datos de prueba.

<table>
  <tr>
    <td align="center" width="25%"><img src="docs/capturas/01-buscar-mapa.png" alt="Estacionamientos cercanos en el mapa" width="200"><br><sub>Estacionamientos cercanos en el mapa</sub></td>
    <td align="center" width="25%"><img src="docs/capturas/02-buscar-lista.png" alt="Lista con filtros y horario" width="200"><br><sub>Lista con filtros y horario</sub></td>
    <td align="center" width="25%"><img src="docs/capturas/03-detalle.png" alt="Detalle con la ocupación en vivo" width="200"><br><sub>Detalle con la ocupación en vivo</sub></td>
    <td align="center" width="25%"><img src="docs/capturas/04-elegir-lugar.png" alt="Elegir el lugar en el plano" width="200"><br><sub>Elegir el lugar en el plano</sub></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src="docs/capturas/05-reservar.png" alt="Reservar: hora, duración y tarifa" width="200"><br><sub>Reservar: hora, duración y tarifa</sub></td>
    <td align="center" width="25%"><img src="docs/capturas/06-mis-reservas.png" alt="Mis reservas con la cuenta regresiva" width="200"><br><sub>Mis reservas con la cuenta regresiva</sub></td>
    <td align="center" width="25%"><img src="docs/capturas/07-estadia.png" alt="Estadía después del check-in" width="200"><br><sub>Estadía después del check-in</sub></td>
    <td align="center" width="25%"><img src="docs/capturas/08-panel-encargado.png" alt="Panel del encargado del estacionamiento" width="200"><br><sub>Panel del encargado del estacionamiento</sub></td>
  </tr>
</table>

## Alcance

La versión que se entrega es una app Android para conductores, con un modo administrador de
estacionamiento y un backend en Firebase. Los sensores se simulan por software, con permiso de la
cátedra. Cada usuario elige su rol al registrarse: conductor o administrador de estacionamiento. Un
tercer rol, `ADMIN`, existe sólo para desarrollo y pruebas.

### Casos de uso

| ID | Caso de uso | Alcance / Qué incluye | Estado |
| :--- | :--- | :--- | :---: |
| `CU-01` | Registrarse e iniciar sesión | Email y contraseña; rol y categoría de prioridad opcionales | Hecho |
| `CU-02` | Buscar estacionamientos cercanos | Mapa y lista por GPS (< 2 km), ordenados por distancia y con filtros | Hecho |
| `CU-03` | Ver disponibilidad en tiempo real | Plano del estacionamiento y contadores que se actualizan solos | Hecho |
| `CU-04` | Reservar un lugar | Por tipo o desde el plano, con hora de llegada y duración fija | Hecho |
| `CU-05` | Unirse a la lista de espera | Fila por categoría y hora de pedido; 5 min para aceptar oferta | Hecho |
| `CU-06` | Hacer check-in | Valida ubicación y ventana horaria; reasigna si figura ocupado | Hecho |
| `CU-07` | Recibir notificaciones | Push y locales, con interruptor por tipo y navegación directa | Hecho |
| `CU-08` | Hacer check-out | Cierra estadía, muestra duración e importe orientativo y libera lugar | Hecho |
| `CU-09` | Cancelar o modificar reserva | Cancelación; modificación mediante cancelar y volver a reservar | Hecho |
| `CU-10` | Consultar historial y favoritos offline | Datos cacheados en el dispositivo con aviso de posible desactualización | Hecho |
| `CU-11` | Configurar estacionamiento, capacidad y prioridades | Alta de lugares, horario, tolerancia, radio, tarifa, plano y ocupación diaria | Hecho |
| `CU-12` | Simular eventos de sensores | Cloud Function con 6 escenarios (normal, pico, evento, falla, incidente, demo) desde Cuenta > Diagnóstico o Firebase | Hecho |
| `CU-13` | Confirmar ocupación de cochera reservada | Detección por sensor y push interactivo para confirmar check-in | Pendiente |
| `CU-14` | Iniciar navegación al estacionamiento | "Cómo llegar" abre Google Maps con la ruta | Hecho |

Las reglas de reserva (duraciones, tolerancia, límites y lista de espera) están en
[docs/reservation-rules.md](docs/reservation-rules.md).

### Fuera de alcance

- Pagos y facturación: la tarifa y el importe son sólo informativos.
- Sensores físicos y barreras de acceso.
- Versión iOS y versión web.
- Navegación giro a giro dentro de la app: se delega en Google Maps.
- Reconocimiento de patentes por cámara.

### Requisitos y APIs del sistema

- Android 8.0 o superior (API 26), con Google Play Services.
- Utiliza tres APIs específicas del sistema operativo: **geolocalización**, **geocercas** y **notificaciones push**. Solicita permisos de ubicación y notificaciones; sin ubicación, la búsqueda sigue funcionando desde un punto fijo.