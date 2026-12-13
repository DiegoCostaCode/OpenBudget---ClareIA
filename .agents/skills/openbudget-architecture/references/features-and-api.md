# Features & API — OpenBudget

Base: `http://localhost:8080`. Todas as rotas de negócio terminam com **`/`** (Spring Boot 4 não casa barra final
automaticamente — `/category` ≠ `/category/`). Exceção: `/health` aceita `/health` e `/health/`.

## Endpoints

| Método | Rota | Auth | Body / Query | Resposta |
|---|---|---|---|---|
| GET | `/health` ou `/health/` | público | — | 200 / 503 `HealthResponseDTO` (`no-store`) |
| POST | `/users/` | público | `UserRequestDTO` | 201 `UserResponseDTO{name,email,savingsTargetPercentage,emailVerified}` + envia OTP de verificação (409 duplicado, 429 rate limit, 503 erro e-mail) |
| PUT | `/users/savings-target/` | ✔ | `UpdateSavingsTargetRequestDTO` | 200 `UserResponseDTO` |
| POST | `/auth/` | público | `LoginRequestDTO{email,password,rememberMe?}` | 200 vazio + `Set-Cookie: acessToken=...` e `refreshToken=...` (401 inválido, 429 lockout/rate limit) |
| POST | `/auth/refresh/` | público (lê cookie `refreshToken`) | — | 200 vazio + novos cookies rotacionados `acessToken` e `refreshToken` (401 + limpa cookies se inválido/reusado, 429 rate limit) |
| POST | `/auth/logout/` | público / idempotente | — | 200 vazio + revoga família de refresh token no banco e limpa `acessToken`/`refreshToken` (`Max-Age=0`) |
| GET | `/auth/` | cookie obrigatório (lê principal) | — | 200 `UserResponseDTO` ("me") |
| GET | `/auth/required-info/` | cookie obrigatório | — | 200 `RequiredInfoResponseDTO{completed,emailVerified,pendingRequirements}` (401) |
| POST | `/auth/email-verification/resend/` | público ou autenticado | `ResendEmailVerificationRequestDTO{email?}` (opcional se logado) | 200 `EmailVerificationMessageResponseDTO` (400/429/503) |
| POST | `/auth/email-verification/verify/` | público ou autenticado | `VerifyEmailRequestDTO{email?,code}` (`email` opcional se logado) | 200 `EmailVerificationMessageResponseDTO` (400/429) |
| POST | `/auth/forgot-password/` | público | `ForgotPasswordRequestDTO{email}` | 200 `PasswordResetMessageResponseDTO` (429 cooldown/rate limit, 503 erro e-mail) |
| POST | `/auth/verify-reset-code/` | público | `VerifyResetCodeRequestDTO{email,code}` | 200 `VerifyResetCodeResponseDTO{resetToken,expiresInSeconds}` (400/429) |
| POST | `/auth/reset-password/` | público | `ResetPasswordRequestDTO{resetToken,newPassword}` | 200 `PasswordResetMessageResponseDTO` (400/429) |
| POST | `/category/` | ✔ | `CategoryRequestDTO{name}` | 201 `CategoryResponseDTO{id,name}` |
| GET | `/category/` | ✔ | — | 200 lista do usuário |
| POST | `/transaction/` | ✔ | `TransactionRequestDTO` | 201 `TransactionResponseDTO` |
| GET | `/transaction/` | ✔ | — | 200 lista do usuário |
| PUT | `/transaction/{id}` | ✔ | `TransactionRequestDTO` | 200 (category default `"Outros"`) |
| PATCH | `/transaction/{id}` | ✔ | `TransactionPatchRequestDTO` | 200 (edição parcial, isolamento multi-tenant) |
| DELETE | `/transaction/{id}` | ✔ | — | 200 texto / 404 |
| GET | `/transaction/generateview/` | ✔ | query `days` (30/90/365) ou `startDate` & `endDate` (ISO, ≤366d) | 200 `MonthlyProjectionResponseDTO` |
| POST | `/recurrence/` | ✔ | `RecurrenceRequestDTO` (`dayOfMonth`, `tag`, `active`, `category`) | 201 `RecurrenceResponseDTO` |
| GET | `/recurrence/` | ✔ | — | 200 lista (ativas e pausadas) |
| GET | `/recurrence/{id}` | ✔ | — | 200 / 404 |
| PUT | `/recurrence/{id}` | ✔ | `RecurrenceRequestDTO` | 200 `RecurrenceResponseDTO` (atualiza transações ≥ hoje) |
| PATCH | `/recurrence/{id}` | ✔ | `RecurrencePatchRequestDTO` (`active`, campos opcionais) | 200 `RecurrenceResponseDTO` (pausa/reativa e sincroniza futuras) |
| DELETE | `/recurrence/{id}` | ✔ | — | 200 texto (apaga transações geradas em cascata) |
| GET | `/savings/history/` | ✔ | — | 200 `List<MonthlyClosingResponseDTO>` (extrato on-demand) |
| GET | `/savings/summary/` | ✔ | — | 200 `SavingsSummaryResponseDTO` (resumo de patrimônio) |
| GET | `/swagger-ui/**`, `/v3/api-docs/**` | público | — | OpenAPI / Swagger UI |

