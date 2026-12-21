---
trigger: glob
globs: "**/*.md"
description: "Markdown and documentation rules"
---

# Markdown and documentation rules

Keep every committed Markdown file (`docs/`, `README.md`, `AGENTS.md`, rules, and skills) free of `markdownlint` warnings:

- Surround headings (`MD022`), lists (`MD032`), fenced code blocks (`MD031`, including blocks inside list items), and tables (`MD058`) with a blank line above and below.
- Ordered lists (`MD029`): start at `1.` and increment sequentially (`1.`, `2.`, `3.`). Indent continuation paragraphs, nested lists, and fenced code blocks to match the list item's text column (`3` spaces for `1.` items, `2` spaces for `-` items) so they do not split the list.
- Keep empty lines inside indented fenced code blocks completely empty (zero spaces) to avoid trailing whitespace (`MD009`).
- Always specify a language on opening fenced code blocks (`MD040`, e.g., `kotlin`, `bash`, `text`, `mermaid`).
- Use a single `#` H1 title on line 1 (`MD025`, `MD041`), increment heading levels by one (`MD001`), avoid duplicate headings (`MD024`), and omit trailing punctuation (`.,;:!`) in headings (`MD026`).
- Use `-` for unordered lists with 2-space nested indentation (`MD004`, `MD007`), and `---` for horizontal rules (`MD035`).
- Avoid trailing spaces (`MD009`), hard tabs (`MD010`), consecutive blank lines (`MD012`), and bare URLs (`MD034`). End every file with a single trailing newline (`MD047`).
- Use repo-relative links in committed Markdown files; never commit machine-specific `file:///` paths.
