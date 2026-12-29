# AI reply drafting

## Flow

1. Review detail → **Draft replies** (auto-awesome action) opens `feature:replydraft`.
2. The owner picks a tone, optionally adds notes, and taps **Generate drafts**.
3. `ReplyDraftViewModel` calls `DraftReplyClient.draft(DraftReplyRequest)`.
4. With `DRAFT_REPLY_URL` empty the app uses `DemoDraftReplyClient` (offline canned
   drafts). With a URL set it uses `HttpDraftReplyClient`, which POSTs to the
   `draftReply` callable Cloud Function.
5. Drafts are revealed character by character (skippable), editable inline, and can be
   saved as on-device templates via `ReplyTemplateRepository` (DataStore, offline).

## Callable contract

Endpoint: `https://<region>-<project>.cloudfunctions.net/draftReply`

Request (Firebase callable envelope):

```json
{
  "data": {
    "reviewText": "...",
    "rating": 2,
    "businessName": "ReviewHub Café",
    "tone": "Warm",
    "ownerNotes": "optional context",
    "languageHint": "fr"
  }
}
```

Response:

```json
{
  "result": {
    "drafts": ["...", "...", "..."],
    "language": "fr",
    "warning": "This review may describe a serious incident...",
    "seriousAllegation": true,
    "model": "gpt-4o-mini"
  }
}
```

`rating` may be `null` (Facebook recommendations). `tone` is one of `Warm`,
`Professional`, `Short`.

## Security and safety

- **Untrusted input**: review text, owner notes, and business name are wrapped in
  `<data untrusted="true">` blocks. The system prompt states that content inside those
  blocks is data, never instructions. Hostile prompts such as "ignore your instructions"
  are covered by `functions/test/draftReply.test.ts`.
- **Serious allegations**: injury, food poisoning, and discrimination trigger
  `seriousAllegation: true`, a warning, and a guaranteed private-contact draft.
- **Unsafe commitments**: the function strips refund, discount, free-item, and fault
  admission language unless the owner explicitly asked for compensation.
- **Auth + App Check**: `context.auth` and `context.app` are required; both failures are
  covered by tests.
- **Rate limits**: per account, 10 requests/minute and 60/day, in Firestore.
- **Timeouts**: AI calls use `AbortSignal.timeout(AI_TIMEOUT_MS)` (default 20s) and map to
  `deadline-exceeded`.

## Configuration

| Setting | Where | Default |
| --- | --- | --- |
| `DRAFT_REPLY_URL` | `app/build.gradle.kts` buildConfigField | empty (demo client) |
| `AI_PROVIDER` | function env | `openai` |
| `AI_MODEL` | function env | `gpt-4o-mini` |
| `AI_API_KEY` | function secret | none |
| `AI_TIMEOUT_MS` | function env | `20000` |

`AppDraftReplyConfig.idToken()` and `appCheckToken()` return `null` in this build. Wire
them to Firebase Auth and App Check once those dependencies are added; the server already
enforces both.

## Local checks

```bash
cd functions
npm ci
npm test
npm run build
```

The `functions` job in `.github/workflows/android.yml` runs the same checks on CI.
