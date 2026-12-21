# Third-party notices

The MIT license in this repository covers the original UVS Studio source code and project documentation authored for this repository.

The project depends on open-source packages whose own licenses continue to apply:

- Web dependencies are pinned in `app/package-lock.json`, including Next.js, React, Zod, Tailwind CSS and TypeScript.
- Android dependencies and tools are declared in `android/build.gradle.kts`, `android/app/build.gradle.kts` and the Gradle wrapper metadata.
- The DeepSeek service name is used only to describe the currently supported API endpoint. No model weights or service source code are redistributed.

When distributing a modified build, retain the license notices that the selected dependencies require. The lockfile and Gradle manifests are the authoritative inventory for the exact versions included in a build.
