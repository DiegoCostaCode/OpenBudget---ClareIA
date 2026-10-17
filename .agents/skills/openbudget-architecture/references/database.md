# Banco de Dados — OpenBudget

**SGBD**: PostgreSQL (driver `org.postgresql:postgresql`).
**Schema**: gerado pelo Hibernate (`spring.jpa.hibernate.ddl-auto=update`). Não há migrations —
as **entidades JPA são a fonte da verdade**. `update` só adiciona colunas/tabelas; nunca remove,
renomeia nem altera tipo. Renomear campo/coluna = coluna nova + coluna antiga órfã (e possivelmente `NOT NULL` quebrando inserts).

Modelagem original (possivelmente desatualizada): `doc/openbudget_db_design.dmd`
(Oracle SQL Developer Data Modeler) e `doc/Relational.pdf`.

## Conexão (`application.properties`)

| Propriedade | Origem |
|---|---|
| `spring.datasource.url` | env `dbUrl` |
| `spring.datasource.username` | env `dbUser` |
| `spring.datasource.password` | env `dbPassword` |

## Colunas comuns (`model/base/BaseEntity`, `@MappedSuperclass`)

| Coluna | Tipo Java | Regra |
|---|---|---|
| `id` | `UUID` | PK, `GenerationType.UUID` |
| `created_at` | `LocalDateTime` | `@CreationTimestamp`, not null, não atualizável |
| `updated_at` | `LocalDateTime` | `@UpdateTimestamp`, not null |

## Diagrama ER

```mermaid
erDiagram
    users ||--o{ category : "possui"
    users ||--o{ transactions : "possui"
    users ||--o{ recurrences : "possui"
    category |o--o{ transactions : "classifica"
    category |o--o{ recurrences : "classifica"
    recurrences |o--o{ transactions : "gera (cascade ALL, orphanRemoval)"

    users {
        uuid id PK
        varchar name
        varchar e_mail UK
        varchar password "BCrypt"
    }
    category {
        uuid id PK
        varchar name UK "unique GLOBAL"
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
        uuid user_id FK
        uuid category_id FK "nullable"
    }
```

## Tabelas

### `users` — `model/User.java` (implementa `UserDetails`)
| Coluna | Java | Restrições |
|---|---|---|
| `name` | `String name` | not null |
| `e_mail` | `String email` | not null, **unique** (login) |
| `password` | `String password` | not null, hash BCrypt |

`getAuthorities()` → lista vazia (sem roles). `getUsername()` retorna `""` (ver known-issues).

### `category` — `model/Category.java` (tabela no singular!)
| Coluna | Java | Restrições |
|---|---|---|
| `name` | `String name` | not null, **unique global** |
| `user_id` | `User user` | FK, not null, LAZY |

### `transactions` — `model/Transaction.java`
| Coluna | Java | Restrições |
|---|---|---|
| `amount` | `BigDecimal` | not null, sempre positivo (sinal vem de `type`) |
| `description` | `String` | not null |
| `type` | `TransactionType` | not null, **sem `@Enumerated` → ORDINAL** |
| `transaction_date` | `LocalDate` | not null |
| `user_id` | `User` | FK not null |
| `category_id` | `Category` | FK opcional |
| `recurrence_id` | `Recurrence` | FK opcional (preenchida quando gerada por recorrência) |

### `recurrences` — `model/Recurrence.java`
| Coluna | Java | Restrições |
|---|---|---|
| `amount` | `BigDecimal` | not null |
| `description` | `String` | not null |
| `type` | `TransactionType` | not null, STRING |
| `frequency` | `TransactionFrequency` | STRING |
| `start_date` | `LocalDate startDate` | not null |
| `last_occurence` | `LocalDate lastOccurrence` | not null (inicia = startDate) |
| `ocurrences` | `Long occurrences` | null = sem fim |
| `next_occurrence` | `LocalDate nextExecutionDate` | calculado por `advanceNextExecutionDate()` |
| `user_id` / `category_id` | FK | user obrigatório, category opcional |

Relação `@OneToMany(mappedBy="recurrence", cascade=ALL, orphanRemoval=true) List<Transaction> transactions`
→ **deletar recorrência deleta todas as transações geradas**.

Métodos de domínio:
- `@Transient getEndDate()` — `startDate + (occurrences-1) * frequency`; `null` se `occurrences` nulo.
- `advanceNextExecutionDate()` — `lastOccurrence + 1 * frequency`.

## Enums (`model/enums/`)

| Enum | Valores | Obs. |
|---|---|---|
| `TransactionType` | `INCOME`, `EXPENSE` | campo `value` minúsculo não usado |
| `TransactionFrequency` | `DAILY`, `WEEKLY`, `MONTHLY`, `YEARLY` | idem; `switch` exaustivo em vários lugares — novo valor exige atualizar todos |

> Adicionar valor novo em `TransactionType`: só no **final** (coluna `transactions.type` é ordinal).

## Repositórios (derived queries)

| Repository | Métodos |
|---|---|
| `UserRepository` | `findByEmail` |
| `CategoryRepository` | `findByUser_Id`, `findByNameAndUser_Id` |
| `TransactionRepository` | `findByUser_Id`, `findByIdAndUser_Id`, `findByUser_IdAndTransactionDateBetweenOrderByTransactionDateAsc`, `findByRecurrence_IdAndTransactionDate`, `id(UUID)` (lixo) |
| `RecurrencesRepository` | `findByIdAndUser_Id`, `findAllByUser_Id` |

Convenção: navegação de FK com `_` (`User_Id`) para não ambiguar.
