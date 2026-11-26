export default {
  id: "particle-flow-fields",
  version: "1.0.0",
  name: "Particle Flow Fields",
  author: "Seedscape Studio",
  description: "Thousands of luminous silk-like particle ribbons advected through multi-layered Perlin vector fields using p5.js.",
  category: "Organic",
  tags: ["particles", "flow-field", "perlin", "ribbons", "p5", "generative"],
  engine: "p5",
  supportsTransparency: true,

  parameters: [
    {
      id: "particleCount",
      label: "Particle Count",
      type: "slider",
      group: "Simulation",
      min: 150,
      max: 1600,
      step: 50,
      default: 700
    },
    {
      id: "iterations",
      label: "Simulation Steps",
      description: "Number of integration steps simulated before capturing the final image.",
      type: "slider",
      group: "Simulation",
      min: 20,
      max: 160,
      step: 5,
      default: 75
    },
    {
      id: "flowComplexity",
      label: "Flow Curl Complexity",
      type: "slider",
      group: "Vector Field",
      min: 1.0,
      max: 6.0,
      step: 0.2,
      default: 2.8
    },
    {
      id: "noiseFrequency",
      label: "Noise Frequency",
      type: "slider",
      group: "Vector Field",
      min: 0.5,
      max: 5.5,
      step: 0.1,
      default: 2.1
    },
    {
      id: "speed",
      label: "Particle Speed",
      type: "slider",
      group: "Motion",
      min: 1.0,
      max: 8.0,
      step: 0.25,
      default: 3.5
    },
    {
      id: "trailLength",
      label: "Trail Continuity",
      type: "slider",
      group: "Motion",
      min: 0.2,
      max: 1.0,
      step: 0.05,
      default: 0.85
    },
    {
      id: "strokeWidth",
      label: "Ribbon Width",
      type: "slider",
      group: "Style",
      min: 0.5,
      max: 5.5,
      step: 0.25,
      unit: "px",
      default: 1.8
    },
    {
      id: "opacity",
      label: "Particle Opacity",
      type: "slider",
      group: "Style",
      min: 0.08,
      max: 0.9,
      step: 0.02,
      default: 0.42
    },
    {
      id: "palette",
      label: "Ribbon Palette",
      type: "palette",
      group: "Colors",
      default: ["#00F5D4", "#00BBF9", "#9B5DE5", "#F15BB5", "#FEE440"]
    },
    {
      id: "background",
      label: "Canvas Background",
      type: "color",
      group: "Colors",
      default: "#070912"
    }
  ],

  presets: [
    {
      name: "Bioluminescent",
      seed: "bio-flow-21",
      params: {
        particleCount: 750,
        iterations: 80,
        flowComplexity: 2.8,
        noiseFrequency: 2.1,
        speed: 3.5,
        trailLength: 0.85,
        strokeWidth: 1.8,
        opacity: 0.42,
        palette: ["#00F5D4", "#00BBF9", "#9B5DE5", "#F15BB5", "#FEE440"],
        background: "#070912"
      }
    },
    {
      name: "Solar Wind",
      seed: "corona-88",
      params: {
        particleCount: 900,
        iterations: 70,
        flowComplexity: 2.2,
        noiseFrequency: 1.6,
        speed: 4.2,
        trailLength: 0.95,
        strokeWidth: 2.1,
        opacity: 0.36,
        palette: ["#FF5400", "#FF9E00", "#FFBD00", "#FF0054", "#FFFFFF"],
        background: "#0D0609"
      }
    },
    {
      name: "Sumi Ink",
      seed: "ink-current-9",
      params: {
        particleCount: 650,
        iterations: 95,
        flowComplexity: 3.6,
        noiseFrequency: 2.6,
        speed: 3.0,
        trailLength: 0.8,
        strokeWidth: 2.4,
        opacity: 0.34,
        palette: ["#111827", "#334155", "#0F766E", "#64748B", "#020617"],
        background: "#F5F2EB"
      }
    }
  ],

  render({ p, width, height, params, utils, transparent }) {
    const unit = Math.min(width, height) / 1000;
    const bg = params.background || "#070912";
    if (!transparent) {
      p.background(bg);
    } else {
      p.clear();
    }

    const count = Math.max(80, Math.min(2000, Math.round(params.particleCount ?? 700)));
    const steps = Math.max(10, Math.min(200, Math.round(params.iterations ?? 75)));
    const complexity = params.flowComplexity ?? 2.8;
    const freq = params.noiseFrequency ?? 2.1;
    const stepLen = (params.speed ?? 3.5) * unit * 3.4;
    const trail = params.trailLength ?? 0.85;
    const sw = Math.max(0.6, (params.strokeWidth ?? 1.8) * unit * 1.4);
    const opacity = params.opacity ?? 0.42;
    const palette = Array.isArray(params.palette) && params.palette.length > 0
      ? params.palette
      : ["#00F5D4", "#00BBF9", "#9B5DE5", "#F15BB5"];

    // Use normalized coordinate space so 540p preview & 4K export have identical ribbons
    const scaleX = freq / width;
    const scaleY = freq / height;
    const ox = p.random(100);
    const oy = p.random(100);

    // Subtle radial atmospheric undertone
    const bgRgb = utils.hexToRgb(bg);
    const isLightBg = (bgRgb.r * 0.299 + bgRgb.g * 0.587 + bgRgb.b * 0.114) > 140;
    if (!isLightBg) {
      p.blendMode(p.SCREEN);
    }

    p.noFill();
    p.strokeCap(p.ROUND);
    p.strokeJoin(p.ROUND);

    const activeSteps = Math.max(4, Math.round(steps * trail));

    for (let i = 0; i < count; i++) {
      let x = p.random(-width * 0.08, width * 1.08);
      let y = p.random(-height * 0.08, height * 1.08);

      const nCol = p.noise(x * scaleX * 0.6 + ox + 17, y * scaleY * 0.6 + oy + 17);
      const colHex = utils.samplePalette(palette, nCol);
      const rgb = utils.hexToRgb(colHex);
      const alpha255 = Math.round(p.constrain(opacity * (0.55 + p.random() * 0.65), 0.04, 1.0) * 255);

      p.stroke(rgb.r, rgb.g, rgb.b, alpha255);
      p.strokeWeight(sw * (0.6 + p.random() * 0.8));

      p.beginShape();
      p.vertex(x, y);
      for (let s = 0; s < activeSteps; s++) {
        const n1 = p.noise(x * scaleX + ox, y * scaleY + oy);
        const n2 = p.noise(x * scaleX * 2.0 + ox + 5.2, y * scaleY * 2.0 + oy + 1.3);
        const angle = (n1 * 0.72 + n2 * 0.28) * Math.PI * 2 * complexity;

        x += Math.cos(angle) * stepLen;
        y += Math.sin(angle) * stepLen;
        p.vertex(x, y);

        if (x < -width * 0.2 || x > width * 1.2 || y < -height * 0.2 || y > height * 1.2) {
          break;
        }
      }
      p.endShape();
    }

    p.blendMode(p.BLEND);
  }
};
