<!-- Keep a Changelog guide -> https://keepachangelog.com -->

# intellij-search-editor-plugin Changelog

## [Unreleased]

## [0.6.1]
### Fixed
- Inline toggle buttons now fire on `mousePressed` instead of `mouseClicked`, so a click registers even if the cursor moves a pixel between press and release.
- Stronger background colour for the selected state of inline toggles so it's obvious which ones are active (especially in dark themes).
- Toggling the `⋯` button refreshes the search; collapsing the filters now actually disables include / exclude / open-editors / ignore-files for the next run.
- The trailing toggle states ("only open editors", "use ignore files") are now persisted independently of whether the filter rows are visible — their preferences survive an IDE restart.

## [0.6.0]
### Changed
- The `⋯` button now directly toggles the include/exclude rows instead of opening a popup. The button itself reflects the state via its toggle highlight.

### Added
- "Search only in open editors" trailing toggle next to **Files to include**. When on, the scope is restricted to the snapshot of files currently open in editor tabs (taken on EDT before the search runs).
- "Use IDE + VCS ignore files" trailing toggle next to **Files to exclude**. When on, files matched by `FileTypeManager.isFileIgnored` (IDE Settings → Editor → File Types → Ignore Files and Folders) and `ChangeListManager.isIgnoredFile` (`.gitignore`, `.hgignore`, etc.) are skipped.
- Both toggles persist in `search-in-new-editor.xml` alongside the rest of the panel state.

## [0.5.0]
### Changed
- Toolbar redesigned as a compact VS-Code-style search bar: `[ Search ___ Aa ab .* [n] ☰ ] [⋯]`. Match-case / Whole-words / Regex are now inline icon toggles instead of labeled checkboxes.
- Context spinner is inline; the hamburger toggle next to it enables/disables the context window without losing the value.
- The three-dots (⋯) button opens a popup with "Show files to include / exclude"; the two filter fields are hidden by default and remembered per IDE.
- Each filter field is a full-width input with a trailing inline icon.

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
