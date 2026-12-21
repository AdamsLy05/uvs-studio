# Changelog

All notable changes are recorded here. Versions follow the application targets described in each release.

## 2026-12-21

### Security

- Upgraded the Web application from Next.js 15.1.6 to 15.5.31.
- Upgraded Zod to 4.6.7 and aligned PostCSS to 8.5.35.
- Added a package override for Next.js's nested PostCSS dependency.
- Confirmed zero known vulnerabilities with `npm audit`.

### Documentation

- Added the repository README, MIT license, third-party notices, contribution and security guidance.
- Documented the actual verification boundary between the Web build and the archived Android target.

### Fixed

- Moved `themeColor` from metadata to the Next.js viewport export.
