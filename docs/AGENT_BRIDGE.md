# Habital Offline AI Agent Bridge (`habital_agent_v1`)

Habital has zero built-in AI and zero `INTERNET` permission. You can still use any external AI tool through a safe copy-and-paste loop.

1. Open **Settings -> AI Agent Bridge (Offline)**.
2. Tap **Copy Snapshot** and paste it into your external AI tool.
3. Ask the tool to reply with a `habital_agent_v1` JSON command batch.
4. Paste that JSON into **Import Actions**, tap **Validate & Preview**, check every line, and tap **Confirm & Apply**.

Nothing changes in Habital until you confirm the preview.

## Envelope Format

```json
{
  "format": "habital_agent_v1",
  "schemaVersion": 1,
  "actions": [
    {
      "type": "CREATE_HABIT",
      "title": "Evening stretch",
      "description": "Ten minutes before bed.",
      "category": "HEALTH",
      "habitKind": "BOOLEAN",
      "scheduleType": "DAILY"
    },
    {
      "type": "CREATE_TASK",
      "title": "Buy running shoes",
      "notes": "Check local store.",
      "dueDate": "2027-01-05"
    }
  ]
}
```

## Limits and Safety Rules

- `format` must be `"habital_agent_v1"`.
- `schemaVersion` must be `1`.
- `actions` must contain between `1` and `25` items.
- All titles must be non-blank and at most `80` characters.
- Invalid JSON, unknown action types, invalid enums, or malformed dates reject the whole batch before touching local data.

## Supported Actions

| `type` | Required fields | Optional fields |
| --- | --- | --- |
| `CREATE_HABIT` | `title` | `description`, `category`, `habitKind`, `scheduleType`, `intervalDays` (`1..365` for `EVERY_N_DAYS`), `quotaTarget` (`1..31` for quotas), `targetValue` (`> 0` for `NUMERIC`), `unitLabel` |
| `CREATE_TASK` | `title` | `notes`, `linkedHabitId` (casts Boss Seal when overdue), `dueDate` (`YYYY-MM-DD`) |
| `ADD_SUBTASK` | `taskId`, `title` | — |
| `COMPLETE_TASK` | `taskId` | — |

## Valid Enum Values

- `category`: `GENERAL`, `HEALTH`, `STUDY`, `EXERCISE`, `MINDFULNESS`, `FINANCE`, `CREATIVE`
- `habitKind`: `BOOLEAN`, `NUMERIC`, `BAD_HABIT`
- `scheduleType`: `DAILY`, `EVERY_N_DAYS`, `MONTHLY_DAY`, `WEEKLY_QUOTA`, `MONTHLY_QUOTA`
