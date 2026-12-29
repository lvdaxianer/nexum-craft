# Proposal

## Why

The article-share Tool currently tells the model to provide a relative path,
but does not define the workspace root, accepted examples, rejected forms, or
the distinction between a file and a directory. As a result, the model can
repeat plausible paths while the platform reports the same path error, making
it impossible to tell whether the input or the session workspace mapping is
broken.

## What Changes

- Define `filePath` as a path relative to the current Runtime session workspace
  root, with explicit valid and invalid examples.
- Make the Tool contract state that directories, absolute paths, session-ID
  prefixes, traversal paths, and paths outside the current workspace are not
  publishable.
- Keep arbitrary file publishing supported, while documenting the server-side
  size and content validation limits.
- Add a deterministic preflight/error contract so missing workspace roots and
  invalid file paths are distinguishable from unsupported file content.
- Ensure the Backend resolves and validates the bound session workspace root
  before reading the requested relative path.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `platform/session-article-sharing`: clarify the workspace-relative path
  contract and make workspace-root/path failures actionable for the Agent.

## Impact

- Runtime Tool definition and focused Runtime tests.
- Spring article-sharing callback and workspace snapshot validation.
- Existing article-share API shape remains compatible; only Tool guidance and
  stable failure details become more explicit.
