# Seedscape JavaScript Wallpaper Plugin API

Seedscape executes self-contained JavaScript modules inside an isolated, offline WebView sandbox supporting **HTML5 Canvas 2D** and locally bundled **p5.js** (instance mode).

## Plugin Structure

```javascript
export default {
  id: "my-custom-style",
  version: "1.0.0",
  name: "My Custom Style",
  author: "Your Name",
  description: "Short artistic summary of the composition.",
  category: "Geometry", // Geometry | Organic | Retro | Mathematical | Isometric | Abstract
  tags: ["minimal", "abstract"],
  engine: "canvas2d", // "canvas2d" or "p5"
  supportsTransparency: false,

  parameters: [
    {
      id: "density",
      label: "Density",
      description: "Optional helper text",
      type: "slider",
      group: "Composition",
      min: 4,
      max: 60,
      step: 1,
      unit: "items",
      default: 24
    }
  ],

  presets: [
    {
      name: "Midnight Minimal",
      seed: "midnight-42",
      params: { density: 16 }
    }
  ],

  render({ canvas, ctx, width, height, params, seed, random, noise, utils, transparent }) {
    // Draw deterministically using width, height, params, random(), and noise(x, y, z)
  }
};
```

## Supported Parameter Types

| Type | Value Format | Native Compose Control |
| --- | --- | --- |
| `slider` | `number` | Material 3 Slider with readout & unit |
| `range` | `[min, max]` | Material 3 Dual-thumb RangeSlider |
| `integer` / `decimal` | `number` | Numeric field with `-` / `+` steppers |
| `boolean` | `boolean` | Material 3 Switch |
| `color` | `"#RRGGBB"` | Color swatch picker + RGB/Hex dialog |
| `palette` | `["#RRGGBB", ...]` | Multi-swatch palette editor + presets |
| `gradient` | `[{ pos: 0..1, color: "#RRGGBB" }]` | Live gradient bar + stop editor |
| `select` | `string` | Exposed dropdown menu |
| `segmented` | `string` | Material 3 SegmentedButtonRow |
| `angle` | `0..360` | Interactive circular angle dial + snaps |
| `position` | `{ x, y }` | Interactive 2D XY touch pad |
| `vector` | `{ x, y, z? }` | Component inputs |
| `text` | `string` | Text input with `maxLength` |
| `seed` | `string` | Seed input with copy & dice button |

### Conditional Visibility

Hide or reveal parameters dynamically based on other parameters:

```javascript
visibleWhen: { param: "fractalType", in: ["julia", "mandelbrot"] }
visibleWhen: { param: "showGrid", equals: "true" }
```

## Rendering Context Utilities

- `random()` — Deterministic PRNG (`0.0` to `1.0`) seeded from `seed`. Never use `Math.random()`.
- `noise(x, y, z)` — Deterministic Perlin noise (`0.0` to `1.0`) seeded from `seed`.
- `utils.hexToRgb(hex)`, `utils.rgbToHex(r, g, b)`, `utils.rgbaString(hex, alpha)`
- `utils.lerp(a, b, t)`, `utils.clamp(v, min, max)`, `utils.map(v, inMin, inMax, outMin, outMax)`, `utils.smoothstep(e0, e1, x)`
- `utils.lerpColor(hex1, hex2, t)`, `utils.samplePalette(palette, t)`, `utils.sampleGradient(stops, t)`

## p5.js Engine

Set `engine: "p5"` to receive a pre-sized, deterministically seeded instance-mode object `p`:

```javascript
render({ p, width, height, params, utils, transparent }) {
  if (!transparent) p.background("#0B0D14");
  p.fill(params.accent);
  p.circle(width * 0.5, height * 0.5, Math.min(width, height) * 0.4);
}
```

## Sandbox Security

User scripts execute with shadowed `window`, `document`, `fetch`, `XMLHttpRequest`, `WebSocket`, `localStorage`, and `eval`. All network traffic from the renderer WebView is blocked at the `WebViewClient` level.
