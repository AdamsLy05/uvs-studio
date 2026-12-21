# Contributing

Thanks for taking the time to improve UVS Studio.

## Before opening an issue

- Check the README and existing issues.
- For parsing or prompt differences, include the minimal input, duration, aspect ratio, platform and expected/actual output.
- Remove API keys, private prompts, account IDs and unrelated personal data.

## Development workflow

```powershell
cd app
npm ci
npm test
npm run typecheck
npm run build
```

Web and Android share validation and prompt rules. If a rule changes, update both implementations and the Golden examples unless the issue explicitly concerns only one target.

Never commit `app/.env.local`, `.env`, API keys, signing certificates or generated credentials.

## Pull requests

- Keep a pull request focused on one problem.
- Explain the user-visible behavior and the verification you ran.
- Add tests when changing parsing, validation, transfer or prompt composition.
- Update documentation when commands, storage or supported platforms change.

By contributing, you agree that original code and documentation you submit may be distributed under the repository's MIT license.
