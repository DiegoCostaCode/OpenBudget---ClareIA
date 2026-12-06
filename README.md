# OpenBudget (ClareIA) — Backend API

Backend REST em **Java 21 + Spring Boot 4** para a plataforma open-source de finanças pessoais **OpenBudget (ClareIA)**, focada em **fluxo de caixa projetado**, recorrências automáticas, saúde financeira (*Safe-to-Spend*) e histórico de fechamentos mensais.

---

## Stack Tecnológica

| Camada | Tecnologia |
|---|---|
| Linguagem & Runtime | Java 21 (Gradle Wrapper) |
| Framework | Spring Boot **4.0.6** (WebMVC, Data JPA, Security, Validation) |
| Banco de Dados & Migrations | PostgreSQL + **Flyway** (`public`, `app_auth`, `finance`) + Hibernate (`ddl-auto=validate`) |
| Autenticação & Segurança | JWT (`com.auth0:java-jwt`, HMAC256) em cookie `HttpOnly` (`acessToken`), lockout de login e recuperação de senha em 3 etapas |
| Rate Limiting | **Bucket4j** + **Caffeine** (controle por IP e por usuário autenticado) |
| E-mail Transacional | Camada agnóstica orientada a templates hospedados (`log` em dev / **Brevo API HTTP v3** em produção) |
| Documentação API | Springdoc OpenAPI 3 (`/swagger-ui/index.html`, `/v3/api-docs`) |
| Deploy | `Dockerfile` multi-stage (Temurin 21 JDK → JRE), Render + Supabase PostgreSQL |

---

## Estrutura Modular

Pacote raiz: `br.com.diegocosta.openbudget`

- `auth/` — Autenticação JWT/cookie, cadastro de usuários, lockout progressivo (`LoginAttemptService`), histórico de senhas (`PasswordHistory`) e recuperação de senha em 3 etapas (`PasswordResetService`).
- `finance/` — Categorias, transações (com `PATCH`), recorrências (com pausa/reativação), projeção diária de saldo com reset mensal e *Safe-to-Spend*, e fechamento mensal de poupança (`SavingsService`).
- `common/` — Health check (`/health`), `GlobalExceptionHandler` com `ErrorResponse` padronizado, camada de e-mail por templates (`common/mail/`) e rate limiting (`common/ratelimit/`).

---

## Como Rodar Localmente

### 1. Subir PostgreSQL (opcional via Docker Compose)
```powershell
docker compose up -d
```

### 2. Configurar variáveis de ambiente
Copie `.env.example` para `.env` e preencha os valores (veja [`.env.example`](.env.example)):

| Variável | Obrigatória | Padrão | Descrição |
|---|---|---|---|
| `dbUrl`, `dbUser`, `dbPassword` | Sim | — | Conexão JDBC PostgreSQL |
| `JWT_SECRET`, `JWT_ISSUER` | Sim | — | Assinatura e emissor do token JWT |
| `CORS_ALLOWED_ORIGINS` | Não | `http://localhost:4200` | Origens permitidas separadas por vírgula |
| `COOKIE_SECURE`, `COOKIE_SAMESITE` | Não | `false` / `Lax` | Em produção cross-site: `true` / `None` |
| `MAIL_PROVIDER` | Não | `log` | `log` (imprime no console) ou `brevo` |
| `MAIL_API_KEY` | Se `brevo` | — | API Key v3 da Brevo (`xkeysib-...`) |
| `MAIL_TEMPLATE_PASSWORD_RESET` | Se `brevo` | — | ID numérico do template na Brevo |
| `MAIL_FROM_EMAIL`, `MAIL_FROM_NAME` | Não | vazio / `OpenBudget` | Override opcional do remetente do template |

Outras variáveis opcionais para tuning de segurança (`PASSWORD_RESET_*`, `LOGIN_*`, `RATE_LIMIT_*`) estão documentadas em [`src/main/resources/application.properties`](src/main/resources/application.properties).

### 3. Executar a aplicação
```powershell
.\gradlew.bat bootRun
```

- **Swagger UI:** `http://localhost:8080/swagger-ui/index.html`
- **OpenAPI JSON:** `http://localhost:8080/v3/api-docs`
- **Health Check:** `http://localhost:8080/health`

---

## E-mail Transacional (Brevo)

O backend segue o padrão de **templates hospedados no provedor** (zero HTML no código Java):
- Os serviços de domínio disparam `EmailMessage` com `EmailTemplate` + `Map<String, Object> params`.
- Para `EmailTemplate.PASSWORD_RESET` (`MAIL_TEMPLATE_PASSWORD_RESET`), crie e ative um template na Brevo usando os parâmetros:
  - `{{ params.name }}` — nome do usuário
  - `{{ params.code }}` — código OTP de 6 dígitos
  - `{{ params.ttlMinutes }}` — minutos de validade do código (padrão `15`)

---

## Testes e Build

```powershell
# Compilação rápida
.\gradlew.bat compileJava compileTestJava

# Testes unitários (sem dependência de banco)
.\gradlew.bat test --tests "br.com.diegocosta.openbudget.auth.*" --tests "br.com.diegocosta.openbudget.common.*" --tests "br.com.diegocosta.openbudget.finance.*"

# Suite completa (requer PostgreSQL configurado)
.\gradlew.bat test

# Build da imagem Docker
docker build -t openbudget .
```