---

## Autenticação, Lockout & Recuperação de Senha

### JWT em Cookie, Refresh Token Rotativo, "Lembrar de mim" & Logout (`AuthService` + `RefreshTokenService` + `JwtAuthenticationFilter`)
- `POST /auth/` autentica via `AuthenticationManager` → gera `acessToken` JWT (`sub=email`, `iss=JWT_ISSUER`, `exp=ACCESS_TOKEN_EXPIRATION_SECONDS`, padrão `900s` = 15 min) + `refreshToken` opaco (32 bytes Base64URL, salvo em `app_auth.refresh_tokens` como **SHA-256 hex**):
  - `rememberMe=false` (padrão): `refreshToken` é enviado como **cookie de sessão** (sem `Max-Age`, apaga ao fechar o navegador) com expiração no banco de `REFRESH_TOKEN_EXPIRATION_SECONDS` (padrão `43200s` = 12h).
  - `rememberMe=true`: `refreshToken` é persistente com `Max-Age` e expiração de `REFRESH_TOKEN_REMEMBER_ME_EXPIRATION_SECONDS` (padrão `1209600s` = 14 dias).
  - `COOKIE_REFRESH_PATH` tem padrão `/` para funcionar tanto direto quanto atrás de proxy `/api/*` (Caddy na OCI).
- `POST /auth/refresh/` valida o cookie `refreshToken`, rotaciona o token (revoga o anterior e emite novo na mesma `family_id` preservando `rememberMe`) e emite novo par `acessToken` + `refreshToken`. Se detectar **reuso de token já revogado**, revoga toda a `family_id` (`@Transactional(noRollbackFor = InvalidRefreshTokenException.class)`), limpa os cookies (`Max-Age=0`) e retorna `401`.
- `POST /auth/logout/` revoga a família do `refreshToken` no banco (idempotente) e retorna `Set-Cookie` com `Max-Age=0` para `acessToken` e `refreshToken`.
- `POST /auth/reset-password/` também chama `refreshTokenService.revokeAllForUser(userId)` para encerrar todas as sessões ativas.
- CORS configurado por `CORS_ALLOWED_ORIGINS` (lista separada por vírgula, com `allowCredentials=true`).
- CSRF desabilitado; sessão `STATELESS`; sem roles.

### Lockout de Login (`LoginAttemptService`)
- `AuthService.login` chama `checkNotLocked(email)` antes de autenticar.
- Após **`LOGIN_MAX_FAILED_ATTEMPTS`** (padrão `5`) tentativas falhas, seta `lockout_until = now + LOGIN_LOCKOUT_MINUTES` (padrão `15 min`).
- Enquanto bloqueada, a conta recebe **`429 Too Many Requests`** com header `Retry-After` (segundos restantes).
- Login com sucesso ou conclusão do reset de senha chama `resetAttempts(user)` e zera o bloqueio.

### Recuperação de Senha em 3 Etapas (`PasswordResetService`)
1. **`POST /auth/forgot-password/`**:
   - **Anti-enumeração:** sempre retorna `200` com mensagem genérica, mesmo se o e-mail não existir.
   - Cooldown de **`PASSWORD_RESET_COOLDOWN_SECONDS`** (padrão `60s`) por conta → `429` + `Retry-After`.
   - Invalida tokens ativos anteriores, gera código OTP numérico de 6 dígitos (`SecureRandom`), salva hash BCrypt com TTL de **`PASSWORD_RESET_CODE_TTL_MINUTES`** (padrão `15 min`) e envia via `EmailSender` (`EmailTemplate.PASSWORD_RESET`).
