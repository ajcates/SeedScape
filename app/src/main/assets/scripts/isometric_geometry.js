export default {
  id: "isometric-geometry",
  version: "1.0.0",
  name: "Isometric Geometry",
  author: "Seedscape Studio",
  description: "Architectural 3D-projected isometric monoliths with directional lighting, crisp shading, and procedural skyline rhythms built with p5.js.",
  category: "Isometric",
  tags: ["isometric", "3d", "architecture", "blocks", "p5", "geometric"],
  engine: "p5",
  supportsTransparency: true,

  parameters: [
    {
      id: "gridSize",
      label: "Grid Resolution",
      type: "slider",
      group: "Structure",
      min: 4,
      max: 14,
      step: 1,
      default: 8
    },
    {
      id: "density",
      label: "Block Density",
      type: "slider",
      group: "Structure",
      min: 0.25,
      max: 1.0,
      step: 0.05,
      default: 0.82
    },
    {
      id: "heightRange",
      label: "Monolith Height Range",
      description: "Minimum and maximum extruded block elevation.",
      type: "range",
      group: "Structure",
      min: 0.2,
      max: 4.0,
      step: 0.1,
      default: [0.5, 2.4]
    },
    {
      id: "spacing",
      label: "Block Spacing",
      type: "slider",
      group: "Structure",
      min: 0.0,
      max: 0.35,
      step: 0.02,
      default: 0.08
    },
    {
      id: "randomness",
      label: "Composition Randomness",
      type: "slider",
      group: "Structure",
      min: 0.0,
      max: 1.0,
      step: 0.05,
      default: 0.55
    },
    {
      id: "lightAngle",
      label: "Lighting Direction",
      type: "angle",
      group: "Lighting",
      min: 0,
      max: 360,
      default: 135
    },
    {
      id: "shadowIntensity",
      label: "Shadow Contrast",
      type: "slider",
      group: "Lighting",
      min: 0.1,
      max: 0.85,
      step: 0.05,
      default: 0.45
    },
    {
      id: "palette",
      label: "Architecture Palette",
      type: "palette",
      group: "Colors",
      default: ["#FF6B6B", "#FFD93D", "#6BCB77", "#4D96FF", "#A66CFF"]
    },
    {
      id: "background",
      label: "Backdrop Color",
      type: "color",
      group: "Colors",
      default: "#0D111A"
    }
  ],

  presets: [
    {
      name: "Chromatic Metropolis",
      seed: "iso-city-42",
      params: {
        gridSize: 8,
        density: 0.82,
        heightRange: [0.5, 2.4],
        spacing: 0.08,
        randomness: 0.55,
        lightAngle: 135,
        shadowIntensity: 0.45,
        palette: ["#FF6B6B", "#FFD93D", "#6BCB77", "#4D96FF", "#A66CFF"],
        background: "#0D111A"
      }
    },
    {
      name: "Terracotta Plaza",
      seed: "terra-204",
      params: {
        gridSize: 7,
        density: 0.78,
        heightRange: [0.4, 2.8],
        spacing: 0.1,
        randomness: 0.4,
        lightAngle: 60,
        shadowIntensity: 0.5,
        palette: ["#E07A5F", "#F2CC8F", "#81B29A", "#F4F1DE", "#3D405B"],
        background: "#1A1B26"
      }
    },
    {
      name: "Obsidian Vault",
      seed: "vault-99",
      params: {
        gridSize: 10,
        density: 0.9,
        heightRange: [0.3, 3.2],
        spacing: 0.06,
        randomness: 0.7,
        lightAngle: 225,
        shadowIntensity: 0.65,
        palette: ["#1E293B", "#334155", "#0EA5E9", "#6366F1", "#E2E8F0"],
        background: "#06080E"
      }
    }
  ],

  render({ p, width, height, params, utils, transparent }) {
    const bg = params.background || "#0D111A";
    if (!transparent) {
      p.background(bg);
    } else {
      p.clear();
    }

    const n = Math.max(3, Math.round(params.gridSize ?? 8));
    const density = params.density ?? 0.82;
    const hRange = Array.isArray(params.heightRange) && params.heightRange.length >= 2
      ? params.heightRange
      : [0.5, 2.4];
    const minH = Number(hRange[0]) || 0.4;
    const maxH = Math.max(minH + 0.1, Number(hRange[1]) || 2.4);
    const spacing = params.spacing ?? 0.08;
    const randomness = params.randomness ?? 0.55;
    const shadow = params.shadowIntensity ?? 0.45;
    const palette = Array.isArray(params.palette) && params.palette.length > 0
      ? params.palette
      : ["#FF6B6B", "#FFD93D", "#4D96FF", "#A66CFF"];

    // Directional light modulation between left and right faces
    const lightRad = p.radians(params.lightAngle ?? 135);
    const lightSide = Math.cos(lightRad); // -1..1
    const leftShade = p.constrain(1 - shadow * (0.45 + lightSide * 0.4), 0.18, 1.1);
    const rightShade = p.constrain(1 - shadow * (0.45 - lightSide * 0.4), 0.18, 1.1);
    const topBoost = 1.12;

    const tileW = (Math.min(width, height) * 0.92) / n;
    const tileH = tileW * 0.56;
    const scaleFactor = 1 - spacing;

    const originX = width * 0.5;
    const originY = height * 0.5 - n * tileH * 0.25;

    function shadeHex(hex, mult) {
      const { r, g, b } = utils.hexToRgb(hex);
      return p.color(
        p.constrain(r * mult, 0, 255),
        p.constrain(g * mult, 0, 255),
        p.constrain(b * mult, 0, 255)
      );
    }

    function drawIsoBox(cx, cy, w, h, zHeight, baseHex) {
      const hw = w * 0.5;
      const hh = h * 0.5;

      // Ground contact shadow
      p.noStroke();
      p.fill(0, 0, 0, Math.round(90 * shadow));
      const sx = lightSide * zHeight * 0.28;
      const sy = Math.abs(Math.sin(lightRad)) * zHeight * 0.14;
      p.quad(
        cx + sx, cy + hh + sy,
        cx + hw + sx, cy + sy,
        cx + sx, cy - hh + sy,
        cx - hw + sx, cy + sy
      );

      // Left face
      p.fill(shadeHex(baseHex, leftShade));
      p.stroke(shadeHex(baseHex, leftShade * 0.85));
      p.strokeWeight(Math.max(0.8, width / 1200));
      p.quad(
        cx - hw, cy - zHeight,
        cx, cy + hh - zHeight,
        cx, cy + hh,
        cx - hw, cy
      );

      // Right face
      p.fill(shadeHex(baseHex, rightShade));
      p.stroke(shadeHex(baseHex, rightShade * 0.85));
      p.quad(
        cx + hw, cy - zHeight,
        cx, cy + hh - zHeight,
        cx, cy + hh,
        cx + hw, cy
      );

      // Top face
      p.fill(shadeHex(baseHex, topBoost));
      p.stroke(shadeHex(baseHex, 1.25));
      p.quad(
        cx, cy - hh - zHeight,
        cx + hw, cy - zHeight,
        cx, cy + hh - zHeight,
        cx - hw, cy - zHeight
      );
    }

    // Painter's algorithm back-to-front traversal
    const span = n + 2;
    for (let gy = -2; gy < span; gy++) {
      for (let gx = -2; gx < span; gx++) {
        if (p.random() > density) continue;

        const isoX = originX + (gx - gy) * (tileW * 0.5);
        const isoY = originY + (gx + gy) * (tileH * 0.5);

        // Skip blocks well outside viewport
        if (isoX < -tileW * 2 || isoX > width + tileW * 2) continue;
        if (isoY < -tileH * 3 || isoY > height + tileH * 5) continue;

        const nVal = p.noise(gx * 0.32 + 10, gy * 0.32 + 10);
        const hNorm = p.lerp(nVal, p.random(), randomness);
        const zH = p.lerp(minH, maxH, hNorm) * tileW * 0.72;

        const palIdx = Math.floor(
          p.constrain(p.lerp(nVal, p.random(), randomness * 0.85), 0, 0.999) * palette.length
        );
        drawIsoBox(isoX, isoY, tileW * scaleFactor, tileH * scaleFactor, zH, palette[palIdx]);
      }
    }
  }
};
