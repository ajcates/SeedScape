package com.example.engine.templates

object ScriptTemplates {

    val canvas2dStarter: String = """
export default {
  id: "custom-canvas-waves",
  version: "1.0.0",
  name: "Harmonic Ribbons",
  author: "You",
  description: "Layered sine-wave ribbons with glowing gradients.",
  category: "Abstract",
  tags: ["waves", "ribbons", "custom", "canvas2d"],
  engine: "canvas2d",
  supportsTransparency: true,

  parameters: [
    {
      id: "ribbonCount",
      label: "Ribbon Count",
      type: "slider",
      group: "Composition",
      min: 3,
      max: 24,
      step: 1,
      default: 10
    },
    {
      id: "amplitude",
      label: "Wave Amplitude",
      type: "slider",
      group: "Composition",
      min: 0.02,
      max: 0.25,
      step: 0.01,
      default: 0.1
    },
    {
      id: "frequency",
      label: "Wave Frequency",
      type: "slider",
      group: "Composition",
      min: 0.5,
      max: 5.0,
      step: 0.1,
      default: 2.0
    },
    {
      id: "palette",
      label: "Ribbon Palette",
      type: "palette",
      group: "Colors",
      default: ["#38BDF8", "#818CF8", "#E879F9", "#FB7185"]
    },
    {
      id: "background",
      label: "Background",
      type: "color",
      group: "Colors",
      default: "#0B0D14"
    }
  ],

  render({ ctx, width, height, params, random, utils, transparent }) {
    if (!transparent) {
      ctx.fillStyle = params.background || "#0B0D14";
      ctx.fillRect(0, 0, width, height);
    }
    const count = Math.round(params.ribbonCount ?? 10);
    const amp = (params.amplitude ?? 0.1) * height;
    const freq = params.frequency ?? 2.0;
    const palette = params.palette || ["#38BDF8", "#818CF8", "#E879F9"];
    const phaseBase = random() * Math.PI * 2;

    for (let i = 0; i < count; i++) {
      const t = i / Math.max(1, count - 1);
      const baseY = height * (0.18 + t * 0.64);
      const color = utils.samplePalette(palette, t);
      const phase = phaseBase + i * 0.65;

      ctx.beginPath();
      for (let x = 0; x <= width; x += Math.max(4, width / 160)) {
        const nx = (x / width) * Math.PI * 2 * freq;
        const y = baseY + Math.sin(nx + phase) * amp + Math.cos(nx * 0.5 - phase) * amp * 0.4;
        if (x === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.strokeStyle = utils.rgbaString(color, 0.8);
      ctx.lineWidth = Math.max(2, (width / 1000) * 14);
      ctx.lineCap = "round";
      ctx.stroke();
    }
  }
};
""".trimIndent()

    val p5Starter: String = """
export default {
  id: "custom-p5-orbits",
  version: "1.0.0",
  name: "Orbital Rings",
  author: "You",
  description: "Concentric procedural orbits sketched with locally bundled p5.js.",
  category: "Geometry",
  tags: ["orbits", "circles", "p5", "minimal"],
  engine: "p5",
  supportsTransparency: true,

  parameters: [
    {
      id: "ringCount",
      label: "Orbit Rings",
      type: "slider",
      group: "Composition",
      min: 6,
      max: 45,
      step: 1,
      default: 22
    },
    {
      id: "jitter",
      label: "Organic Noise",
      type: "slider",
      group: "Composition",
      min: 0.0,
      max: 1.0,
      step: 0.05,
      default: 0.35
    },
    {
      id: "rotation",
      label: "Rotation",
      type: "angle",
      group: "Transform",
      min: 0,
      max: 360,
      default: 25
    },
    {
      id: "palette",
      label: "Orbit Colors",
      type: "palette",
      group: "Colors",
      default: ["#00F5D4", "#00BBF9", "#9B5DE5", "#F15BB5"]
    },
    {
      id: "background",
      label: "Backdrop",
      type: "color",
      group: "Colors",
      default: "#090B12"
    }
  ],

  render({ p, width, height, params, utils, transparent }) {
    if (!transparent) p.background(params.background || "#090B12");
    else p.clear();

    const rings = Math.round(params.ringCount ?? 22);
    const jitter = params.jitter ?? 0.35;
    const palette = params.palette || ["#00F5D4", "#9B5DE5"];
    const maxR = Math.min(width, height) * 0.44;
    const unit = Math.min(width, height) / 1000;

    p.translate(width * 0.5, height * 0.5);
    p.rotate(p.radians(params.rotation ?? 0));
    p.noFill();

    for (let i = 1; i <= rings; i++) {
      const t = i / rings;
      const r = maxR * t;
      const col = utils.samplePalette(palette, t);
      p.stroke(col);
      p.strokeWeight(Math.max(1.2, unit * 3.0));

      p.beginShape();
      const steps = 90;
      for (let s = 0; s <= steps; s++) {
        const a = (s / steps) * p.TWO_PI;
        const n = p.noise(Math.cos(a) * 1.4 + i * 0.15, Math.sin(a) * 1.4 + i * 0.15);
        const dr = (n - 0.5) * r * jitter * 0.55;
        p.vertex(Math.cos(a) * (r + dr), Math.sin(a) * (r + dr));
      }
      p.endShape(p.CLOSE);
    }
  }
};
""".trimIndent()

