# Banco de Dados — OpenBudget

**SGBD**: PostgreSQL (driver `org.postgresql:postgresql`; produção no Supabase).
**Migrations**: **Flyway** habilitado (`spring.flyway.enabled=true`, `baseline-on-migrate=true`, `create-schemas=true`) gerenciando os schemas `public`, `app_auth` e `finance`.
**Validação JPA**: `spring.jpa.hibernate.ddl-auto=validate` — toda alteração de schema **deve** ter uma migration `V<N>__<descricao>.sql` em `src/main/resources/db/migration/` antes de alterar entidades.

> **Lição de infra:** o schema de autenticação chama-se **`app_auth`** (e não `auth`) para evitar conflito com o schema reservado `auth` do Supabase.

## Histórico de Migrations (`src/main/resources/db/migration/`)

| Versão | Arquivo | Resumo |
|---|---|---|
| `V1` | `V1__create_auth_schema.sql` | Cria schema `app_auth` e tabela `app_auth.users` |
| `V2` | `V2__create_finance_schema.sql` | Cria schema `finance` e tabelas `category`, `recurrences`, `transactions`, `monthly_closings` |
| `V3` | `V3__add_savings_target_to_users.sql` | Adiciona `savings_target_percentage` em `app_auth.users` |
| `V4` | `V4__obsidian_clarity_backend_evolution.sql` | Adiciona `active`, `tag`, `day_of_month` em `finance.recurrences` e garante categoria default `'Outros'` |
| `V5` | `V5__add_password_reset_and_login_cooldown.sql` | Adiciona `failed_login_attempts` e `lockout_until` em `app_auth.users`; cria `app_auth.password_reset_tokens` e `app_auth.password_history` (com backfill das senhas existentes) |
| `V6` | `V6__add_email_verification.sql` | Adiciona `email_verified` (`DEFAULT FALSE`) e `email_verified_at` em `app_auth.users`; cria `app_auth.email_verification_tokens` |
| `V7` | `V7__add_refresh_tokens.sql` | Cria `app_auth.refresh_tokens` (tokens opacos SHA-256 com `family_id`, `remember_me`, rotação, detecção de reuso e revogação) |

## Conexão (`application.properties`)

| Propriedade | Origem |
|---|---|
| `spring.datasource.url` | env `dbUrl` |
| `spring.datasource.username` | env `dbUser` |
| `spring.datasource.password` | env `dbPassword` |

## Colunas comuns (`common/model/BaseEntity`, `@MappedSuperclass`)

| Coluna | Tipo Java | Regra |
|---|---|---|
| `id` | `UUID` | PK, `GenerationType.UUID` |
| `created_at` | `LocalDateTime` | `@CreationTimestamp`, not null, não atualizável |
| `updated_at` | `LocalDateTime` | `@UpdateTimestamp`, not null |

## Diagrama ER

```mermaid
erDiagram
    users ||--o{ password_reset_tokens : "solicita (ON DELETE CASCADE)"
    users ||--o{ password_history : "mantem historico (ON DELETE CASCADE)"
    users ||--o{ category : "possui"
    users ||--o{ transactions : "possui"
    users ||--o{ recurrences : "possui"
    users ||--o{ monthly_closings : "fecha mes"
    category |o--o{ transactions : "classifica"
    category |o--o{ recurrences : "classifica"
    recurrences |o--o{ transactions : "gera (cascade ALL, orphanRemoval)"

    users {
        uuid id PK
        varchar name
        varchar e_mail UK
        varchar password "BCrypt"
        numeric savings_target_percentage "nullable"
        int failed_login_attempts "default 0"
        timestamp lockout_until "nullable"
    }
    password_reset_tokens {
        uuid id PK
        uuid user_id FK
        varchar code_hash "BCrypt OTP 6 digitos"
        timestamp code_expires_at
        int failed_attempts "default 0"
        timestamp verified_at "nullable"
        varchar reset_token_hash "SHA-256 hex (64 chars)"
        timestamp reset_token_expires_at "nullable"
        timestamp used_at "nullable"
        boolean invalidated "default false"
    }
    password_history {
        uuid id PK
        uuid user_id FK
        varchar password_hash "BCrypt"
    }
    category {
        uuid id PK
        varchar name "unique por (name, user_id)"
        uuid user_id FK
    }
    transactions {
        uuid id PK
        numeric amount
        varchar description
        smallint type "ORDINAL 0=INCOME 1=EXPENSE"
        date transaction_date
        uuid user_id FK
        uuid category_id FK "nullable"
        uuid recurrence_id FK "nullable"
    }
    recurrences {
        uuid id PK
        numeric amount
        varchar description
        varchar type "STRING"
        varchar frequency "STRING"
        date start_date
        date last_occurence
        bigint ocurrences "nullable = infinita"
        date next_occurrence
        boolean active "default true"
        varchar tag "default Recorrente"
        int day_of_month
        uuid user_id FK
        uuid category_id FK "nullable"
    }
    monthly_closings {
        uuid id PK
        uuid user_id FK
        int closing_year
        int closing_month
        numeric total_income
        numeric total_expense
        numeric monthly_net_savings
        numeric accumulated_savings
    }
```

