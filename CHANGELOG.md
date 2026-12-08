# Changelog

## 1.0.10 - 2026-11-26

- Add visitor ID to principal, JWT payload, request headers, and context holder.
- Add `ErrorKind` and OpenAI / JSON-RPC protocol mappings.
- Add `JsonRpcErrorBody` for JSON-RPC error responses that do not depend on the MCP SDK.
- `ErrorCode` now requires `kind()` (incompatible).
- `Result` adds `errorKind`.
