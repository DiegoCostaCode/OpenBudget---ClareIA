# Features & API — OpenBudget

Base: `http://localhost:8080`. Todas as rotas terminam com **`/`** (Spring Boot 4 não casa barra final
automaticamente — `/category` ≠ `/category/`).

## Endpoints

| Método | Rota | Auth | Body | Resposta |
|---|---|---|---|---|
| POST | `/users/` | público | `UserRequestDTO` | 201 `UserResponseDTO{name,email,savingsTargetPercentage}` |
| PUT | `/users/savings-target/` | ✔ | `UpdateSavingsTargetRequestDTO` | 200 `UserResponseDTO` |
| POST | `/auth/` | público | `LoginRequestDTO{email,password}` | 200 vazio + `Set-Cookie: acessToken=...` |
| GET | `/auth/` | público na config, mas precisa de cookie (lê principal) | — | 200 `UserResponseDTO` ("me") |
| POST | `/category/` | ✔ | `CategoryRequestDTO{name}` | 201 `CategoryResponseDTO{id,name}` |
| GET | `/category/` | ✔ | — | 200 lista do usuário |
| POST | `/transaction/` | ✔ | `TransactionRequestDTO` | 201 `TransactionResponseDTO` |
| GET | `/transaction/` | ✔ | — | 200 lista do usuário |
| PUT | `/transaction/{id}` | ✔ | `TransactionRequestDTO` | 200 (category default `"Outros"`) |
| PATCH | `/transaction/{id}` | ✔ | `TransactionPatchRequestDTO` | 200 (edição parcial, isolamento multi-tenant) |
| DELETE | `/transaction/{id}` | ✔ | — | 200 texto / 404 texto |
| GET | `/transaction/generateview/` | ✔ | query `days` (30/90/365) ou `startDate` & `endDate` (ISO, ≤366d) | 200 `MonthlyProjectionResponseDTO` |
| POST | `/recurrence/` | ✔ | `RecurrenceRequestDTO` (`dayOfMonth`, `tag`, `active`, `category`) | 201 `RecurrenceResponseDTO` |
| GET | `/recurrence/` | ✔ | — | 200 lista (ativas e pausadas) |
| GET | `/recurrence/{id}` | ✔ | — | 200 / 404 texto |
| PUT | `/recurrence/{id}` | ✔ | `RecurrenceRequestDTO` | 200 `RecurrenceResponseDTO` (atualiza transações $\ge$ hoje) |
| PATCH | `/recurrence/{id}` | ✔ | `RecurrencePatchRequestDTO` (`active`, campos opcionais) | 200 `RecurrenceResponseDTO` (pausa/reativa e sincroniza futuras) |
| DELETE | `/recurrence/{id}` | ✔ | — | 200 texto (apaga transações geradas em cascata) |
| GET | `/savings/history/` | ✔ | — | 200 `List<MonthlyClosingResponseDTO>` (extrato on-demand) |
| GET | `/savings/summary/` | ✔ | — | 200 `SavingsSummaryResponseDTO` (resumo de patrimônio) |
| GET | `/swagger-ui/**`, `/v3/api-docs/**` | público | — | docs |

### Payloads

- `UserRequestDTO`: `name` (3–50), `email` (@Email), `password` (≥6, maiúscula+minúscula+dígito).
- `TransactionRequestDTO`: `amount` (>0), `description` (≤255), `type` (`INCOME|EXPENSE`),
  `transactionDate` (`yyyy-MM-dd`), `category` (**nome**, opcional), `recurrence` (UUID, opcional).
- `RecurrenceRequestDTO`: `amount`, `description`, `type`, `frequency` (`DAILY|WEEKLY|MONTHLY|YEARLY`),
  `startDate`, `occurrences` (≥1, opcional = infinita), `category` (nome, opcional).
- `RecurrenceResponseDTO` inclui `endDate` calculado e `transactions` geradas.

## Autenticação (stateless, JWT em cookie)

