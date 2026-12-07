# 🐾 VacuPet

**VacuPet** es una aplicación Android para que los tutores de mascotas centralicen la información de sus animales —datos, foto, vacunas y citas veterinarias— y no olviden fechas importantes como vacunas y controles. Además, incluye la sección **Comunidad Vacupet** para reportar mascotas perdidas integrando Cloud Firestore, Cámara y GPS.

Desarrollada con **Kotlin** y **Jetpack Compose**, con autenticación mediante **Firebase Authentication**, base de datos local con **Room** y **Cloud Firestore**.

> Proyecto académico de la asignatura *Programación de Aplicaciones Móviles* (Evaluación 3) — INACAP.

---

## 📋 Contenido

- [Problema que resuelve](#-problema-que-resuelve)
- [Funcionalidades](#-funcionalidades)
- [Comunidad Vacupet (Evaluación 3)](#-comunidad-vacupet-evaluación-3)
- [Pantallas](#-pantallas)
- [Tecnologías](#-tecnologías)
- [Arquitectura](#-arquitectura)
- [Estructura del proyecto](#-estructura-del-proyecto)
- [Requisitos](#-requisitos)
- [Instalación y ejecución](#-instalación-y-ejecución)
- [Autoría](#-autoría)

---

## 🎯 Problema que resuelve

Quienes cuidan una o varias mascotas suelen olvidar las fechas de vacunas y controles, y tienen su información repartida en papeles, chats o recuerdos. VacuPet reúne todo en un solo lugar y, a través de su comunidad, permite reportar y buscar mascotas perdidas geolocalizadas.

**Usuario objetivo:** personas que cuidan una o más mascotas y necesitan organizar su información, seguimiento veterinario y apoyo comunitario.

---

## ✨ Funcionalidades

**Cuenta y acceso**
- Registro e inicio de sesión con correo y contraseña.
- Autenticación persistente con Firebase Authentication.

**Perfil del usuario**
- Tarjeta de perfil con foto, nombre, correo, teléfono, fecha de nacimiento y ciudad.
- Resumen de actividad (mascotas, favoritas, citas próximas).

**Mascotas (Room)**
- CRUD completo de mascotas con foto, especie, cumpleaños y vacunas.
- Búsqueda, filtros y favoritos.
- Compartir e importar fichas de mascotas entre teléfonos cercanos mediante Bluetooth clásico.

**Recordatorios y Agenda**
- Citas por mascota con fecha y hora, agenda general y notificaciones locales.

---

## 🌐 Comunidad Vacupet (Evaluación 3)

Sección colaborativa para reportar **mascotas perdidas**, integrando tecnologías avanzadas:
- **Cloud Firestore:** Sincronización en tiempo real (*Snapshot Listeners*) de avisos publicados por diferentes usuarios y cuentas.
- **Firebase Cloud Messaging:** Recepción de mensajes de prueba enviados manualmente desde Firebase Console.
- **Hardware - Cámara:** Captura de fotografías de la mascota perdida almacenadas de forma local y enlazadas al aviso.
- **Hardware - GPS:** Obtención automática de las coordenadas de latitud y longitud actuales mediante `FusedLocationProviderClient`.
- **API Externa:** Selección de razas de perros y gatos obtenidas directamente desde **TheDogAPI** y **TheCatAPI**, además de la opción de registrar otras especies.

---

## 📱 Pantallas

| Pantalla | Descripción |
|---|---|
| **Splash** | Presentación con logo y créditos de autoría. |
| **Login / Registro** | Autenticación de usuarios. |
| **Menú principal** | Accesos a mascotas, recordatorios, favoritos, Comunidad y compartir fichas. |
| **Listado y Detalle** | Gestión, visualización y envío de fichas de mascotas por Bluetooth. |
| **Compartir ficha** | Envío/recepción Bluetooth de datos de una mascota e importación a la cuenta propia. |
| **Comunidad** | Avisos en tiempo real de mascotas perdidas y acceso al token FCM para pruebas manuales. |
| **Crear Aviso** | Formulario con selector de categoría (Perro/Gato/Otro), razas de la API, captura con cámara y geolocalización GPS. |
| **Perfil** | Gestión de datos personales del usuario. |

---

## 🛠 Tecnologías

| Área | Herramienta |
|---|---|
| Lenguaje | Kotlin 2.0 |
| Interfaz | Jetpack Compose + Material Design 3 |
| Navegación | Navigation Compose |
| Estado | ViewModel + StateFlow + UiState |
| Base de datos local | Room 2.6 (con KSP) |
| Base de datos nube | Cloud Firestore (Tiempo real) |
| Autenticación | Firebase Authentication |
| Notificaciones nube | Firebase Cloud Messaging |
| Compartición local | Bluetooth clásico RFCOMM |
| Hardware / Sensores | Cámara (`FileProvider`) + GPS (`Play Services Location`) |
| API Externa | Retrofit + TheDogAPI & TheCatAPI |
| SDK | minSdk 26 · targetSdk / compileSdk 35 |

---

## 📁 Estructura del proyecto

```
VacuPet/
└── app/src/main/java/com/example/vacupet/
    ├── MainActivity.kt
    ├── data/                # Entidades Room y modelos de Firestore/APIs
    ├── repository/          # Repositorios de mascotas, comunidad y APIs
    ├── viewmodel/           # ViewModels y estado de UI
    ├── navigation/          # Rutas y grafo de navegación
    ├── components/          # Componentes reutilizables
    ├── bluetooth/           # RFCOMM y transferencia de fichas
    ├── notifications/       # Servicio de recepción FCM
    └── screens/             # Pantallas, incluida Comunidad y compartir ficha
```

---

## 🚀 Instalación y ejecución

1. **Clona el repositorio**
   ```bash
   git clone https://github.com/mmich-exe/Vacupet-app.git
   ```
2. **Abre el proyecto** en Android Studio.
3. **Configura Firebase**
   - Agrega tu archivo `google-services.json` en la carpeta `app/`.
   - El `applicationId` registrado debe coincidir con `com.example.vacupet`.
   - Habilita **Authentication** (Correo/Contraseña), crea la base **Cloud Firestore** y usa el mismo proyecto Firebase para **Cloud Messaging**.
4. **Ejecuta** la aplicación en un teléfono Android con Google Play Services.

### Probar Firebase Cloud Messaging

1. Instala y abre VacuPet en un teléfono Android con Google Play Services. Inicia sesión y entra en **Comunidad Vacupet**.
2. Toca el icono de llave de la barra superior. VacuPet obtiene y muestra el token FCM.
3. En Android 13 o posterior, concede el permiso de notificaciones desde ese diálogo.
4. Copia el token. En Firebase Console, abre **Messaging** (o **Campaigns/Messaging**), crea un mensaje de notificación y elige **Send test message / Probar en dispositivo**. Pega el token copiado.
5. Envía el mensaje `Laboratorio: revisar estación`. Prueba primero con VacuPet abierta y luego en segundo plano.
6. En primer plano, `FirebaseMessagingService` muestra el aviso. En segundo plano, Android presenta automáticamente los mensajes FCM de tipo notificación.

Esta integración cumple la práctica de envío manual desde Firebase Console. No envía avisos automáticamente al crear publicaciones en Comunidad; para eso se necesitaría un backend que invoque FCM.

### Compartir una ficha por Bluetooth

1. En dos teléfonos Android con Bluetooth clásico, instala la misma compilación y vincúlalos desde los Ajustes del sistema.
2. En ambos teléfonos, abre **Compartir ficha de mascota** o entra desde el detalle de una mascota y concede el permiso **Dispositivos cercanos**.
3. En el teléfono receptor, pulsa **Esperar ficha**. En el emisor, selecciona el teléfono vinculado.
4. El emisor selecciona la ficha y pulsa **Enviar ficha por Bluetooth**. El receptor puede revisarla y tocar **Agregar a mis mascotas**.
5. Se transfieren nombre, especie, cumpleaños, vacunas e información adicional; la foto no se envía. La conexión es local y ambos teléfonos deben tener VacuPet abierta.

---

## 👩‍💻 Autoría

Desarrollado por:
- **Michele** ([@mmich-exe](https://github.com/mmich-exe))
- **Christopher** ([@Multi-Fruit](https://github.com/Multi-Fruit))

*Asignatura: Programación de Aplicaciones Móviles — INACAP.*
