# Harmona app icon

The mark is the six-blade pinwheel from `raw/gemini-source.png`, traced to Bezier paths and
recolored into a Material 3 blue primary tonal trio. The original white background, gray
blades, and pitch-black blades map to `primaryContainer`, `primary`, and
`onPrimaryContainer`; the mark is rescaled to a 62 × 55 dp area centered inside the 66 dp
adaptive-icon safe zone.

## Assets

| File | Purpose |
| --- | --- |
| `harmona-icon.svg` | Full-color vector master (72 dp visible crop, 1024 px render). |
| `harmona-master-1024.png` | 1024 × 1024 master render. |
| `play-store-512.png` | 512 × 512 Play Store icon (opaque, full bleed). |
| `harmona-background.svg` | Adaptive background layer (108 dp, `primaryContainer`). |
| `harmona-foreground.svg` | Adaptive foreground layer (108 dp, transparent; mark only). |
| `harmona-monochrome.svg` | Android 13+ themed-icon layer (108 dp, white with tonal alpha). |
| `previews/launcher-masks.png` | Circle, squircle, rounded-square masks, simulated wallpaper tints, actual sizes. |
| `previews/adaptive-layers.png` | Background, foreground, monochrome, and composite layers. |
| `raw/gemini-source.png` | Original generated raster used as the trace reference. |

## Material 3 color mapping

| Source tone | Blue fallback role | Hex | Themed layer alpha |
| --- | --- | --- | --- |
| Peach-white background / gaps | `primaryContainer` | `#D1E4FF` | Transparent (launcher background) |
| Gray blades | `primary` | `#0061A4` | `0.55` |
| Pitch-black blades | `onPrimaryContainer` | `#001D36` | `1.0` |

The monochrome layer's partial alpha is preserved by launcher tinting (`BlendMode.SRC_IN`).
The wallpaper-derived foreground color is drawn at full alpha for dark blades and blended
over the themed background at 55% for gray blades, giving three tones from the wallpaper's
primary color family.

## Android resources

- `res/drawable/ic_launcher_background.xml` — solid blue `primaryContainer` background,
  separate from the artwork so Android can mask, parallax, and animate layers independently.
- `res/drawable/ic_launcher_foreground.xml` — transparent foreground with the blue `primary`
  and `onPrimaryContainer` blade paths.
- `res/drawable/ic_launcher_monochrome.xml` — white monochrome silhouette with `fillAlpha`
  `0.55` on the mid blades and `1.0` on the dark blades.
- `res/mipmap-anydpi-v26/ic_launcher*.xml` — adaptive icon wiring the three layers.
- `res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher*.webp` — legacy rasters (API 24–25),
  rounded-square and circular masks, generated from the same vector master.

Android does not expose wallpaper colors to static launcher icon drawables. Dynamic coloring
is provided on supported Android 13+ launchers when themed icons are enabled (and auto-themed
on newer releases). Launchers without that support show the blue Material 3 fallback palette
above; e.g. HyperOS icon background colors do not apply to this icon.
