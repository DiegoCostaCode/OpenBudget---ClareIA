# Armadilhas, Bugs & Débito Técnico — OpenBudget

Mantenha esta lista fiel ao estado atual do código: ao corrigir um item, **remova-o daqui**; ao introduzir uma limitação consciente, **registre-a aqui**.

## 🔴 Segurança / Integração

| # | Onde | Problema / Limitação | Ação futura |
|---|---|---|---|
| S1 | `SecurityConfig.corsConfiguration` | Não define `setExposedHeaders(List.of("Retry-After", "X-Rate-Limit-Remaining"))`. Em requisições cross-origin (Vercel/localhost → Render), o browser bloqueia o Angular de ler o header `Retry-After` em respostas `429`. | Adicionar `setExposedHeaders` no `SecurityConfig` quando o front precisar ler o header nativamente (hoje o front pode usar fallback da `message`). |
| S2 | `RateLimitService` (Bucket4j + Caffeine) | Buckets ficam apenas em memória da JVM (instância única). Se o backend escalar horizontalmente (>1 réplica), cada instância terá seu próprio contador. | Migrar para backend distribuído (Redis / PostgreSQL) se houver múltiplas réplicas. |

## 🟠 Bugs funcionais / Limitações conhecidas

| # | Onde | Problema |
|---|---|---|
| B3 | `Transaction.type` sem `@Enumerated(EnumType.STRING)` | Gravado como `SMALLINT` ORDINAL (inconsistente com `recurrences.type` que é `VARCHAR`). Mudar exige migration de conversão de dados existentes. |
| B7 | `RecurrenceService.createRecurrence` | Lista `recurrence.getTransactions()` em memória não recebe as transações recém-geradas → resposta do POST pode vir com `transactions: []`. |
| B8 | `CategoryService.findByUser` | Lança `RuntimeException("Category not found")` em vez de `EntityNotFoundException` (retorna `400` em vez de `404`). |
| B10 | Recorrência | Sem job `@Scheduled`; `nextExecutionDate` calculado mas não avançado automaticamente após a criação. |

## 🟡 Débito técnico / estilo

- `show-sql=true` em `application.properties` não é propriedade válida do Spring Boot (correto: `spring.jpa.show-sql=true`).
- `api.security.token.refresh-token-expiration` configurado mas refresh token não está implementado.
- `LoginResponseDTO` não é usado (token vai no cookie `acessToken`).
- Mappers de `finance` dependem de `CategoryService` (lookup em banco dentro do mapper) — mantenha o padrão por consistência ou refatore tudo junto.
- Brevo sem domínio próprio: atualmente usando remetente único verificado (`Freemail`), sujeito a cair em Spam por políticas DMARC de Gmail/Yahoo/Microsoft até autenticar domínio próprio no DNS.

## ⚠️ Armadilhas ao editar

- **Dependência circular de beans**: grafo atual
  `RecurrenceService → TransactionService → CategoryService → AuthService → LoginAttemptService` e
  `RecurrenceMapper → TransactionMapper → CategoryService`.
  **Nunca** faça `TransactionService`/`CategoryService`/`AuthService` depender de `RecurrenceService`/`RecurrenceMapper`
  (Spring Boot proíbe ciclos por padrão → app não sobe).
- **Flyway + `ddl-auto=validate`**: qualquer alteração em `@Entity`/`@Column` sem migration `V<N>__*.sql` correspondente impede a aplicação de subir.
- **`FilterRegistrationBean` no `SecurityConfig`**: `RateLimitFilter` e `EmailVerificationFilter` são `@Component` `OncePerRequestFilter`. Os beans `rateLimitFilterRegistration` e `emailVerificationFilterRegistration` com `setEnabled(false)` são obrigatórios para o Spring Boot não registrá-los duas vezes (no container servlet + no `SecurityFilterChain`).
- **`@Transactional(noRollbackFor = ...)`** em `PasswordResetService.verifyResetCode` (`InvalidResetCodeException`) e `EmailVerificationService.verifyEmail` (`InvalidVerificationCodeException`): não remova — é o que garante que o incremento de `failedAttempts` seja persistido no banco mesmo quando a exceção de código inválido é lançada.
- **`@AllArgsConstructor` + campo `@Value`**: o campo entra no construtor e quebra a injeção. Use `@RequiredArgsConstructor`.
- **Typos legados são contrato**: cookie `acessToken`, chave `api.sercurity.token.issuer`, `acess-token-expiration`, `getAutheticatedUser()`, colunas `last_occurence`, `ocurrences`, `e_mail`.
- **Barra final nas rotas**: siga `@PostMapping("/")`; ao liberar rota em `SecurityConfig`, considere ambos os paths ou a convenção com `/`.
- **Switch exaustivo de `TransactionFrequency`** em `Recurrence.getEndDate`, `Recurrence.advanceNextExecutionDate`, `RecurrenceService.generateTransactions` — novo valor exige atualizar os três.
- `AuthService.getAutheticatedUser()` lança `BadCredentialsException` se chamado fora de request autenticado.
