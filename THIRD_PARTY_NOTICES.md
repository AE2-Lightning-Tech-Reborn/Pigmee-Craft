# Third-Party Notices

## RecipeSearch / Fast Recipe Search

The candidate-index design is inspired by **nutant233 (nutant / mutan)** and
[GregTech-Odyssey/RecipeSearch](https://github.com/GregTech-Odyssey/RecipeSearch),
reviewed at `3c4360aad469315f2d612d04cbd40164f5e2f67b`, and GTO's RecipeDB integration.
[Fast Recipe Search](https://github.com/nutant233/Fast-Recipe-Search) is the related mod.

AE2LT independently implements definition-keyed candidate indexes, mutation-driven
invalidation and full final validation. It retains the original candidate order.
No upstream source or trie library is copied or embedded. Attribution is also
included in the JAR at `META-INF/recipesearch-attribution.txt`.

## ExtendedAE Plus [ClientPlus]

The JEI/EMI recipe-transfer hooks and recipe keyword priority model in this project include
adapted portions of ExtendedAE Plus [ClientPlus]. Automatic encoding is intentionally not included.

- Upstream repository: https://github.com/gjmhmm8/ExtendedAE-Plus_ClientPlus
- Revision reviewed and adapted: `07f8373c590c0c6d845f794e7c25090e5ef5703e`
- Upstream author attribution: XianYuFish001 / gjmhmm8
- Upstream license: GNU Lesser General Public License version 3

The adapted implementation has been scoped to the Tianshu pattern terminal and retains
AE2 Lightning Tech's server-authoritative upload acknowledgement and target validation.
The complete GNU LGPL 3.0 license text is distributed in `META-INF/LICENSE` inside the mod JAR
and in the repository root `LICENSE` file.

## AE2 Lightning Tech Reborn

Pigmee doll block/item/rendering code, connected building textures and the ordinary
Pigmee artwork were moved from AE2-Lightning-Tech-Reborn at `b5b6f286`.
They retain the project's GNU LGPL 3.0 license and original author attribution.
The ordinary Pigmee model credits TedXenon; its original texture is preserved.
The standalone CTM implementation includes only the generic same-block and slab
connection predicates, without LT machine-specific predicates.

## Pigbee composite model

Pigbee reuses cropped geometry and texture pixels from the ordinary Pigmee model
credited to TedXenon above. Its abdomen, wings and stinger are adapted from
Minecraft 1.21.1's vanilla BeeModel and bee textures; the wing motion follows the
vanilla model. Original Minecraft assets remain the work of Mojang/Microsoft.
The generator reads the developer's local Minecraft resources and mapped sources.

## Hakimi cat hiss

- Asset: `assets/pigmeecraft/sounds/hakimi_hiss.ogg`
- Recording: **Cat Hissing** by **aunrea**, Freesound sound 485952, published September 22, 2019.
- Source: https://freesound.org/people/aunrea/sounds/485952/
- License: **CC0 1.0 Universal**, https://creativecommons.org/publicdomain/zero/1.0/
- Source page and CC0 label checked October 31, 2026.
- Input: the source page's public high-quality MP3 preview,
  https://cdn.freesound.org/previews/485/485952_7932944-hq.mp3
- Processing: +8 dB gain, 5 ms fade-in, 20 ms fade-out at 0.654 s, encoded as
  mono 48 kHz Ogg Vorbis via libsndfile (VBR quality 0.5). No change in pitch or playback speed.

The CC0 dedication applies to this recording separately from the project's LGPL license.

Input MP3 SHA-256: `04ffab5b55be2da568cf3e0449326410bd06120110ac7ea61f291b4d9f051f55`.
Packaged Ogg SHA-256: `aac08f96cb88a335693746a7986b70378bd11121d54264a3b90fc53ca9d933ef`.
