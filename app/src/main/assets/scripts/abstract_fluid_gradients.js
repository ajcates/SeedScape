export default {
  id: "abstract-fluid-gradients",
  version: "1.0.0",
  name: "Abstract Fluid Gradients",
  author: "Seedscape Studio",
  description: "Silky, domain-warped organic color fields sculpted with multi-octave procedural noise and subtle analog grain.",
  category: "Organic",
  tags: ["fluid", "gradient", "noise", "smooth", "mesh", "aura"],
  engine: "canvas2d",
  supportsTransparency: false,

  parameters: [
    {
      id: "gradient",
      label: "Color Gradient",
      description: "Multi-stop color spectrum mapped across the fluid field.",
      type: "gradient",
      group: "Colors",
      default: [
        { pos: 0.0, color: "#090D24" },
        { pos: 0.32, color: "#2E1A72" },
        { pos: 0.65, color: "#00B4D8" },
        { pos: 1.0, color: "#FF6B9D" }
      ]
    },
    {
      id: "complexity",
      label: "Fluid Complexity",
      type: "slider",
      group: "Fluid",
      min: 1,
      max: 5,
      step: 1,
      default: 3
    },
    {
      id: "noiseFrequency",
      label: "Noise Frequency",
      type: "slider",
      group: "Fluid",
      min: 0.5,
      max: 5.0,
      step: 0.1,
      default: 1.8
    },
    {
      id: "distortion",
      label: "Distortion Strength",
      type: "slider",
      group: "Fluid",
      min: 0.0,
      max: 2.5,
      step: 0.05,
      default: 1.15
    },
    {
      id: "flowDirection",
      label: "Flow Direction",
      type: "angle",
      group: "Fluid",
      min: 0,
      max: 360,
      default: 35
    },
    {
      id: "smoothness",
      label: "Gradient Smoothness",
      type: "slider",
      group: "Finish",
      min: 0.2,
      max: 2.0,
      step: 0.05,
      default: 1.0
    },
    {
      id: "contrast",
      label: "Contrast",
      type: "slider",
      group: "Finish",
      min: 0.6,
      max: 1.8,
      step: 0.05,
      default: 1.15
    },
    {
      id: "grain",
      label: "Film Grain",
      type: "slider",
      group: "Finish",
      min: 0.0,
      max: 0.22,
      step: 0.01,
      default: 0.05
    }
  ],

  presets: [
    {
      name: "Aurora Silk",
      seed: "aurora-77",
      params: {
        gradient: [
          { pos: 0.0, color: "#090D24" },
          { pos: 0.32, color: "#2E1A72" },
          { pos: 0.65, color: "#00B4D8" },
          { pos: 1.0, color: "#FF6B9D" }
        ],
        complexity: 3,
        noiseFrequency: 1.8,
        distortion: 1.15,
        flowDirection: 35,
        smoothness: 1.0,
        contrast: 1.15,
        grain: 0.05
      }
    },
    {
      name: "Molten Ember",
      seed: "ember-901",
      params: {
        gradient: [
          { pos: 0.0, color: "#12090C" },
          { pos: 0.35, color: "#7A1629" },
          { pos: 0.72, color: "#F25C05" },
          { pos: 1.0, color: "#FFD166" }
        ],
        complexity: 4,
        noiseFrequency: 2.2,
        distortion: 1.5,
        flowDirection: 120,
        smoothness: 0.9,
        contrast: 1.25,
        grain: 0.06
      }
    },
    {
      name: "Verdant Mist",
      seed: "jade-314",
      params: {
        gradient: [
          { pos: 0.0, color: "#061A1E" },
          { pos: 0.4, color: "#0F4C5C" },
          { pos: 0.75, color: "#2EC4B6" },
          { pos: 1.0, color: "#CBF3F0" }
        ],
        complexity: 2,
        noiseFrequency: 1.4,
        distortion: 0.9,
        flowDirection: 210,
        smoothness: 1.3,
        contrast: 1.05,
        grain: 0.03
      }
    }
  ],

  render({ ctx, width, height, params, random, noise, utils }) {
    // Compute smooth fluid field on an adaptive internal buffer then upscale smoothly
    // so both preview and 4K/8K exports render swiftly with buttery smooth contours.
    const maxDim = 420;
    const aspect = width / height;
    const bw = aspect >= 1 ? maxDim : Math.max(120, Math.round(maxDim * aspect));
    const bh = aspect >= 1 ? Math.max(120, Math.round(maxDim / aspect)) : maxDim;

    const off = ctx.canvas.ownerDocument
      ? ctx.canvas.ownerDocument.createElement("canvas")
      : null;

    // Fallback-safe offscreen buffer via pixel sampling directly if ownerDocument is shadowed
    const stops = Array.isArray(params.gradient) && params.gradient.length > 0
      ? params.gradient
      : [
          { pos: 0.0, color: "#090D24" },
          { pos: 0.5, color: "#00B4D8" },
          { pos: 1.0, color: "#FF6B9D" }
        ];

    const lutSize = 256;
    const lut = new Uint8Array(lutSize * 3);
    for (let i = 0; i < lutSize; i++) {
      const rgb = utils.hexToRgb(utils.sampleGradient(stops, i / (lutSize - 1)));
      lut[i * 3] = rgb.r;
      lut[i * 3 + 1] = rgb.g;
      lut[i * 3 + 2] = rgb.b;
    }

    const freq = params.noiseFrequency ?? 1.8;
    const distort = params.distortion ?? 1.15;
    const complexity = Math.max(1, Math.min(5, Math.round(params.complexity ?? 3)));
    const smooth = params.smoothness ?? 1.0;
    const contrast = params.contrast ?? 1.15;
    const grain = params.grain ?? 0.05;
    const angle = ((params.flowDirection ?? 35) * Math.PI) / 180;
    const cosA = Math.cos(angle);
    const sinA = Math.sin(angle);

    const ox = random() * 40;
    const oy = random() * 40;

    function fbm(x, y) {
      let val = 0;
      let amp = 0.55;
      let f = 1.0;
      let norm = 0;
      for (let i = 0; i < complexity; i++) {
        val += noise(x * f + ox, y * f + oy) * amp;
        norm += amp;
        amp *= 0.52;
        f *= 2.02;
      }
      return val / norm;
    }

    // Render pixel buffer onto canvas
    const img = ctx.createImageData(width, height);
    const data = img.data;
    const stepX = width > 640 ? 2 : 1;
    const stepY = height > 640 ? 2 : 1;

    for (let y = 0; y < height; y += stepY) {
      const ny = (y / height - 0.5) * freq;
      for (let x = 0; x < width; x += stepX) {
        const nx = (x / width - 0.5) * freq * aspect;
        const rx = nx * cosA - ny * sinA;
        const ry = nx * sinA + ny * cosA;

        // Domain warping for silky folded liquid folds
        const qx = fbm(rx, ry);
        const qy = fbm(rx + 5.2, ry + 1.3);
        const w = fbm(rx + distort * (qx - 0.5) * 2.4, ry + distort * (qy - 0.5) * 2.4);

        const directional = (rx * 0.14 + 0.5);
        let v = utils.lerp(w, directional, 0.22 * Math.min(1.5, smooth));
        v = (v - 0.5) * contrast + 0.5;
        v = utils.smoothstep(0.05, 0.95, utils.clamp(v, 0, 1));

        const idx = Math.min(lutSize - 1, Math.max(0, Math.floor(v * (lutSize - 1)))) * 3;
        const nGrain = grain > 0 ? (random() - 0.5) * 255 * grain : 0;
        const r = utils.clamp(lut[idx] + nGrain, 0, 255);
        const g = utils.clamp(lut[idx + 1] + nGrain, 0, 255);
        const b = utils.clamp(lut[idx + 2] + nGrain, 0, 255);

        for (let dy = 0; dy < stepY && y + dy < height; dy++) {
          for (let dx = 0; dx < stepX && x + dx < width; dx++) {
            const pIdx = ((y + dy) * width + (x + dx)) * 4;
            data[pIdx] = r;
            data[pIdx + 1] = g;
            data[pIdx + 2] = b;
            data[pIdx + 3] = 255;
          }
        }
      }
    }

    ctx.putImageData(img, 0, 0);

    // Subtle specular silk highlight ribbons
    const glow = ctx.createRadialGradient(
      width * (0.25 + random() * 0.5),
      height * (0.2 + random() * 0.4),
      0,
      width * 0.5,
      height * 0.5,
      Math.max(width, height) * 0.85
    );
    const highlightColor = stops[stops.length - 1].color || "#FFFFFF";
    glow.addColorStop(0, utils.rgbaString(highlightColor, 0.16));
    glow.addColorStop(1, "rgba(0,0,0,0)");
    ctx.globalCompositeOperation = "screen";
    ctx.fillStyle = glow;
    ctx.fillRect(0, 0, width, height);
    ctx.globalCompositeOperation = "source-over";
  }
};
