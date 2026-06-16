# 🚗 Uso de Kafka en el Monolito (EzPark-Web-Service)

El monolito utiliza **Apache Kafka** como su bus de eventos principal. A pesar de ser una única aplicación monolítica, está diseñada bajo principios de **Diseño Guiado por el Dominio (DDD)** y contextos delimitados. Para simular el desacoplamiento de una arquitectura de microservicios y evitar llamadas de base de datos inter-contexto directas, los módulos se comunican entre sí de forma reactiva mediante dos patrones:

1. **Mensajería Asíncrona (Sagas / Eventos de Dominio)**: Acciones disparadas por eventos, como la creación automática de un perfil cuando un usuario se registra.
2. **Mensajería Síncrona sobre Kafka (Request-Response)**: Implementada mediante la combinación de un `KafkaEventPublisher`, un listener de respuesta, y la clase utilitaria `ResponseRegistry` que bloquea hilos de forma síncrona esperando que otro módulo responda con un identificador de correlación (`correlationId`).

A continuación se detalla cómo utiliza Kafka cada módulo del monolito:

---

## 1. Módulo `shared` (Núcleo de Mensajería)
Proporciona la infraestructura común y utilidades necesarias para la publicación y el registro de eventos.
* **Componentes clave**:
  * [KafkaBaseConfig](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/shared/config/KafkaBaseConfig.java): Configura el administrador de Kafka (`KafkaAdmin`) con los servidores de bootstrap del entorno.
  * [KafkaEventPublisher](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/shared/infrastructure/messaging/KafkaEventPublisher.java): Wrapper alrededor de `KafkaTemplate<String, Object>` para simplificar la publicación de eventos y logs.
  * [ResponseRegistry](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/shared/infrastructure/messaging/ResponseRegistry.java): Registra los hilos en espera mediante `CompletableFuture` asociados a un `correlationId` único, liberándolos en cuanto el listener correspondiente recibe la respuesta de Kafka.

---

## 2. Módulo `iam` (Gestión de Accesos e Identidad)
Es el punto de inicio en el registro de usuarios. Actúa como **publicador** asíncrono.
* **Tópicos creados/usados**: `user-signed-up` (Definido en `IamKafkaConfig.TOPIC_USER_SIGNED_UP`).
* **Comportamiento**:
  * Al registrarse un usuario con éxito, [UserCommandServiceImpl](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/iam/application/internal/commandservices/UserCommandServiceImpl.java) publica un evento `UserSignedUpEvent` al tópico `user-signed-up` para notificar al resto del sistema.

---

## 3. Módulo `profiles` (Perfiles de Usuario)
Administra los perfiles de los usuarios y valida su existencia a petición de otros módulos. Actúa como **consumidor** y **publicador**.
* **Tópicos creados/usados**:
  * `profile-validation-request` (Consumo)
  * `profile-validation-response` (Publicación)
  * `user-signed-up` (Consumo)
* **Comportamiento**:
  * [ProfileKafkaListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/profiles/infrastructure/messaging/ProfileKafkaListener.java) escucha de `user-signed-up` para crear de forma autónoma e idempotente un perfil de usuario asociado al nuevo ID.
  * Escucha peticiones de validación de perfiles en `profile-validation-request`, verifica su existencia en base de datos y responde de vuelta en `profile-validation-response`.

---

## 4. Módulo `vehicles` (Gestión de Vehículos)
Valida la existencia de perfiles para registrar vehículos y responde a consultas sobre patentes/vehículos existentes. Actúa como **consumidor** y **publicador**.
* **Tópicos creados/usados**:
  * `vehicle-validation-request` (Consumo)
  * `vehicle-validation-response` (Publicación)
  * `profile-validation-request` (Publicación via facade)
  * `profile-validation-response` (Consumo)
* **Comportamiento**:
  * [VehicleKafkaListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/vehicles/infrastructure/messaging/VehicleKafkaListener.java) escucha peticiones de otros contextos para comprobar la validez de un vehículo por ID y publica el resultado.
  * [VehicleResponseListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/vehicles/infrastructure/messaging/VehicleResponseListener.java) captura las respuestas de validación de perfiles para desbloquear hilos bloqueados por el facade.
  * [KafkaProfileContextFacade](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/vehicles/application/internal/outboundservices/acl/KafkaProfileContextFacade.java) envía una petición de validación de perfil y bloquea el hilo esperando confirmación antes de permitir la creación de un vehículo.

---

## 5. Módulo `parkings` (Estacionamientos, Horarios y Ubicaciones)
Valida y procesa comandos u operaciones complejas de estacionamientos (como marcas de horarios disponibles o consultas de ubicación). Actúa como **consumidor** y **publicador**.
* **Tópicos creados/usados**:
  * `parking-validation-request` / `parking-validation-response`
  * `parking-commands-request` / `parking-commands-response`
  * `parking-queries-request` / `parking-queries-response`
  * `profile-validation-response` (Consumo)
* **Comportamiento**:
  * [ParkingKafkaListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/parkings/infrastructure/messaging/ParkingKafkaListener.java) maneja peticiones de validación de existencia, peticiones de consultas complejas (queries) y ejecución remota de comandos de estado (como liberar o reservar horarios) provenientes de reservas.
  * [ParkingResponseListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/parkings/infrastructure/messaging/ParkingResponseListener.java) procesa las respuestas de perfiles para completar la creación de estacionamientos.

