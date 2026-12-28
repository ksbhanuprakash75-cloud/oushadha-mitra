# Architecture and schema

The application runs as a single Android process. Hilt supplies a singleton Room database and Repository. Navigation Compose hosts destinations in MainActivity. Model exposes Room projections as StateFlows, coordinates IO jobs and holds an editable draft. The draft never writes a schedule until a preview and explicit confirmation. DataStore holds playback, theme, language, onboarding and lock preferences. Parser and Rule use plain Kotlin and java.time. PDFBox extracts original text and page positions. PdfRenderer renders one selected page to a bounded bitmap. MediaRecorder writes AAC in MP4 and Media3 plays alarms.

## Persistence

Room v2 uses string primary keys, indexed foreign keys and epoch milliseconds. Migration 1 → 2 adds AuditLog to a schema otherwise identical to v2. There is no destructive migration fallback.

| Table | Purpose and references |
| --- | --- |
| Patient | Profile identifier and display name |
| Prescription | Private path and original extracted text |
| Medicine | Patient FK, verified description, optional document and recording IDs, photo and archive bit |
| Schedule | Medicine FK, versioned recurrence, original zone, start/end, active bit |
| ScheduleTime | Schedule FK and separate clock values. The rule also keeps the original list for editing |
| ReminderOccurrence | Schedule FK and unique plan/original instant pair. Due time can move independently for snooze. Label snapshots keep historical instructions |
| MedicationLog | Occurrence FK, action status and time |
| VoiceRecording | Name and private file path |
| PdfHighlight | Document and medicine FKs, zero-based page, normalized top-left bounds, ARGB color and reference |
| MedicineStock | Medicine FK, one counter per medicine ID |
| StockTransaction | Medicine FK, signed change and time |
| AuditLog | Timestamped changes, including corrections |

Document and recording references on Medicine are optional strings. Highlights enforce both relationships. A deleted recording resolves to the standard alarm. Patient profile edits do not rewrite existing occurrence snapshots. Saving an edit retires the previous schedule, cancels untouched future rows and marks outstanding alerts unconfirmed. Historical logs remain. Counter changes, corrections and intake logging share a Room transaction. One unit means one reported intake regardless of dosage. A negative count indicates a discrepancy to review.

## Timing and recovery

The accepted schedule expands to finite unique occurrences. Wall-clock rules use the local zone. java.time shifts a nonexistent time forward across a DST gap and selects the earlier offset for an overlap. Interval rules advance by elapsed minutes from the anchor. Timezone changes rebuild future wall-clock entries. Existing confirmed and snoozed records are preserved.

One immutable broadcast PendingIntent represents the earliest pending wake-up across plans. Individual notification tags and activity URIs include the unique occurrence ID. A single wake-up handles all due records in a transaction and rearms the earliest remaining deadline. Boot after unlock, package updates, time changes, exact permission grants and resume also reconcile. No scheduled background polling is used.

A due entry changes from SCHEDULED or SNOOZED to TRIGGERED. A delay of at least 30 minutes produces MISSED. An unanswered TRIGGERED entry becomes UNCONFIRMED after 30 minutes. Repeats are bounded to three five-minute intervals. Snooze changes only the current due instant. TAKEN and SKIPPED require confirmation. Neither elapsed time nor a recording implies intake.

## Security boundary

App-private device credential-encrypted storage, disabled Android backup, secure window flag and private notifications reduce exposure. The platform biometric prompt can gate the UI on Android 11+. No app-specific encryption key is managed. The database and attachments are readable within the app sandbox. Exports leave that boundary and are outside local deletion. Medical data is never deliberately logged. Only trusted local PDFs should be opened. The PDF libraries execute in-process and size limits cannot exclude hostile compression or malformed content.
