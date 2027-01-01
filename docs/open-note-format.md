# Notera Open Note Format (.ink.json)

Notera can export and import a complete note as a versioned, human-readable JSON document with the `.ink.json` extension. The format is independent from the Room database and the app's internal compressed serializers.

## Envelope

```json
{
  "format": "notera.open.note",
  "version": 1,
  "note": {
    "title": "Deneme Notu",
    "pageFormat": "A4_PORTRAIT",
    "pageCount": 1,
    "paperStyle": "GRID",
    "paperTheme": "CLASSIC_WHITE",
    "paperSpacing": "MEDIUM",
    "customLineSpacingDp": 24.0,
    "showMarginLine": true,
    "sourceCanvasWidth": 1190.0,
    "sourceCanvasHeight": 1684.0,
    "sourceDensity": 2.5,
    "layers": [],
    "strokes": [],
    "textBlocks": [],
    "images": [],
    "shapes": [],
    "stickers": [],
    "tapes": [],
    "backgroundImages": [],
    "audioRecordings": [],
    "audioFilePath": null
  }
}
```

`format` and `version` identify the schema. A reader must reject documents with an unknown format id or a newer schema version.

## Content arrays

All geometry uses canvas world pixels. Colors are 32-bit ARGB integers (Android `Color.toArgb()`).

- `layers[]`: `id`, `name`, `isVisible`, `opacity`, `isLocked`, `orderIndex`, `isDocumentBackground`
- `strokes[]`: `id`, `points[]` (`x`, `y`, `timestamp`, `pressure`), `colorArgb`, `strokeWidth`, `isEraser`, `penType`, `layerId`, optional audio linkage, opacity, pressure/texture/taper settings, `dashStyle`, `dashGapFactor`, `waveAmplitude`, `waveLength`
- `textBlocks[]`: `id`, `text`, `x`, `y`, `fontSize`, `fontFamilyName`, `colorArgb`, `boxWidth`, `rotationDegrees`, `layerId`, optional audio linkage, `erasedSegments[]`
- `images[]`: `id`, `filePath`, `centerX`, `centerY`, `width`, `height`, `rotationDegrees`, `layerId`, `isLocked`, `lockedAtTimestampMs`
- `shapes[]`: `id`, `type`, `startX`, `startY`, `endX`, `endY`, `colorArgb`, `strokeWidth`, `isDashed`, `isFilled`, `fillAlpha`, `rotationDegrees`, `layerId`
- `stickers[]`: `id`, `type`, `centerX`, `centerY`, `width`, `height`, `rotationDegrees`, `colorArgb`, `customImagePath`, `layerId`
- `tapes[]`: `id`, `startX`, `startY`, `endX`, `endY`, `thicknessPx`, `colorArgb`, `isRevealed`, `layerId`
- `backgroundImages[]`: `pageIndex`, `imagePath`
- `audioRecordings[]`: `id`, `title`, `filePath`, `durationMs`, `createdAt`

## Compatibility

- Unknown JSON properties are ignored.
- Unknown enum names (`pageFormat`, `paperStyle`, `paperTheme`, `paperSpacing`, `penType`, `dashStyle`, `shape.type`, `sticker.type`) fall back to safe defaults on import.
- Optional fields have defaults matching the app model; only core identifiers, geometry, and colors are required.
- v1 stores media (images, audio recordings, document background scans) as file path references, not embedded binary data. Portable media bundles are outside the scope of schema version 1.

## Tooling

Export: **Dışa Aktar → Açık Not (.ink.json)** in the editor.  
Import: **Belge İçe Aktar** from the home screen and pick a `.ink.json` file.
