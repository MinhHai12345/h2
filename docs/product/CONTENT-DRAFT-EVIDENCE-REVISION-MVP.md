# MVP-10 – Content Evidence and Draft Revisions

## Behavior

A generated draft is bound to the exact analytics calculation time captured when it is created. The analytics row is updated in place by the current analytics service, so the draft stores `analytics_computed_at` separately; the mutable analytics relationship alone is not a historical snapshot.

Generation is idempotent for the latest revision when the model/template version and analytics calculation timestamp are unchanged. When the calculation timestamp changes, generation creates the next revision. It never edits the previous title, body, review decision, or evidence rows.

Approved and published drafts remain intact and continue to reference the exact content and evidence that were approved. A new revision starts in `GENERATED` (or `BLOCKED_INSUFFICIENT_DATA`) and must pass the normal review workflow before publication. Publication continues to use the selected draft ID, not a mutable "latest draft" lookup.

Each revision exposes:
- `revision`
- `analyticsSnapshotId`
- `analyticsComputedAt`
- Evidence source record, field and captured value

The analytics row identifier may be reused across rebuilds; `analyticsComputedAt` is therefore the immutable snapshot discriminator stored on the draft. Evidence values and rendered body are also persisted on that draft revision.

## API

Existing endpoints are retained:
- `POST /api/fb/content/drafts?matchId={id}&provider=SOFASCORE`
- `GET /api/fb/content/drafts?matchId={id}`
- `GET /api/fb/content/drafts/{draftId}`
- Existing submit-review, approve, reject and readiness endpoints

The response now includes revision and analytics snapshot metadata. Repeating generation without a new analytics calculation returns the same latest revision.

## Database rollout

The project currently has `spring.jpa.hibernate.ddl-auto=update` and Flyway disabled. Hibernate schema update does not reliably remove the old unique index. Before deploying this version, execute:

`src/main/resources/db/manual/V20261207_01__content_draft_revisions.sql`

Existing drafts are retained as revision 1 with a NULL snapshot timestamp because their original calculation time cannot be reconstructed safely from the mutable analytics row. The next generation creates revision 2 instead of assuming that legacy content matches the current calculation. New revisions persist their exact calculation timestamp. The migration then replaces the old unique key with a revision-aware unique key. Take a database backup first and apply the script once.