```mermaid
sequenceDiagram
    participant C as Cliente (Angular :4200)
    participant A as AuthController/AuthService
    participant F as JwtAuthenticationFilter
    participant S as SecurityContext
    C->>A: POST /auth/ {email,password}
    A->>A: AuthenticationManager -> CustomUserDetailsService.loadUserByUsername(email)
    A->>A: JwtTokenProvider.generateToken(user) (sub=email, iss=JWT_ISSUER, exp=900s)
    A-->>C: Set-Cookie acessToken (HttpOnly, SameSite=Lax, secure=false, path=/)
    C->>F: qualquer request com cookie
    F->>F: validateToken -> getUsername(sub) -> loadUserByUsername
    F->>S: UsernamePasswordAuthenticationToken(User entity)
    Note over S: AuthService.getAutheticatedUser() faz cast do principal para model.User
```

- Config: `api.security.token.secret` (env `JWT_SECRET`), `api.sercurity.token.issuer` (env `JWT_ISSUER`, typo proposital),
  `api.security.token.acess-token-expiration=900` (s), `api.security.token.refresh-token-expiration=604800` (**não usado** — refresh não implementado).
- CSRF desabilitado; CORS só `http://localhost:4200` com credentials.
- Sem roles/autorização por perfil; só "autenticado ou não".
- Não há logout (cookie expira sozinho).

## Recorrências (`RecurrenceService`)

Ao criar (`@Transactional createRecurrence`):
1. Mapper monta entidade (`lastOccurrence = startDate`, resolve categoria por nome).
2. `setUser`, `advanceNextExecutionDate()`, `save`.
3. `generateTransactions`: itera de `startDate` até `min(startDate + projection-window-months, endDate)`
   no passo da frequência; para cada data **≥ hoje** sem transação existente
   (`findByRecurrence_IdAndTransactionDate`) chama `TransactionService.createTransaction` com `recurrence = id`.
4. `flush` e retorna DTO.

- Janela: `app.recurrence.projection-window-months=12`.
- Datas passadas não geram transação.
- **Não há job agendado** (`@Scheduled`) — `nextExecutionDate`/`lastOccurrence` não avançam depois da criação;
  transações além da janela nunca são geradas hoje.

## Projeção de saldo (`TransactionService.generateProjection`)

- **Modos de janela:**
  - Horizonte móvel (`?days=30|90|365`, padrão `30`, máx. `366`): `days` de `hoje - 5 dias` até `hoje + days`; métricas de período de `hoje` até `hoje + days`.
  - Período personalizado (`?startDate=YYYY-MM-DD&endDate=YYYY-MM-DD`): prevalece sobre `days`; valida par completo, ISO válido, `endDate >= startDate` e intervalo ≤ `366` dias (HTTP 400); `days` e métricas cobrem `[startDate, endDate]`.
- **Saldo mensal (zera na virada de mês):** o `runningBalance` é reiniciado em `0.00` no dia `01` de cada mês (o saldo do mês anterior não é somado ao mês seguinte). Para janelas que começam no meio de um mês (`days` ou `startDate` > dia 1), o saldo de abertura acumula desde o dia `01` daquele mesmo mês até `windowStart - 1`. Simula transações do período mais recorrências ativas (`active == true`, sem duplicar materializadas; exclui futuras de recorrências pausadas).
- Inclui bloco **`summary`** (`ProjectionSummaryDTO`):
  - Saúde do mês corrente (sempre ancorada em **hoje**): `totalMonthlyIncome`, `targetSavingsPercentage` (customizada ou `DEFAULT_SAVINGS_TARGET_PERCENTAGE:30.00`), `targetSavingsAmount`, `projectedEndBalance`, `projectedSavingsPercentage`, `discretionaryPoolRemaining`, `daysRemainingInMonth`, `safeDailyAllowance`, `spentToday`, `remainingToday`, `healthStatus` (`HEALTHY | WARNING | CRITICAL`).
  - Métricas do período analisado: `periodStartDate`, `periodEndDate`, `isCustomPeriod`, `todayBalance`, `periodInflow`, `periodOutflow`, `minBalance`, `minBalanceDate`, `categories` (`[{name,total,pct}]`), `upcoming` (`EXPENSE` com `date > today` e `daysUntil`).
