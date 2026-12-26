# Haze on the CLR (DotKt): notes

Branch `clr/dotkt` of BierDav/haze builds the Haze sources from this checkout for .NET with DotKt (SDK `DotKt.Sdk.Mpp` 0.9.42-bierdav.6). Everything for it
is in `clr/`; CI is `.github/workflows/clr.yml`, and packages go to the rolling prerelease `ci-clr-dotkt`.

| Project | Upstream module | Package |
|---|---|---|
| `clr/HazeUtils` | `haze-utils` | `DotKtX.Haze.Utils` |
| `clr/Haze` | `haze` | `DotKtX.Haze` |
| `clr/HazeBlur` | `haze-blur` | `DotKtX.Haze.Blur` |

`haze-glass` is not ported. Each project compiles upstream's `commonMain` and `skikoMain` in place, so blur is upstream's
skiko code: `ImageFilter.makeBlur`, and `RuntimeEffect` for progressive blur. `clr/Haze/clrMain` holds the few functions
that upstream declares per platform, the same as upstream's macOS ones.

## Building

`clr/scripts/fetch-compose.sh` downloads skiko and Compose UI (BierDav/dotktx.compose, release `ci-clr-compose-ui-94`) and
libskiko for this machine. Then `dotnet build tests/haze-smoke/haze-smoke.ktproj -c Release` in `clr` builds everything.
`tests/haze-smoke` draws scenes and checks the pixels; CI runs it on .NET and as a NativeAOT executable.

## Changed upstream lines

- `@Poko` classes are `data` classes: DotKt's kotc does not run the Poko compiler plugin, and Haze compares them to decide
  whether to render again. They are all private or internal.
- `HazeConfiguredEffectSurface.kt`: the property `context` of a generic class holds an anonymous object. Without a declared
  type, ilemit fails with "unscoped CIR type 'dotkt$obj…' names no TypeDef".
- `Shader.skiko.kt`: `ColorFilter.makeBlend` is nullable in the ported skiko version (still so in Compose build 88).