2. **`POST /auth/verify-reset-code/`**:
   - Valida código (`^\d{6}$`), expiração e limite de **`PASSWORD_RESET_MAX_ATTEMPTS`** (`5`) erros (anotado com `@Transactional(noRollbackFor = InvalidResetCodeException.class)` para persistir o incremento de `failedAttempts`).
   - Ao validar, gera `resetToken` criptográfico de 32 bytes Base64URL, persiste apenas o `SHA-256` hex em `reset_token_hash` com TTL de **`PASSWORD_RESET_TOKEN_TTL_MINUTES`** (`10 min`) e devolve `{ resetToken, expiresInSeconds }`.
3. **`POST /auth/reset-password/`**:
   - Valida `resetToken` (não usado, não invalidado, não expirado), complexidade da senha (`≥6`, maiúscula + minúscula + dígito) e **impede reuso** da senha atual ou de qualquer hash em `app_auth.password_history`.
   - Atualiza senha, grava novo registro em `password_history`, limpa lockout (`loginAttemptService.resetAttempts`) e invalida o token. **Não faz login automático.**

### Verificação de E-mail & Check de Informações Obrigatórias (`EmailVerificationService` + `EmailVerificationFilter`)
- **Na criação de conta (`POST /users/`):** conta nasce com `email_verified = false` e dispara automaticamente código OTP de 6 dígitos (`EmailTemplate.EMAIL_VERIFICATION`, TTL padrão `15 min`).
- **Para contas já existentes e pós-login (`GET /auth/required-info/`):** retorna `{ completed, emailVerified, pendingRequirements }` (enum extensível `RequiredAccountInfo`, iniciando com `EMAIL_VERIFICATION`) para o frontend conduzir a verificação imediatamente após o login.
- **Reenvio e confirmação (`POST /auth/email-verification/resend/` e `POST /auth/email-verification/verify/`):** funcionam tanto **deslogado** (logo após cadastro, exigindo `email`, com anti-enumeração e proteção timing-safe) quanto **autenticado** (usando a sessão ativa, `email` opcional). Cooldown de `60s` (`429` + `Retry-After`) e máx. `5` tentativas por código (`@Transactional(noRollbackFor = InvalidVerificationCodeException.class)`).
- **Hard Gate (`EmailVerificationFilter`):** registrado após `RateLimitFilter`; bloqueia com **`403 Forbidden`** (`ErrorResponse` JSON) chamadas autenticadas de contas com `emailVerified == false` para `/transaction/**`, `/category/**`, `/recurrence/**` e `/savings/**`, liberando `/auth/**`, `/users/**` e `/health/**`. Assim que o e-mail é verificado, o acesso é liberado imediatamente na próxima requisição sem relogar.

---

## Camada de E-mail Orientada a Templates (`common/mail/`)

- **Padrão do projeto:** a plataforma de e-mail detém o layout e o texto (editáveis sem deploy); o backend nunca monta HTML nos services.
- **Contrato:** `EmailSender.send(EmailMessage(toEmail, toName, EmailTemplate, Map<String, Object> params))`.
- **Implementações** (ativadas por `app.mail.provider` / `MAIL_PROVIDER`):
  - `log` (padrão): `LogEmailSender` imprime destinatário, `EmailTemplate` e `params` no log.
  - `brevo`: `BrevoEmailSender` faz `POST` na API HTTP v3 (`https://api.brevo.com/v3/smtp/email`) com header `api-key` (`MAIL_API_KEY`) enviando `{ templateId, to, params }` (e `sender` somente se `MAIL_FROM_EMAIL` não estiver vazio, via `@JsonInclude(NON_NULL)`).