---

## 6. Módulo `reservations` (Gestión de Reservas)
Es uno de los módulos más acoplados a Kafka debido a que necesita comprobar la validez de múltiples contextos (perfiles, vehículos, estacionamientos y horarios) antes de aprobar una reserva. Actúa como **consumidor** y **publicador**.
* **Tópicos creados/usados**:
  * `reservation-validation-request` / `reservation-validation-response`
  * `reservation-commands-request` / `reservation-commands-response`
  * Publica en: `vehicle-validation-request`, `parking-validation-request`, `profile-validation-request`, `parking-queries-request`, `parking-commands-request`.
  * Consume de: sus respectivos tópicos de response para liberar el hilo de la llamada síncrona.
* **Comportamiento**:
  * [ReservationKafkaListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/reservations/infrastructure/messaging/ReservationKafkaListener.java) procesa peticiones de validación de la propia reserva y peticiones de actualización de estado del comando.
  * [ReservationResponseListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/reservations/infrastructure/messaging/ReservationResponseListener.java) canaliza todas las respuestas de validación externas (de vehículos, perfiles, estacionamientos, comandos y queries) hacia el `ResponseRegistry` local.
  * Sus clases de Facade de ACL (`KafkaVehiclesContextFacade`, `KafkaProfileContextFacade`, `KafkaScheduleContextFacade`, `KafkaParkingContextFacade`) emiten eventos de solicitud y bloquean la transacción en curso hasta que reciben una respuesta de validación exitosa.

---

## 7. Módulo `payments` (Gestión de Pagos)
Se encarga de procesar los pagos y notificar la aprobación correspondiente de las reservas. Actúa como **consumidor** y **publicador**.
* **Tópicos creados/usados**:
  * `reservation-commands-request` (Publicación)
  * `reservation-commands-response` (Consumo)
* **Comportamiento**:
  * Al completarse con éxito un pago, [PaymentCommandServiceImpl](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/payments/application/internal/commandservices/PaymentCommandServiceImpl.java) utiliza el [KafkaReservationContextFacade](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/payments/application/internal/outboundservices/acl/KafkaReservationContextFacade.java) para enviar un comando de aprobación de reserva sobre Kafka.
  * [PaymentResponseListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/payments/infrastructure/messaging/PaymentResponseListener.java) escucha la confirmación del cambio de estado en la reserva para liberar la transacción de pago.

---

## 8. Módulo `reviews` (Calificaciones y Reseñas)
Permite a los usuarios calificar estacionamientos, validando previamente que el perfil que califica y el estacionamiento calificado existan. Actúa como **consumidor** y **publicador**.
* **Tópicos creados/usados**:
  * `profile-validation-request` / `profile-validation-response`
  * `parking-validation-request` / `parking-validation-response`
* **Comportamiento**:
  * [ReviewResponseListener](file:///c:/Users/USUARIO/Documents/Proyectos/EzPark-Web-Service/src/main/java/com/ezpark/web_service/reviews/infrastructure/messaging/ReviewResponseListener.java) escucha respuestas de perfiles y estacionamientos.
  * Al crearse una reseña, se emiten peticiones de validación de perfil y de estacionamiento para asegurar que no se califiquen recursos inexistentes.

---

## Resumen de Uso por Módulo

| Módulo | Publica en Tópicos | Escucha de Tópicos | Utilidad Principal |
| :--- | :--- | :--- | :--- |
| **shared** | *Genérico* | - | Core de publicación y registro de hilos (`ResponseRegistry`). |
| **iam** | `user-signed-up` | - | Notificar el registro exitoso de un nuevo usuario. |
| **profiles** | `profile-validation-response` | `user-signed-up`, `profile-validation-request` | Creación de perfiles automática y validación de existencia. |
| **vehicles** | `vehicle-validation-response`, `profile-validation-request` | `vehicle-validation-request`, `profile-validation-response` | Validar vehículos y consultar existencia de propietarios. |
| **parkings** | `parking-validation-response`, `parking-commands-response`, `parking-queries-response`, `profile-validation-request` | `parking-validation-request`, `parking-commands-request`, `parking-queries-request`, `profile-validation-response` | Ejecución de comandos de horarios, consultas y validaciones. |
| **reservations** | `reservation-validation-response`, `reservation-commands-response`, `profile-validation-request`, `vehicle-validation-request`, `parking-validation-request`, `parking-queries-request`, `parking-commands-request` | `reservation-validation-request`, `reservation-commands-request`, `profile-validation-response`, `vehicle-validation-response`, `parking-validation-response`, `parking-queries-response`, `parking-commands-response` | Orquestación completa de pre-requisitos de reserva. |
| **payments** | `reservation-commands-request` | `reservation-commands-response` | Solicitar aprobación de reserva ante un pago exitoso. |
| **reviews** | `profile-validation-request`, `parking-validation-request` | `profile-validation-response`, `parking-validation-response` | Validar usuario y estacionamiento calificados. |
