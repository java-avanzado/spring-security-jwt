# Proyecto: API Gateway + Resource Server + Keycloak (Docker)

Este repositorio muestra un stack mínimo, listo para ejecutar con Docker
Compose, que integra:

- API Gateway (Spring Cloud Gateway + OAuth2 Client) para iniciar sesión con
  Keycloak y hacer Token Relay a los servicios internos.
- Resource Server (Spring Security) que valida JWT y aplica control de acceso
  por roles.
- Keycloak 26 con Postgres 16 como Identity Provider (IdP).

Tecnologías principales:
- Java 21
- Maven multi-módulo
- Spring Boot 3.3.x
- Spring Cloud Gateway
- Spring Security (Resource Server)
- Keycloak 26 + Postgres 16 (Docker)

## Arquitectura y puertos

- api-gateway (8081): front-door del sistema. Inicia el login con Keycloak
  usando Authorization Code y reenvía el access token a los servicios internos (
  Token Relay).
- resource-server (8082): API protegida que valida el JWT (issuer = Keycloak) y
  controla acceso por roles.
- keycloak (8080): servidor IdP para autenticación y emisión de tokens.
- postgres (5432): base de datos para Keycloak.

Diagrama de alto nivel (PlantUML):

```plantuml
@startuml
hide footbox
actor User as U
participant "API Gateway (8081)" as G
participant "Keycloak (8080)" as K
participant "Resource Server (8082)" as R

U -> G: Solicita /resource/api/user
G -> K: Redirige a login (OIDC Authorization Code)
U -> K: Credenciales
K -> G: Redirige con authorization code
G -> K: Intercambia code por tokens (access_token, id_token)
K --> G: Tokens
G -> R: Llama /api/user con Authorization: Bearer access_token (Token Relay)
R -> K: Descarga JWKS / valida issuer
K --> R: JWKS
R --> G: 200 OK
G --> U: 200 OK
@enduml
```

## Cómo ejecutar con Docker Compose

1) Levanta todo el stack:

```bash
docker compose up -d --build
```

2) Servicios expuestos:

- API Gateway: http://localhost:8081
- Resource Server (directo, para depurar): http://localhost:8082
- Keycloak Admin Console: http://localhost:8080 (admin / admin)

3) Ver logs (ejemplos):
```bash
docker compose logs -f api-gateway
docker compose logs -f resource-server
docker compose logs -f keycloak
```

4) Parar y limpiar:
```bash
docker compose down -v
```

## Configuración de Keycloak (mínima)

El compose levanta Keycloak vacío. Pasos típicos para probar el flujo
end-to-end:

1. Crea un Realm (por ejemplo, `java-avanzado`). Si usas otro nombre, actualiza
   `api-gateway/src/main/resources/application.yml` (keycloak-client.realm) y,
   si corresponde, la variable del resource-server en compose.
2. Crea un Client confidencial llamado `api-gateway`:
    - Access Type: confidential
    - Client Authentication: ON
    - Valid Redirect URIs: `http://localhost:8081/login/oauth2/code/keycloak`
    - Web origins: `http://localhost:8081` (y tu frontend si aplica)
    - Copia el Client Secret y ajústalo en
      `api-gateway/src/main/resources/application.yml` (
      keycloak-client.client-secret) o vía env var.
3. Usuarios y roles:
    - Crea usuarios en el realm.
    - Define roles de cliente para `api-gateway` (por ejemplo, `USER`, `ADMIN`).
    - Asigna a cada usuario los Client Roles del cliente `api-gateway` que
      correspondan.

Importante sobre roles en el JWT:

- El resource-server extrae authorities desde el claim
  `resource_access.api-gateway.roles` y las mapea a `ROLE_...`.
- Por ello, usa Client Roles del cliente `api-gateway` para controlar acceso.

## Configuración del API Gateway

Archivo: `api-gateway/src/main/resources/application.yml`

- Puerto: 8081
- OAuth2 Client: registrado como `keycloak`, con issuer
  `${keycloak-client.server-url}/realms/${keycloak-client.realm}`.
- Flujo: Authorization Code (oauth2Login) con login en Keycloak.
- Token Relay: el gateway reenvía el access token a los servicios internos.
- Rutas:
    - id: `resource-server`
        - Predicado: `Path=/resource/**`
        - Filtro: `StripPrefix=1`
        - URI destino: `http://resource-server:8082`

Ejemplos de navegación a través del gateway:

- http://localhost:8081/resource/api/public
- http://localhost:8081/resource/api/user
- http://localhost:8081/resource/api/admin

Al navegar a endpoints protegidos, el gateway iniciará el login contra Keycloak;
tras autenticarse, el token se reenvía al resource-server.

## Configuración del Resource Server

Archivo: `resource-server/src/main/resources/application.yml`

- Puerto: 8082
- Valida JWT usando JWK Set URI derivado del issuer configurado por env var en
  Docker Compose:
    -
    `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI=http://keycloak:8080/realms/java-avanzado`
- Conversión de roles: un conversor personalizado lee
  `resource_access.api-gateway.roles` del token y crea authorities `ROLE_...`.

Endpoints expuestos por el resource-server (consumir preferentemente a través
del gateway):

- GET /api/public -> público
- GET /api/user -> requiere ROLE_USER o ROLE_ADMIN
- GET /api/admin -> requiere ROLE_ADMIN

Vía gateway quedarían bajo `/resource/...`.

## Pruebas rápidas

- Público (sin login):
    - `curl http://localhost:8081/resource/api/public`
- Acceso autenticado vía navegador:
    - Abre `http://localhost:8081/resource/api/user` y autentícate en Keycloak.
- Respuesta directa (sin gateway) para depuración:
    -
    `curl -H "Authorization: Bearer <ACCESS_TOKEN>" http://localhost:8082/api/user`

## Variables de entorno útiles

- Resource Server (docker-compose.yml):
    - `SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI` → issuer de
      Keycloak dentro de la red de Docker, p.ej.
      `http://keycloak:8080/realms/java-avanzado`.
- API Gateway (application.yml o env):
    - `keycloak-client.server-url`, `keycloak-client.realm`,
      `keycloak-client.client-id`, `keycloak-client.client-secret`.
    - `OAUTH2_REDIRECT_URI` si necesitas personalizar la URL de redirección.

## Notas

- Cambia las credenciales por defecto de Keycloak en entornos reales.
- Si cambias el nombre del cliente en Keycloak, actualiza el `CLIENT_ID`
  esperado por el conversor en el resource-server o alinea los nombres.
- El puerto 5432 está mapeado para depuración local; no es necesario para el
  flujo normal.
