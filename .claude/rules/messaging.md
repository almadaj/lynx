# Messaging Rules — Lynx Backend

## 1. General principles

- The application uses RabbitMQ for asynchronous messaging.
- Preserve the existing messaging architecture and conventions.
- Before implementing a new event, inspect existing producers, consumers, handlers, and event definitions.
- Avoid introducing unnecessary queues, exchanges, routing keys, or abstractions.
- Do not replace asynchronous processing with synchronous calls without understanding the impact.
- Do not introduce a new messaging technology without explicit approval.

## 2. Existing organization

Messaging-related functionality is primarily organized under:

`com.schoolar.lynx.notification`

Relevant packages:

- `messaging/producer`: publishes messages.
- `messaging/consumer`: receives messages from RabbitMQ.
- `event`: event definitions.
- `listener`: application event listeners.
- `application/handler`: processes application events.
- `application/service`: notification application services.
- `repository`: notification persistence.

Preserve this organization unless a justified change is necessary.

## 3. RabbitMQ conventions

- The existing queue includes `lynx.study.queue`.
- Inspect the current RabbitMQ configuration before changing queue or exchange definitions.
- Reuse existing exchanges, queues, routing keys, and message conventions when appropriate.
- Do not rename or remove existing messaging infrastructure without evaluating its impact.
- Keep message payloads explicit and serializable.
- Avoid publishing unnecessary sensitive information in messages.

## 4. Producers

- Producers are responsible for publishing messages, not implementing consumer business logic.
- Follow the existing publishing conventions.
- Use the existing configured messaging components.
- Do not create new RabbitMQ connections or templates unnecessarily.
- Handle publishing failures according to the existing application strategy.
- Consider transaction boundaries when publishing messages related to database changes.

## 5. Consumers

- Consumers should delegate business processing to appropriate handlers or services.
- Avoid placing complex business rules directly inside consumer classes.
- Handle malformed or unexpected messages safely.
- Preserve existing acknowledgment, retry, and error-handling behavior.
- Avoid infinite retry loops.
- Do not silently discard messages without an established policy.
- Consider duplicate message delivery and idempotency when processing events.

## 6. Event definitions and payloads

- Follow existing event naming and payload conventions.
- Keep event payloads focused on the information required by consumers.
- Avoid coupling events to JPA entities.
- Prefer explicit event DTOs or payload classes.
- Preserve compatibility when modifying events that may already be published or consumed.
- Evaluate the impact of changing event names, fields, or serialization formats.

## 7. Notification module

- Keep notification-specific processing inside the notification module.
- Preserve existing notification persistence and delivery behavior.
- Distinguish between event reception, event handling, notification creation, and notification delivery.
- Avoid duplicating notification logic across consumers and services.
- Do not send notifications directly from unrelated controllers.
- Reuse existing notification services and handlers when appropriate.

## 8. Reliability and consistency

- Consider that messages may be delivered more than once.
- Avoid assuming that message processing happens exactly once.
- Make handlers idempotent when duplicate processing could cause inconsistent results.
- Consider what happens when database persistence succeeds but message publication fails.
- Preserve existing transaction behavior.
- Do not introduce the Outbox Pattern, change delivery guarantees, or redesign messaging infrastructure unless explicitly requested.

## 9. Before modifying messaging

1. Inspect the producer and consumer involved.
2. Inspect the event definition and payload.
3. Identify the queue, exchange, and routing key.
4. Inspect the handler and related services.
5. Understand persistence and transaction boundaries.
6. Evaluate compatibility with existing consumers.
7. Add tests for relevant processing behavior.

Never change existing event contracts or RabbitMQ infrastructure without evaluating their impact on the rest of the application.