- **Mapeamento de templates:** `app.mail.templates.<propertyKey>` (ex.: `app.mail.templates.password-reset=${MAIL_TEMPLATE_PASSWORD_RESET:}`, `app.mail.templates.email-verification=${MAIL_TEMPLATE_EMAIL_VERIFICATION:}`).
- **Parâmetros de `EmailTemplate.PASSWORD_RESET` e `EmailTemplate.EMAIL_VERIFICATION`:** `name`, `code`, `ttlMinutes` (na Brevo: `{{ params.name }}`, `{{ params.code }}`, `{{ params.ttlMinutes }}`).

---

## Rate Limiting Global (`common/ratelimit/`)

- Implementado com **Bucket4j + Caffeine** em memória no `RateLimitFilter` (registrado após `JwtAuthenticationFilter` no `SecurityConfig`, com `FilterRegistrationBean.setEnabled(false)` para evitar dupla execução).
- Ignora `OPTIONS`, `/health`, `/health/`, `/error`, `/swagger-ui/**`, `/v3/api-docs/**`.
- Usa `server.forward-headers-strategy=framework` para resolver o IP real atrás de proxy (Render / Nginx OCI).
- Retorna **`429 Too Many Requests`** com `ErrorResponse` JSON + headers `Retry-After` e `X-Rate-Limit-Remaining`.

| Tier | Rotas | Padrão | Chave |
|---|---|---|---|
| `SIGNUP` | `POST /users/` | 5 req / 3600s | IP |
| `LOGIN` | `POST /auth/` | 20 req / 900s | IP |
| `TOKEN_REFRESH` | `POST /auth/refresh/` | 30 req / 900s | IP |
| `PASSWORD_RESET` | `POST /auth/forgot-password/` | 5 req / 900s | IP |
| `PASSWORD_RESET_VERIFY` | `POST /auth/verify-reset-code/`, `POST /auth/reset-password/` | 10 req / 900s | IP |
| `EMAIL_VERIFICATION_SEND` | `POST /auth/email-verification/resend/` | 5 req / 900s | IP |
| `EMAIL_VERIFICATION_VERIFY` | `POST /auth/email-verification/verify/` | 10 req / 900s | IP |
| `DEFAULT_API` | Demais rotas | 120 req / 60s | `user:<id>` se autenticado, senão IP |

---

## Recorrências (`RecurrenceService`)

Ao criar (`@Transactional createRecurrence`):
1. Mapper monta entidade (`lastOccurrence = startDate`, resolve/cria categoria por nome com default `"Outros"`).
2. `setUser`, `advanceNextExecutionDate()`, `save`.
3. `generateTransactions`: itera de `startDate` até `min(startDate + projection-window-months, endDate)` no passo da frequência; para cada data **≥ hoje** sem transação existente chama `TransactionService.createTransaction`.
4. Suporta pausa/reativação via `PATCH /recurrence/{id}` sincronizando transações futuras.

- Janela: `app.recurrence.projection-window-months=12`.
- **Não há job agendado** (`@Scheduled`).

## Projeção de saldo (`TransactionService.generateProjection`)

- **Modos de janela:**
  - Horizonte móvel (`?days=30|90|365`, padrão `30`, máx. `366`): `days` de `hoje - 5 dias` até `hoje + days`; métricas de período de `hoje` até `hoje + days`.
  - Período personalizado (`?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD`): prevalece sobre `days`; valida par completo, ISO válido, `endDate >= startDate` e intervalo ≤ `366` dias (HTTP 400).
- **Saldo mensal (zera na virada de mês):** `runningBalance` reinicia em `0.00` todo dia `01` de cada mês. Para janelas que começam no meio do mês, o saldo de abertura acumula do dia `01` daquele mês até `windowStart - 1`. Simula transações materializadas + recorrências ativas (`active == true`).
- Bloco **`summary`** (`ProjectionSummaryDTO`):
  - Saúde do mês corrente (ancorada em **hoje**): `totalMonthlyIncome`, `targetSavingsPercentage`, `targetSavingsAmount`, `projectedEndBalance`, `projectedSavingsPercentage`, `discretionaryPoolRemaining`, `daysRemainingInMonth`, `safeDailyAllowance`, `spentToday`, `remainingToday`, `healthStatus` (`HEALTHY | WARNING | CRITICAL`).
  - Métricas do período analisado: `periodStartDate`, `periodEndDate`, `isCustomPeriod`, `todayBalance`, `periodInflow`, `periodOutflow`, `minBalance`, `minBalanceDate`, `categories`, `upcoming`.
