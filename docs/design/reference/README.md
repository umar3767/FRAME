# FRAME ECLIPSE — approved visual references
Only the final approved designs are included. Earlier luxury variants and rejected heavy-glow iterations are intentionally excluded.
## 1. Normative home composition
![Approved home preview](approved-home.webp)
This is the image approved by the user with “Да отлично”. Original dimensions 887×1774. Checked-in WebP preview 240×480, downscaled from original; exact encoded blob SHA f9eb5b024ba4b2248fa93565416c6b6b7273cf62. Original full-resolution PNG is not included. Preserve the centered wordmark, single link bar, warm eclipse arc, one continue card, recent list and three minimal nav icons. No extra main format tiles, plus button or exaggerated gold.
## 2. Approved screen family
![Approved full board preview](approved-screens.webp)
This board was approved by the user with “Меня все устраивает”. Original dimensions 1199×1312; checked-in WebP 360×394, blob SHA 7a48671050de68118d71cbe186df0af6285081a5. It includes home, library, downloads, video, audio, quality sheet, settings, splash and visual tokens. If board HOME differs from the individually approved home, the latter wins.
## 3. Supplemental implementation references
[HOME_LAYOUT.svg](HOME_LAYOUT.svg) — clean vector reconstruction of the main composition, not the original artwork. [SCREEN_LAYOUTS.svg](SCREEN_LAYOUTS.svg) — schematic vector views of the other screens. [design-tokens.json](design-tokens.json) — machine-readable design defaults derived from DESIGN.md. These are implementation aids, not independently user-approved alternatives. DESIGN.md and approved raster composition take priority.
Do not ship these images or schematic media names as production screens. Render native Android UI, use actual device system bars and real library data. Generate the eclipse artwork using efficient vector/Canvas as described in DESIGN.md. If a compressed image's small text is unreadable, follow the detailed screen contract; no need to ask the user to attach images to begin. Record real implementation screenshots separately.