## Tabelas

### Schema `app_auth`

#### `app_auth.users` — `auth/model/User.java` (implementa `UserDetails`)
| Coluna | Java | Restrições |
|---|---|---|
| `name` | `String name` | not null |
| `e_mail` | `String email` | not null, **unique** (`uk_users_email`) |
| `password` | `String password` | not null, hash BCrypt |
| `savings_target_percentage` | `BigDecimal savingsTargetPercentage` | `NUMERIC(5,2)`, nullable (fallback `30.00`) |
| `failed_login_attempts` | `int failedLoginAttempts` | not null, default `0` |
| `lockout_until` | `LocalDateTime lockoutUntil` | nullable; preenchido após `max-failed-attempts` erros |
| `email_verified` | `boolean emailVerified` | not null, default `false` |
| `email_verified_at` | `LocalDateTime emailVerifiedAt` | nullable; preenchido ao confirmar OTP de e-mail |

#### `app_auth.password_reset_tokens` — `auth/model/PasswordResetToken.java`
| Coluna | Java | Restrições |
|---|---|---|
| `user_id` | `User user` | FK → `app_auth.users(id)` (`ON DELETE CASCADE`) |
| `code_hash` | `String codeHash` | not null, BCrypt do código OTP de 6 dígitos |
| `code_expires_at` | `LocalDateTime codeExpiresAt` | not null (padrão `+15 min`) |
| `failed_attempts` | `int failedAttempts` | not null, default `0` (invalida ao atingir `5`) |
| `verified_at` | `LocalDateTime verifiedAt` | nullable; preenchido ao verificar OTP |
| `reset_token_hash` | `String resetTokenHash` | `VARCHAR(64)`, SHA-256 hex do token forte retornado na etapa 2 |
| `reset_token_expires_at` | `LocalDateTime resetTokenExpiresAt` | nullable (padrão `+10 min` após verificação) |
| `used_at` | `LocalDateTime usedAt` | nullable; preenchido ao concluir troca de senha |
| `invalidated` | `boolean invalidated` | not null, default `false` |

Índices: `idx_password_reset_tokens_user_created (user_id, created_at DESC)` e `idx_password_reset_tokens_reset_token_hash (reset_token_hash)`.

#### `app_auth.password_history` — `auth/model/PasswordHistory.java`
| Coluna | Java | Restrições |
|---|---|---|
| `user_id` | `User user` | FK → `app_auth.users(id)` (`ON DELETE CASCADE`) |
| `password_hash` | `String passwordHash` | not null, hash BCrypt de cada senha já utilizada |

Índice: `idx_password_history_user_created (user_id, created_at DESC)`. Populado no signup (`UserService.createUser`), no reset (`PasswordResetService.resetPassword`) e via backfill na `V5`.

#### `app_auth.email_verification_tokens` — `auth/model/EmailVerificationToken.java`
| Coluna | Java | Restrições |
|---|---|---|
| `user_id` | `User user` | FK → `app_auth.users(id)` (`ON DELETE CASCADE`) |
| `code_hash` | `String codeHash` | not null, BCrypt do código OTP de 6 dígitos |
| `code_expires_at` | `LocalDateTime codeExpiresAt` | not null (padrão `+15 min`) |
| `failed_attempts` | `int failedAttempts` | not null, default `0` (invalida ao atingir `5`) |
| `verified_at` | `LocalDateTime verifiedAt` | nullable; preenchido ao verificar e-mail |
| `invalidated` | `boolean invalidated` | not null, default `false` |

Índice: `idx_email_verification_tokens_user_created (user_id, created_at DESC)`.

#### `app_auth.refresh_tokens` — `auth/model/RefreshToken.java`
| Coluna | Java | Restrições |
|---|---|---|
| `user_id` | `User user` | FK → `app_auth.users(id)` (`ON DELETE CASCADE`) |
| `token_hash` | `String tokenHash` | `VARCHAR(64)`, not null, **unique** (`uk_refresh_tokens_token_hash`), SHA-256 hex |
| `family_id` | `UUID familyId` | not null; agrupa cadeia de rotação de uma sessão para detecção de reuso |
| `remember_me` | `boolean rememberMe` | not null, default `false`; preservado durante a rotação |
| `expires_at` | `LocalDateTime expiresAt` | not null (`+12h` padrão ou `+14d` com `rememberMe=true`) |
| `revoked_at` | `LocalDateTime revokedAt` | nullable; preenchido em rotação, logout, reuso ou reset de senha |
| `replaced_by_hash` | `String replacedByHash` | `VARCHAR(64)`, nullable; hash do próximo token na rotação |