    data class ApiDocSection(val title: String, val body: String, val snippet: String)

    val apiReferenceSections: List<ApiDocSection> = listOf(
        ApiDocSection(
            title = "Plugin Structure",
            body = "Every script exports a default object with metadata, declarative parameters, optional presets, and a synchronous render() function.",
            snippet = """
export default {
  id: "my-style",
  version: "1.0.0",
  name: "My Style",
  author: "You",
  category: "Abstract",
  tags: ["minimal"],
  engine: "canvas2d", // or "p5"
  parameters: [ ... ],
  render({ ctx, width, height, params, seed, random, noise, utils }) { ... }
};
            """.trimIndent()
        ),
        ApiDocSection(
            title = "Supported Parameter Types",
            body = "Native Material 3 controls are generated automatically from each parameter object.",
            snippet = """
slider, range ([min,max]), integer, decimal, boolean,
color ("#RRGGBB"), palette (["#.."]), gradient ([{pos,color}]),
select, segmented, angle (0..360), position ({x,y}),
vector ({x,y,z}), text, seed
            """.trimIndent()
        ),
        ApiDocSection(
            title = "Conditional Visibility",
            body = "Show or hide parameters dynamically based on another parameter's value.",
            snippet = """
visibleWhen: { param: "fractalType", in: ["julia", "mandelbrot"] }
// or: visibleWhen: { param: "showGrid", equals: "true" }
            """.trimIndent()
        ),
        ApiDocSection(
            title = "Deterministic Seeding & Utils",
            body = "Always use random() and noise(x, y, z) (or p.random / p.noise) instead of Math.random() so previews and 4K/8K exports match identically.",
            snippet = """
random() // 0..1 deterministic
noise(x, y, z) // 0..1 Perlin noise
utils.samplePalette(params.palette, t)
utils.sampleGradient(params.gradient, t)
utils.rgbaString("#38BDF8", 0.5)
utils.lerp(a, b, t) / utils.clamp(v, min, max)
            """.trimIndent()
        ),
        ApiDocSection(
            title = "p5.js Instance Mode",
            body = "Set engine: \"p5\" to receive a pre-seeded p5 instance 'p' with createCanvas already sized to width × height.",
            snippet = """
render({ p, width, height, params, utils }) {
  p.background("#0B0D14");
  p.fill(params.accent);
  p.circle(width / 2, height / 2, width * 0.4);
}
            """.trimIndent()
        )
    )

    val quickInsertSnippets: List<Pair<String, String>> = listOf(
        "params." to "params.",
        "random()" to "random()",
        "noise(x,y)" to "noise(x, y)",
        "ctx.arc" to "ctx.beginPath();\nctx.arc(x, y, r, 0, Math.PI * 2);\nctx.fill();",
        "p.circle" to "p.circle(x, y, size);",
        "samplePalette" to "utils.samplePalette(params.palette, t)",
        "rgbaString" to "utils.rgbaString(color, 0.6)",
        "slider param" to "{\n  id: \"amount\",\n  label: \"Amount\",\n  type: \"slider\",\n  group: \"General\",\n  min: 1,\n  max: 100,\n  step: 1,\n  default: 25\n}"
    )
}
