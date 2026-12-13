# ADR-004 Weekly Sunlight Times

## Status

Accepted. Supersedes [ADR-003](ADR-003-daily-sunlight-times.md).

## Decision

Each clock time repeats on one or more selected weekdays in the device's local
time zone. The Alarms page keeps one row per clock time so users can edit all
its repeat days together. Saving a time that already has a row combines their
repeat days.

DataStore stores each weekday and minute-of-day pair in the
`weekly_sunlight_times` string set. A single transaction reads and replaces the
schedule when an entry changes. This preserves changes to other times. Migration
expands each older daily time or single wake-up time to all seven weekdays and
removes the old keys in the same transaction. An explicitly empty schedule
stays empty.

Home shows the weekday and time of the next check. The foreground routine
skips days without a scheduled check. Each later occurrence starts a fresh
check. This continues to use the foreground preview lifecycle.
