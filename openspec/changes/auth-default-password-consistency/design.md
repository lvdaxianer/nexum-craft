# Design

## Context

See `proposal.md` for the motivation. The backend already provisions an initial administrator, but its existing-account path returns without reconciling the configured password. The frontend development login already defaults to `Thing@123456`, while the real E2E test uses a different password.

## Goals / Non-Goals

**Goals:**

- Make local development start with an explicit `admin / Thing@123456` default.
- Repair an existing local administrator password on startup when development synchronization is enabled.
- Keep production administrator passwords unchanged across restarts by default.
- Keep browser login verification aligned with the development credential.

**Non-Goals:**

- No public password-reset API.
- No change to password hashing, login, captcha, session, or refresh-token protocols.
- No automatic password overwrite in production.

## Decisions

### Development-only synchronization flag

Add a boolean administrator configuration flag with a safe default of `false`; enable it only in `application-dev.yml`. This is preferred over unconditional synchronization because startup password replacement is useful for a disposable local database but unsafe for deployed environments.

### Reuse the existing transaction and password policy

Keep synchronization inside `AdminProvisioningService.provisionIfConfigured()`, after the existing complete-config and password-policy checks. Update only the password hash on the existing `PlatformUser`; do not change identity, status, display name, or role bindings. This avoids a migration and preserves the current startup transaction boundary.

### Configuration precedence remains explicit

The environment variables remain higher priority than YAML defaults. If `NEXUM_AUTH_ADMIN_PASSWORD` is set, the backend synchronizes to that value; local verification must therefore start without an old conflicting override or set it to `Thing@123456`.

### Test the behavior at the service boundary

Add focused tests for existing-user synchronization and the disabled path, plus configuration assertions for development defaults. Update the real browser test credential only; mock transport behavior remains isolated.

## Risks / Trade-offs

- [Development override remains set] → the backend will correctly use the explicit environment value, which may still differ from the page default; startup diagnostics and the verification checklist must call this out.
- [Accidental production enablement] → the flag defaults to false and production configuration does not set it; add a test for the disabled path.
- [Existing password hash is rewritten on each development restart] → this is intentional for local consistency and does not expose plaintext or alter production behavior.

## Migration Plan

1. Deploy the code/config change to the local development checkout.
2. Restart the backend with no conflicting `NEXUM_AUTH_ADMIN_PASSWORD`, or with `NEXUM_AUTH_ADMIN_PASSWORD=Thing@123456`.
3. The startup transaction updates the existing local `admin` password hash.
4. Verify captcha login from the browser and run the focused backend/frontend tests.
5. Roll back by reverting the code or disabling the development flag; no schema migration is required.

## Open Questions

None.
