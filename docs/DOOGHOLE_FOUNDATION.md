# Dooghole foundation

Dooghole is an independent feature submodule owned by Molazem.

- Providers/connections deliver events to Molazem; Dooghole matching never keys on provider identity.
- Each command is independent and has exactly one input type (TEXT or BUTTON).
- A normalized input may match zero, one, or many enabled commands.
- This foundation deliberately stops at command storage contracts and deterministic matching. Command actions, advanced conditions, visual editing, and provider adapters are later work.
- Chaparkhane remains responsible for executing operations; Ajan remains responsible for execution monitoring.
