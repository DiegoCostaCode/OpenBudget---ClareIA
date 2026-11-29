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
| PUT | `/transaction/{id}` | ✔ | `TransactionRequestDTO` | 200 |
| DELETE | `/transaction/{id}` | ✔ | — | 200 texto / 404 texto |
| GET | `/transaction/generateview/` | ✔ | — | 200 `MonthlyProjectionResponseDTO` |
| POST | `/recurrence/` | ✔ | `RecurrenceRequestDTO` | 201 `RecurrenceResponseDTO` |
| GET | `/recurrence/` | ✔ | — | 200 lista |
| GET | `/recurrence/{id}` | ✔ | — | 200 / 404 texto |
| PUT | `/recurrence/{id}` | ✔ | `RecurrenceRequestDTO` | 200 `RecurrenceResponseDTO` (atualiza transações $\ge$ hoje) |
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

- Janela: do **1º dia do mês de criação do usuário** até `+12 meses`.
- Busca transações do período, agrupa por data, percorre dia a dia acumulando
  (`EXPENSE` subtrai, `INCOME` soma) e devolve `List<DailyBalanceResponseDTO{date, balance, transactions}>`.
- **O saldo é zerado no início de cada mês** (`runningBalance.subtract(runningBalance)`) → `balance` é o
  acumulado *do mês*, não saldo global. O saldo inicial de `getUserCurrentBalance` é descartado no 1º dia.
- Inclui bloco **`summary`** (`ProjectionSummaryDTO`):
  - `totalMonthlyIncome`, `targetSavingsPercentage` (customizada ou fallback da env `DEFAULT_SAVINGS_TARGET_PERCENTAGE:30.00`), `targetSavingsAmount`
  - `projectedEndBalance`, `projectedSavingsPercentage`, `discretionaryPoolRemaining`
  - `daysRemainingInMonth`, `safeDailyAllowance`, `spentToday`, `remainingToday`
  - `healthStatus`: `HEALTHY | WARNING | CRITICAL`