Índices: `idx_refresh_tokens_user_id (user_id)` e `idx_refresh_tokens_family_id (family_id)`.

### Schema `finance`

#### `finance.category` — `finance/model/Category.java` (tabela no singular)
| Coluna | Java | Restrições |
|---|---|---|
| `name` | `String name` | not null, **unique por usuário** (`uk_category_name_user`) |
| `user_id` | `User user` | FK → `app_auth.users(id)`, not null, LAZY |

#### `finance.transactions` — `finance/model/Transaction.java`
| Coluna | Java | Restrições |
|---|---|---|
| `amount` | `BigDecimal` | not null, sempre positivo (sinal vem de `type`) |
| `description` | `String` | not null |
| `type` | `TransactionType` | not null, **sem `@Enumerated` → ORDINAL (`SMALLINT`)** |
| `transaction_date` | `LocalDate` | not null |
| `user_id` | `User` | FK not null |
| `category_id` | `Category` | FK opcional (default `"Outros"` na aplicação) |
| `recurrence_id` | `Recurrence` | FK opcional (preenchida quando gerada por recorrência) |

#### `finance.recurrences` — `finance/model/Recurrence.java`
| Coluna | Java | Restrições |
|---|---|---|
| `amount`, `description` | `BigDecimal`, `String` | not null |
| `type` | `TransactionType` | not null, `STRING` |
| `frequency` | `TransactionFrequency` | `STRING` |
| `start_date`, `last_occurence` | `LocalDate` | not null |
| `ocurrences` | `Long` | nullable = infinita |
| `next_occurrence` | `LocalDate` | calculado por `advanceNextExecutionDate()` |
| `active` | `boolean` | not null, default `true` (suporte a pausa/reativação) |
| `tag` | `String` | not null, default `'Recorrente'` |
| `day_of_month` | `Integer` | not null |
| `user_id` / `category_id` | FK | user obrigatório, category opcional |

Relação `@OneToMany(mappedBy="recurrence", cascade=ALL, orphanRemoval=true) List<Transaction> transactions`
→ **deletar recorrência deleta todas as transações geradas**.

#### `finance.monthly_closings` — `finance/model/MonthlyClosing.java`
Armazena fechamentos mensais materializados por usuário (`uk_monthly_closing_user_year_month` em `(user_id, closing_year, closing_month)`), com `total_income`, `total_expense`, `monthly_net_savings` e `accumulated_savings`.

## Enums (`finance/model/enums/` e `common/mail/`)

| Enum | Valores | Obs. |
|---|---|---|
| `TransactionType` | `INCOME`, `EXPENSE` | **só adicione novos valores no final** (`transactions.type` é ORDINAL) |
| `TransactionFrequency` | `DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY` | `switch` exaustivo em vários lugares |
| `FinancialHealthStatus` | `HEALTHY`, `WARNING`, `CRITICAL` | usado no `ProjectionSummaryDTO` |
| `EmailTemplate` | `PASSWORD_RESET("password-reset")`, `EMAIL_VERIFICATION("email-verification")` | mapeia chave de domínio → `app.mail.templates.<key>` |

## Repositórios (derived queries)

| Repository | Principais métodos |
|---|---|
| `UserRepository` | `findByEmail` |
| `PasswordResetTokenRepository` | `findTopByUser_IdOrderByCreatedAtDesc`, `findTopByUser_IdAndInvalidatedFalseAndUsedAtIsNullAndVerifiedAtIsNullOrderByCreatedAtDesc`, `findByResetTokenHash`, `invalidateActiveTokensByUserId` |
| `PasswordHistoryRepository` | `findAllByUser_IdOrderByCreatedAtDesc` |
| `EmailVerificationTokenRepository` | `findTopByUser_IdOrderByCreatedAtDesc`, `findTopByUser_IdAndInvalidatedFalseAndVerifiedAtIsNullOrderByCreatedAtDesc`, `invalidateActiveTokensByUserId` |
| `RefreshTokenRepository` | `findByTokenHash`, `revokeActiveByFamilyId`, `revokeActiveByUserId` |
| `CategoryRepository` | `findByUser_Id`, `findByNameAndUser_Id` |
| `TransactionRepository` | `findByUser_Id`, `findByIdAndUser_Id`, `findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc`, `findByRecurrence_IdAndTransactionDate` |
| `RecurrencesRepository` | `findByIdAndUser_Id`, `findAllByUser_Id` |
| `MonthlyClosingRepository` | queries por `user_id` / ano / mês para fechamento sob demanda |

Convenção: navegação de FK com `_` (`User_Id`) para não ambiguar.
