# CafePrint Pro (v0.1 starter)

Offline Android app: share or pick customer files, auto-scan ID cards, print on A4.
Kotlin + Jetpack Compose, OpenCV (crop/cleanup), ML Kit (Hindi/English OCR, background removal).

## Build
- Android Studio: open this folder, let it sync, press Run. SDK 37.1 is required.
- Without a PC: push to a GitHub repo, open the Actions tab, download the APK artifact.

## Status
Layout, side detection and KB compression logic were tested on a JVM.
The Android code has NOT been compiled or run on a device yet.

## Added after the first version
Camera document scan, OCR to editable text (English + Hindi), watermark, note, finger signature.

## Not included yet
Word/Excel conversion, before/after split slider, brush undo, photo face alignment,
PDF page reordering, per-customer totals.

## Check on a real phone and printer
1. Print an ID sheet and measure a card with a ruler: 85.6 x 54 mm.
2. Front/back order is guessed from printed text; confirm it in the preview.
3. USB/Bluetooth printing depends on the printer maker's Android print service.
4. A printer's unprintable edge may be larger than the 5 mm margin.

## Folders
core/     pure logic: page layouts, front/back guess, JPEG size
imaging/  scan, cleanup, background, PDF loading
export/   page renderer, printing, saving
data/     local job history
ui/       Compose screens
