# Óptica Cruz — Inventario Express

Sistema full-stack de gestión de inventario ágil diseñado para la operación diaria en sala de ventas de **Óptica Cruz**. Prioriza velocidad táctil, búsqueda predictiva tolerante a errores, asistencia por voz mediante IA generativa y operación económica desplegable en capa gratuita.

---

## Características Principales

- **Búsqueda predictiva ultrarrápida:** Búsqueda tolerante a errores tipográficos, tildes y variaciones de formato sobre marca, código de modelo y variante usando PostgreSQL (`pg_trgm` + `unaccent` + índice GIN).
- **Asistente por voz con IA (Flujo Seguro):** Interpretación de lenguaje natural en español mediante **Google Gemini (`gemini-2.5-flash`)** con *Structured Outputs JSON* y confirmación segura de 1 toque (*Preview-then-Commit*) para crear armazones, ajustar stock o consultar precios sin errores silenciosos.
- **Ajuste rápido y atómico de stock:** Incremento/decremento (`+1` / `-1`) atómico a nivel de base de datos, protección estricta contra stock negativo, bloqueo optimista y auditoría ligera de movimientos (`movimientos_stock`).
- **Balance de inventario imprimible y exportable:** Valorización total en CLP, conteo de unidades, alertas de stock bajo/agotado, soporte de impresión (`@media print`) y exportación CSV.
- **Arquitectura multiplataforma (Monorepo):** Backend REST desacoplado, cliente Web minimalista (React + TypeScript) y cliente móvil Android (Kotlin + Jetpack Compose + caché local Room).

---

## Arquitectura del Monorepo

```text
Optica_Cruz_Express/
├── backend/            # API REST: Java 21 (bytecode) + Spring Boot 3.5 + Flyway + PostgreSQL
├── web/                # Cliente Web: React 19 + Vite 6 + TypeScript (identidad corporativa azul)
├── android/            # App Móvil: Kotlin + Jetpack Compose + Material 3 + Room (offline-first)
├── docker-compose.yml  # PostgreSQL 16 local para desarrollo
└── .env.example        # Plantilla documentada de variables de entorno (valores ficticios)
```

```mermaid
flowchart LR
    WEB["Web App<br/>React 19 + Vite + TS"] -->|HTTPS + JWT| API["Backend API<br/>Spring Boot 3.5 / Java 21"]
    AND["Android App<br/>Compose + Room"] -->|HTTPS + JWT| API
    API -->|JPA + pg_trgm / unaccent| DB[("PostgreSQL 16<br/>Flyway")]
    API -->|Structured JSON| AI["Google Gemini API<br/>gemini-2.5-flash"]
```

---

## Stack Tecnológico

| Capa | Tecnologías |
|---|---|
| **Backend** | Java 21, Spring Boot 3.5, Spring Security (JWT + BCrypt), Spring Data JPA, Flyway, Maven, `RestClient` |
| **Base de Datos** | PostgreSQL 16 (`pg_trgm`, `unaccent`, columnas generadas, índices GIN) |
| **IA Generativa** | Google Gemini API (`gemini-2.5-flash`) con `responseSchema` JSON estricto |
| **Frontend Web** | React 19, Vite 6, TypeScript, Web Speech API (`es-CL`), CSS tokens (`tokens.css`) y `@media print` |
| **App Android** | Kotlin, Jetpack Compose, Material Design 3, MVVM, Retrofit, Room |
| **Infraestructura** | Docker / Docker Compose (local), Neon + Render + Vercel (capa gratuita) |

---

## Seguridad y Configuración

Este repositorio es público y sigue prácticas estrictas de higiene de credenciales:
- **Cero secretos en el código:** Todas las credenciales (`DB_*`, `JWT_SECRET`, hashes BCrypt de operadores y `GEMINI_API_KEY`) se cargan exclusivamente desde variables de entorno.
- **Datos ficticios en desarrollo:** Los scripts de prueba y semillas del perfil `dev` contienen únicamente marcas y precios ficticios.

### Puesta en marcha local rápida (Backend + Web + PostgreSQL)

1. **Configurar variables de entorno:**
   ```bash
   cp .env.example .env
   ```
   Edita `.env` con tus valores locales (`JWT_SECRET` de al menos 32 caracteres, hashes BCrypt para los operadores y tu `GEMINI_API_KEY` si deseas probar el asistente de voz en vivo). Puedes generar un hash BCrypt rápidamente con:
   ```bash
   npx --yes bcryptjs-cli hash "<tu_clave_local>" 10
   ```

2. **Levantar PostgreSQL con Docker:**
   ```bash
   docker compose up -d
   ```

3. **Ejecutar el Backend:**
   ```bash
   cd backend
   mvn spring-boot:run
   ```

4. **Ejecutar el Frontend Web:**
   ```bash
   cd web
   npm install
   npm run dev
   ```
   Abrir `http://localhost:5173`.

5. **Verificar estado del backend:**
   ```bash
   curl http://localhost:8080/api/health
   ```

---

## Roadmap del Proyecto

- [x] **Etapa 0:** Definición arquitectónica, seguridad de repositorio y plantilla de configuración.
- [x] **Etapa 1:** Backend Spring Boot + PostgreSQL (Flyway, `pg_trgm`, JWT, auditoría ligera, Gemini Voz, Balance y tests).
- [x] **Etapa 2:** Frontend Web React + TypeScript (identidad corporativa azul, búsqueda predictiva, voz segura, ajustes rápidos, movimientos con deshacer y balance imprimible/CSV).
- [ ] **Etapa 3:** App Android Jetpack Compose + Room (caché local offline-first y dictado nativo).
- [ ] **Etapa 4:** Despliegue en capa gratuita (Neon + Render + Vercel) y validación end-to-end.
