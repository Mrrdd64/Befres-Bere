# Orchestration modules

The application composes three independent feature modules through `:core:orchestration-api`:

```text
IntegrationRuntime / کجا بره؟
          |
          | normalized IntegrationEvent
          v
       مُلازِم
          |
          | DispatchRequest
          v
     چاپارخانه
          |
          | DispatchEvent
          v
        آژان
```

## Module responsibilities

### مُلازِم (Molazem)
- Stores automation definitions locally.
- Matches normalized provider ID, event type and optional JSON equality filters.
- Expands `{{event.id}}`, `{{event.provider}}`, `{{event.type}}` and `{{event.payload}}` in action body templates.
- Generates deterministic dispatch IDs from event, automation and action IDs so replayed inbox events do not enqueue duplicate requests.
- Supports create, edit, enable/disable and delete from the Persian UI.

The filter is a JSON object whose top-level values must equal the corresponding payload values. Use `{}` to match every event of the selected provider and event type.

Example Telegram trigger:
- Provider ID: `telegram.bot`
- Event type: `telegram.bot.message`
- Filter: `{"chat":{"id":123456}}`

For Bale, use provider ID `bale.bot` and event type `bale.bot.message`.

### زمان‌بندی مُلازِم

تعریف‌های مُلازِم دو نوع دارند:
- `EVENT` (غلام حلقه‌به‌گوش): با رویداد ورودی از IntegrationRuntime فعال می‌شود.
- `SCHEDULED` (کفتر کاکول‌به‌سر): با برنامه ساعتی، روزانه، هفتگی یا ماهانه اجرا می‌شود.

زمان‌بندی در ساعت محلی دستگاه محاسبه می‌شود. برای هر اجرای زمان‌بندی‌شده، یک رویداد داخلی `internal.schedule` ساخته می‌شود و همان موتور ارزیابی موجود، اقدام‌ها را به صف چاپارخانه می‌فرستد. شناسه رویداد از شناسه مُلازِم و زمان وقوع ساخته می‌شود تا اجرای تکراری همان نوبت، درخواست تکراری نسازد.

زمان‌بندی با OneTimeWorkRequest در WorkManager نگهداری می‌شود و پس از هر نوبت، نوبت بعدی ثبت می‌شود. این سازوکار **اجرای دقیق در دقیقه یا ثانیه را تضمین نمی‌کند**؛ Doze، بهینه‌سازی باتری، خاموش بودن دستگاه و محدودیت‌های سیستم‌عامل ممکن است اجرا را عقب بیندازند. برای زمان‌بندی دقیق‌تر در اندروید باید مجوز و محدودیت‌های AlarmManager / exact alarms جداگانه بررسی شوند.

### چاپارخانه (Chaparkhane)
- Persists dispatch requests before execution.
- Executes through the app-provided `DispatchExecutor`, which adapts the internal Integration API; this module does not know external provider protocols.
- Supports cancellation, bounded exponential retry (up to five attempts) and recovery of queued work after process recreation.
- Uses a unique WorkManager chain with a connected-network constraint.

A request remains in the persistent queue while execution is in progress. It is removed only after success or after the retry limit is exhausted. This prevents a process interruption from silently discarding an in-flight request.

### آژان (Ajan)
- Maintains an append-only local history, bounded to the latest 1,000 events.
- Displays queue and execution states as a read-only timeline.
- Stores status metadata, not full provider response bodies.

## Background execution limits

Android WorkManager is best-effort scheduling. Periodic work has a minimum 15-minute interval and Android may defer execution because of Doze, battery optimization, network availability or system load. Foreground event delivery can be handled immediately while the app process is active; background polling and processing are not a real-time guarantee.

## Persistence

- Automation definitions: app-private SharedPreferences under `molazem_automations`.
- Dispatch queue: app-private SharedPreferences under `chaparkhane_queue`.
- Operation history: app-private SharedPreferences under `ajan_history`.

Feature modules depend on shared contracts only. The application composition root wires the modules and the Integration API.
