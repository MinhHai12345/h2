# Content API access control

The content generation and editorial workflow APIs are protected by a dedicated
administrative API key. This is separate from the ingestion and publication keys.

## Configuration

Set `CONTENT_ADMIN_API_KEY` through the deployment secret manager:

```bash
CONTENT_ADMIN_API_KEY=<long-random-secret>
```

Send the key with every request under `/api/fb/content/**`:

```http
X-Content-Admin-Key: <CONTENT_ADMIN_API_KEY>
```

## Failure behavior

- Missing server-side key: HTTP 503; content API access is disabled (fail closed).
- Missing or incorrect request key: HTTP 401.
- Successful constant-time key comparison: request continues to the controller.
- Rejections include `Cache-Control: no-store` and do not disclose the configured secret.

The filter does not protect analytics, ingestion, or publication routes. Those route groups
retain their own access controls. Keep all administrative keys distinct and rotate them
through deployment secrets. Do not place keys in source control, browser code, query strings,
or application logs.

This API-key mechanism is intended for trusted server-to-server/operator access. Deployments
that expose operator workflows to multiple human users should additionally place the service
behind an identity-aware gateway with per-user authorization and audit identity.
