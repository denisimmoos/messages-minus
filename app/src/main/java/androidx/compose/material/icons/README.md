# Material icons

The app ships `material-icons-core` only. `material-icons-extended` holds
thousands of icons and made the debug APK about 32 MB larger, while the app
uses a few dozen of them.

Each extended icon the app uses is copied here, unchanged, from the library's
own sources (Apache 2.0), in the library's package. Code imports it exactly as
before: `import androidx.compose.material.icons.rounded.AutoDelete`.

## Adding an icon

1. Find the icon and theme you want (Filled, Outlined, Rounded, Sharp,
   TwoTone, or AutoMirrored.*) at https://fonts.google.com/icons.
2. Run, from the repository root:

   ```bash
   tools/add-material-icon.sh rounded/AutoDelete
   tools/add-material-icon.sh automirrored/rounded/Send outlined/Star
   ```

   The script skips icons that `material-icons-core` already has and writes
   the rest to this folder.
3. Use it as usual: `Icons.Rounded.AutoDelete`.

An `Unresolved reference` on an `Icons.*` name means the icon has not been
copied yet: run the script for it.

To remove an icon the app no longer uses, delete its file.
