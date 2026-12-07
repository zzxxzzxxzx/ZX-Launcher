# ZX Launcher Project Rules

## Release & Version Updates

Whenever creating a new version or preparing a release:

1. **Keep `CHANGELOG.md` up to date**:
   - Add or update the top `## [<version>] - YYYY-MM-DD` section matching `versionDisplayName` in `build.gradle`.
   - Keep entries concise, clear, and user-friendly (Added / Improved / Fixed), as this section is used directly for release notes.
2. **Keep `README.md` up to date**:
   - Update the version badge to match the new version.
   - Update the feature list / highlights to reflect newly added or changed features.
3. **Include a concise changelog in every GitHub Release**:
   - `.github/workflows/release-zx-apk.yml` automatically extracts the matching `## [<version>]` section from `CHANGELOG.md` into every GitHub Release (both tagged releases and branch pre-releases).
   - Ensure `versionDisplayName` in `build.gradle` matches the `## [<version>]` heading in `CHANGELOG.md` so the workflow always attaches the right summary, and include the same concise changelog if creating a release manually.
