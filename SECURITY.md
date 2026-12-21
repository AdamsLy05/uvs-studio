# Security policy

## Supported versions

Security fixes target the current `main` branch. Older snapshots are kept for reference and may not receive fixes.

## Reporting a vulnerability

Do not open a public issue for suspected key disclosure, prompt-injection bypasses, unsafe file handling or dependency vulnerabilities. Use GitHub's private vulnerability reporting for this repository. Include affected version, reproduction steps and impact, but never include a real API key.

If a key may have leaked, revoke it at the provider first and then report the code path that exposed it.

## Security model

- Web API keys belong in server-side environment variables.
- Android keys are stored through AndroidKeyStore-backed encryption.
- Generated UVS JSON is untrusted input during transfer/import and must be validated.
- Unknown or missing information is an explicit state; a parser must not silently turn absence into a confident value.
- Dependencies should be updated and audited before release.
