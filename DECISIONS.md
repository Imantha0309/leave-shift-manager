# Decisions

- Spring Boot 4.1.4, the latest 4.1.x release.
- The GitHub CLI was not signed in, so branches are merged with plain git instead of pull requests (the user approved this).
- The Maven wrapper is committed without the jar; Maven downloads it on first run.
- The original sharp-corner, no-shadow style guide was replaced by a modern SaaS design (navy sidebar, indigo actions, Inter, Lucide icons) at the user's request.
- Inter and the Lucide icons are vendored locally in `static/`; nothing is loaded from a CDN at runtime.
- The frontend uses browser ES modules with no bundler or npm dependencies.
- Reports and Settings only show data the existing API exposes. No new endpoints were added for them.
