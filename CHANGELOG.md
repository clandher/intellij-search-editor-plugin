<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# intellij-search-editor-plugin Changelog

## [Unreleased]

## [0.4.0]
### Added
- Sticky file header at the top of the results viewport: shows the file that owns the topmost visible row and updates while scrolling.

### Changed
- "Files to include" and "Files to exclude" are now each on their own full-width row.
- Removed the in-tab find shortcut and TreeSpeedSearch — the platform's built-in find is the right entry point for navigating results.

## [0.3.0]
### Added
- Regex toggle on the toolbar; the query is treated as a raw `java.util.regex` pattern when enabled. Invalid regex shows an error in the header instead of an empty tree.
- Include / Exclude file filters (comma-separated globs). Globs without `/` are auto-prefixed with `**/` so `*.kt` matches anywhere in the project.
- `TreeSpeedSearch` on the results tree and a platform Find shortcut (`⌘F` / `Ctrl+F`) that focuses the tree to start typeahead.

### Fixed
- Tree rows are now strictly ordered by line number. When two matches share overlapping context windows, lines no longer appear out of sequence (e.g. `20 → 22 → 21`).

## [0.2.0]
### Added
- Persistent settings (context lines, match case, whole words) stored in `search-in-new-editor.xml`.
- Recent-query history (max 20) navigable from the search field with `↑` / `↓` arrows.
- Idle debounce (400 ms): the search re-runs automatically while typing, no Search button needed.
- Action now opens the results tab directly with the search field focused (selection still prefills + auto-runs).

### Fixed
- Matched word is now highlighted in yellow using the platform's `STYLE_SEARCH_MATCH` style.
- Match lines no longer get downgraded to context rows when their line overlaps the context window of a previous match.
- Context lines preserve their original code indentation (tabs are normalised to 4 spaces).

## [0.1.0]
### Added
- `Search in New Editor` action bound to `⌘⇧F` / `Ctrl+Shift+F`, replicating VS Code's `search.mode: newEditor`.
- Project-wide `SearchService` with progress + cancellation.
- Custom `LightVirtualFile`-backed editor tab with grouped, file-by-file results and click/Enter navigation.
- Toolbar inside the results tab: query field, single context-lines spinner, Match case, Whole words.
- Bright yellow highlight on matched substrings and visual separator between matches within the same file.

## [0.0.1]
### Added
- Initial scaffold created from [IntelliJ Platform Plugin Template](https://github.com/JetBrains/intellij-platform-plugin-template).
