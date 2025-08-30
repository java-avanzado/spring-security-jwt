# Ejemplo básico de Microservicios con Seguridad OAuth2 y Spring Security (Java 21)

Este repositorio contiene un ejemplo mínimo de un entorno de microservicios con:

- Un Authorization Server (Spring Authorization Server) que emite tokens JWT.
- Un Resource Server (API) protegido con Spring Security que valida JWT y aplica
  control de acceso por roles.

Tecnologías principales:

- Java 21
- Maven (multi-módulo)
- Spring Boot 3.3.x
- Spring Authorization Server 1.3.x

## Módulos

- `auth-server`: servidor de autorización (OAuth2/OIDC) que autentica usuarios y
  emite tokens.
- `resource-server`: API protegida que requiere un JWT válido y aplica
  restricciones por roles.

## Requisitos

- Java 21
- Maven 3.9+

## Cómo compilar

```bash
mvn -q -e -U clean package
```

## Cómo ejecutar

En terminales separadas:

1) Authorization Server en puerto 9000

```bash
mvn -q -pl auth-server -am spring-boot:run
```

2) Resource Server en puerto 8081

```bash
mvn -q -pl resource-server -am spring-boot:run
```

## Usuarios y Roles

El Authorization Server define un usuario de ejemplo en memoria:

- admin / admin123 -> ROLE_ADMIN
- user / user123 -> ROLE_USER

Los roles del usuario autenticado se incluyen dentro del token JWT en el claim
`roles` gracias a un customizer.

## Cliente OAuth2 registrado

Se registra un cliente en memoria con:

- clientId: `demo-client`
- clientSecret: `demo-secret`
- grant types: `authorization_code`, `refresh_token`, `client_credentials`
- scopes: `openid`, `profile`, `api.read`, `api.write`
- redirect URIs válidas:
    - `http://127.0.0.1:8081/login/oauth2/code/demo-client`
    - `http://127.0.0.1:8081/authorized`
    - `https://oidcdebugger.com/debug` (útil para pruebas manuales)

Nota: Para acceder a endpoints que requieren roles de usuario (no solo
credenciales de cliente), utiliza el flujo Authorization Code (no
`client_credentials`).

## Endpoints del Resource Server

- `GET http://localhost:8081/api/public` -> Público (sin autenticación)
- `GET http://localhost:8081/api/user` -> Requiere rol `ROLE_USER` o
  `ROLE_ADMIN`
- `GET http://localhost:8081/api/admin` -> Requiere rol `ROLE_ADMIN`

## Flujo de prueba (Authorization Code) con oidcdebugger.com

Esta es una forma sencilla de obtener un token para probar los endpoints
protegidos.

1. Abre: https://oidcdebugger.com/debug
2. Configura:
    - Authorization Endpoint: `http://localhost:9000/oauth2/authorize`
    - Token Endpoint: `http://localhost:9000/oauth2/token`
    - Client ID: `demo-client`
    - Client Secret: `demo-secret`
    - Redirect URI: `https://oidcdebugger.com/debug`
    - Scope: `openid profile api.read api.write`
    - Use PKCE: opcional (puedes desactivarlo en este ejemplo)
3. Haz clic en "Start" y cuando se te pida, inicia sesión:
    - Usuario: `user` (o `admin`)
    - Password: según corresponda
4. oidcdebugger intercambiará el code por un token y te mostrará el
   `access_token` (JWT).
5. Copia el `access_token` y ejecútalo contra la API:

```bash
# Ejemplo con usuario (ROLE_USER)
curl -s -H "Authorization: Bearer $ACCESS_TOKEN" http://localhost:8081/api/user | jq

# Si intentas acceder a /api/admin con ROLE_USER, debe retornar 403
curl -i -H "Authorization: Bearer $ACCESS_TOKEN" http://localhost:8081/api/admin

# Con usuario admin (ROLE_ADMIN)
curl -s -H "Authorization: Bearer $ADMIN_TOKEN" http://localhost:8081/api/admin | jq
```

## Validación de JWT en el Resource Server

El Resource Server valida automáticamente los JWT usando el `issuer-uri` del
Authorization Server (`http://localhost:9000`). También convierte el claim
`roles` en authorities de Spring (`ROLE_...`) para poder usar `hasRole(...)` en
las reglas.

## Estructura

```
.
├── pom.xml (padre)
├── auth-server
│   ├── pom.xml
│   ├── src/main/java/com/example/security/authserver
│   │   ├── AuthServerApplication.java
│   │   └── config/SecurityConfig.java
│   └── src/main/resources/application.yml
└── resource-server
    ├── pom.xml
    ├── src/main/java/com/example/security/resourceserver
    │   ├── ResourceServerApplication.java
    │   ├── config/SecurityConfig.java
    │   └── web/ApiController.java
    └── src/main/resources/application.yml
```

## Notas

- Este proyecto es solo para demostración. En producción, debes usar un almacén
  de claves seguro para las llaves JWT y una base de datos/IdP para usuarios.
- Puedes añadir una puerta de enlace (API Gateway) o más microservicios
  siguiendo el mismo patrón.

## Ejecución con Docker Compose

Este repositorio incluye archivos para contenerizar ambos servicios y
levantarlos con Docker Compose.

Requisitos:

- Docker y Docker Compose instalados

Comandos:

```bash
# Construir imágenes y levantar servicios
docker compose up -d --build

# Ver logs
docker compose logs -f auth-server
docker compose logs -f resource-server

# Probar endpoints
curl http://localhost:8081/api/public

# Parar y eliminar contenedores
docker compose down
```

Detalles:

- auth-server expone el puerto 9000.
- resource-server expone el puerto 8081 y recibe por variable de entorno el
  issuer `http://auth-server:9000` para validar los JWT dentro de la red de
  Docker.
