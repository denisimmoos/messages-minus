---
name: translations
description: >
  Every user-facing string of Messages Minus exists in 14 locales, in the
  same key order, with matching placeholders and plurals. Read before adding,
  renaming or removing a string.
---

# Translations

## The locales

`values/` (English) plus `ar`, `de`, `es`, `fa`, `fr`, `hi`, `ja`, `ko`, `pl`, `pt-rBR`, `ru`, `zh-rCN`, `zh-rTW`. Strings are split by screen into `strings_<area>.xml`; a new feature may get its own file (`strings_spam.xml`, `strings_cleanup.xml`) with the same name in every locale.

## What `TranslationParityTest` checks

- Every key of `values/` exists in every locale.
- Placeholders (`%1$s`, `%1$d`) match.
- Keys appear in the same order as in `values/` within each file.
- Plurals have the categories the language needs: `ar` zero/one/two/few/many/other, `ru` and `pl` one/few/many/other, the rest one/other.
- Keys in its `mustBeLocalized` list are not left in English.

`PersianLocaleTest` keeps Latin script out of `values-fa` except for the names listed in it (app name, font names, "SMS").

## Rules

- Write real translations, not English copies. A word that is the same in English (for example "Spammers" in Spanish) still needs a native wording when the key is tracked.
- Escape apostrophes (`l\'arrivée`).
- Brand and technical names stay as they are: "Messages Minus", "SMS", "MMS", "PIN", "Amoled".
- Removing a feature removes its strings from all 14 locales and from the tests' key lists.
- Translations for the upstream project come through Crowdin (`crowdin.yml`); this fork edits the files directly.
