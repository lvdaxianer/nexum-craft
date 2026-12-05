# Design

## Context

See `proposal.md` for the motivation and externally visible scope. The current
upload controller accepts `name`, `description`, `tags` and `file`, while
`SkillPackageValidator` only checks for an exact root-level `SKILL.md`. The
frontend upload dialog uses a native file input and builds metadata from manual
form fields. The existing storage flow opens the upload content once for
validation and once for Dinghai storage, and already has transaction and
cleanup behavior for replacement failures.

## Goals / Non-Goals

**Goals:**

- Make the server the single authority for ZIP layout inspection and derived
  metadata.
- Accept both flat packages and exactly one wrapped top-level directory while
  keeping path, size, entry-count and duplicate-entry bounds.
- Preserve the existing resource lifecycle, same-name conflict rules,
  platform isolation and storage rollback behavior.
- Make the upload UI a component-library-only, file-only flow with reliable
  loading, error and retry states.

**Non-Goals:**

- Do not change review, enable, publish, unpublish, delete or project-reference
  behavior.
- Do not interpret the Markdown body, execute package files, scan for malware,
  or introduce automatic tags.
- Do not add a new storage provider or migrate existing resource rows.

## Decisions

### 1. Return an inspection result from package validation

Extend the package validation boundary to return an immutable inspection result
containing the normalized package name, the `SKILL.md` entry name and the
optional description. The validator remains responsible for reading bounded
ZIP entries; the resource service consumes the result to build the draft. This
keeps archive parsing out of the controller and avoids deriving business data
from untrusted frontend fields.

An alternative was to let the frontend inspect the ZIP and send derived fields.
That was rejected because the server must repeat all security checks and client
metadata can be forged. A second alternative was to add a separate extraction
service; that would split the single bounded read without a current reuse need.

### 2. Deterministic flat-versus-wrapped layout detection

The scanner first validates every entry name and records its first path
segment. If an exact `SKILL.md` entry exists, the archive is flat and its name
is the original filename with the final `.zip` suffix removed. Otherwise every
entry must have the same non-empty first segment, no entry may exist directly at
the archive root, and `<segment>/SKILL.md` must exist. The segment becomes the
wrapped package name. A mixed root file, multiple first segments, or a missing
required `SKILL.md` is invalid.

Directory entries are treated as entries for path and duplicate checks, but the
layout decision is based on normalized entry paths. This prevents an archive
with only directory markers from bypassing the single-root rule.

### 3. Conservative frontmatter description extraction

Only a UTF-8 `SKILL.md` entry with an optional YAML-style frontmatter block
delimited by `---` is inspected. The parser reads the scalar `description`
field, trims surrounding whitespace, and preserves an absent field as an empty
description. The Markdown body is never rendered or interpreted by the
backend. This avoids adding a YAML dependency for one scalar and keeps malformed
or missing descriptions non-blocking as specified.

### 4. File-only multipart contract

`POST /api/v1/skills` will receive only the required `file` part. The
controller will read the original filename and content type for storage
metadata, while the validator-derived name and description populate the domain
draft. Tags are written as the existing empty JSON array so response schemas
and existing rows remain compatible.

The existing frontend API adapter changes `SkillUploadInput` to `{ file: File }`
and sends only that field. No compatibility shim will accept a caller-provided
name because allowing two sources of truth would make same-name replacement
ambiguous.

### 5. Element Plus upload interaction

`SkillUploadDialog.vue` will use `ElUpload` with manual submission (`auto-upload`
disabled), a single-file limit, ZIP accept filtering and the existing dialog
submit button. The component emits only the selected `File`; the page/store
keeps request orchestration. The dialog remains open while the request is
pending, disables selection and submission, keeps errors visible, and clears
only after a confirmed successful response. The native input is removed.

## Risks / Trade-offs

- [ZIPs without explicit directory entries] → derive top-level segments from
  file paths as well as directory entries, so standard ZIP creators work.
- [Very large `SKILL.md`] → reuse the existing expanded-byte bound and cap
  description extraction to the same bounded entry stream; never load an
  unbounded entry or whole archive into a parser.
- [Legacy callers still sending metadata fields] → document the breaking
  request contract and return normal multipart validation errors; update the
  checked-in frontend and API examples in the same change.
- [Duplicate upload clicks] → keep the backend's existing same-name unique
  constraint/row lock and frontend busy state; do not treat UI disabling as the
  idempotency boundary.
- [Name exceeds the existing database limit] → validate the derived name before
  storage and return `SKILL_INVALID_RESOURCE` without creating a file or row.

## Migration Plan

1. Deploy the backend validator and file-only controller contract together with
   the updated frontend because the request shape changes.
2. Existing Skill rows remain unchanged; their tags and stored descriptions are
   still returned as before.
3. New uploads use derived metadata and enter the existing pending/offline/
   disabled state.
4. Rollback is a code rollback only; no database migration or object-key
   rewrite is required. Packages uploaded by the new code remain valid for the
   existing download and lifecycle endpoints.

## Open Questions

无。描述缺失的行为、扁平/单目录判定和标签处理已在规格与设计中固定。
