# Architecture: Molazem, Chaparkhane and Ajan

## Purpose
The three modules are introduced together as one integrated foundation. Their feature
implementations are then developed and verified one module at a time.

## Responsibilities
- **Molazem** owns automation definitions, trigger matching and conversion of normalized
  incoming events into dispatch requests.
- **Chaparkhane** owns the dispatch queue, persistence, scheduling, retry policy and
  execution. It uses the app's internal IntegrationClient and must not know provider APIs.
- **Ajan** is a read-only monitoring and operation-history module. It observes lifecycle
  events and does not mutate automations or dispatch jobs.
- **Koja Bere** remains the boundary for external service connections and normalized events.

## Shared flow
1. Koja Bere exposes a normalized incoming event.
2. Molazem evaluates matching automation definitions and creates DispatchRequest values.
3. Chaparkhane accepts and executes those requests through the internal integration API.
4. Chaparkhane publishes DispatchEvent lifecycle records.
5. Ajan reads those records for monitoring and history.

The modules communicate through the shared core orchestration API. Feature modules must
not depend directly on one another.

## Initial contract boundaries
- AutomationDefinition, AutomationTrigger and AutomationAction describe an automation.
- DispatchRequest is the hand-off from Molazem to Chaparkhane.
- DispatchEvent and OperationEventSource / OperationEventSink define the shared
  execution lifecycle stream consumed by Ajan.
- Feature-specific interfaces live in their own modules: AutomationRepository and
  AutomationEngine, DispatchScheduler, and OperationMonitor.

## Explicit non-goals of this foundation
This commit does not claim that automation execution, durable scheduling, retry handling,
or monitoring UI is implemented. Those are developed and tested in their owning modules.
It does not replace the existing RSLAPP core, update system, navigation, integration
providers or the Koja Bere module.
