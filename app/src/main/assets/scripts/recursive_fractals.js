export default {
  id: "recursive-fractals",
  version: "1.0.0",
  name: "Recursive Fractals",
  author: "Seedscape Studio",
  description: "Explore escape-time Julia and Mandelbrot sets alongside symmetrical recursive geometric mandalas.",
  category: "Mathematical",
  tags: ["fractal", "julia", "mandelbrot", "recursive", "math", "sacred"],
  engine: "canvas2d",
  supportsTransparency: false,

  parameters: [
    {
      id: "fractalType",
      label: "Fractal Family",
      type: "select",
      group: "Fractal",
      options: [
        { value: "julia", label: "Julia Set (Escape-Time)" },
        { value: "mandelbrot", label: "Mandelbrot Set" },
        { value: "burning_ship", label: "Burning Ship" },
        { value: "sacred_bloom", label: "Recursive Bloom (Geometric)" },
        { value: "fractal_tree", label: "Recursive Tree Canopy" }
      ],
      default: "julia"
    },
    {
      id: "iterations",
      label: "Iteration Count",
      type: "slider",
      group: "Fractal",
      min: 20,
      max: 140,
      step: 4,
      default: 68,
      visibleWhen: { param: "fractalType", in: ["julia", "mandelbrot", "burning_ship"] }
    },
    {
      id: "recursiveDepth",
      label: "Recursive Depth",
      type: "slider",
      group: "Fractal",
      min: 3,
      max: 9,
      step: 1,
      default: 6,
      visibleWhen: { param: "fractalType", in: ["sacred_bloom", "fractal_tree"] }
    },
    {
      id: "zoom",
      label: "Zoom Level",
      type: "slider",
      group: "Camera",
      min: 0.5,
      max: 6.0,
      step: 0.1,
      unit: "x",
      default: 1.35
    },
    {
      id: "center",
      label: "Center Position",
      description: "Drag to pan the focal point of the fractal.",
      type: "position",
      group: "Camera",
      min: -1.0,
      max: 1.0,
      default: { x: 0.0, y: 0.0 }
    },
    {
      id: "rotation",
      label: "Rotation",
      type: "angle",
      group: "Camera",
      min: 0,
      max: 360,
      default: 18
    },
    {
      id: "symmetry",
      label: "Rotational Symmetry",
      type: "slider",
      group: "Geometry",
      min: 2,
      max: 12,
      step: 1,
      default: 6,
      visibleWhen: { param: "fractalType", in: ["sacred_bloom"] }
    },
    {
      id: "colorMap",
      label: "Color Mapping",
      type: "gradient",
      group: "Colors",
      default: [
        { pos: 0.0, color: "#070815" },
        { pos: 0.35, color: "#3A0CA3" },
        { pos: 0.68, color: "#F72585" },
        { pos: 0.9, color: "#4CC9F0" },
        { pos: 1.0, color: "#FFFFFF" }
      ]
    }
  ],

  presets: [
    {
      name: "Electric Julia",
      seed: "julia-137",
      params: {
        fractalType: "julia",
        iterations: 72,
        recursiveDepth: 6,
        zoom: 1.35,
        center: { x: 0.0, y: 0.0 },
        rotation: 18,
        symmetry: 6,
        colorMap: [
          { pos: 0.0, color: "#070815" },
          { pos: 0.35, color: "#3A0CA3" },
          { pos: 0.68, color: "#F72585" },
          { pos: 0.9, color: "#4CC9F0" },
          { pos: 1.0, color: "#FFFFFF" }
        ]
      }
    },
    {
      name: "Golden Mandelbrot",
      seed: "mandel-777",
      params: {
        fractalType: "mandelbrot",
        iterations: 88,
        recursiveDepth: 6,
        zoom: 1.9,
        center: { x: -0.45, y: 0.15 },
        rotation: 0,
        symmetry: 6,
        colorMap: [
          { pos: 0.0, color: "#0B090A" },
          { pos: 0.4, color: "#660708" },
          { pos: 0.72, color: "#E5383B" },
          { pos: 0.92, color: "#FFB703" },
          { pos: 1.0, color: "#FFF3B0" }
        ]
      }
    },
    {
      name: "Sacred Bloom",
      seed: "bloom-108",
      params: {
        fractalType: "sacred_bloom",
        iterations: 68,
        recursiveDepth: 6,
        zoom: 1.15,
        center: { x: 0.0, y: 0.0 },
        rotation: 0,
        symmetry: 8,
        colorMap: [
          { pos: 0.0, color: "#080E1A" },
          { pos: 0.4, color: "#0E7490" },
          { pos: 0.75, color: "#38BDF8" },
          { pos: 1.0, color: "#FDE047" }
        ]
      }
    }
  ],

  render({ ctx, width, height, params, random, utils }) {
    const type = params.fractalType || "julia";
    const stops = Array.isArray(params.colorMap) && params.colorMap.length > 0
      ? params.colorMap
      : [
          { pos: 0.0, color: "#070815" },
          { pos: 0.5, color: "#F72585" },
          { pos: 1.0, color: "#4CC9F0" }
        ];
    const center = params.center && typeof params.center === "object"
      ? { x: Number(params.center.x) || 0, y: Number(params.center.y) || 0 }
      : { x: 0, y: 0 };
    const zoom = Math.max(0.25, params.zoom ?? 1.35);
    const rotRad = ((params.rotation ?? 0) * Math.PI) / 180;

    if (type === "sacred_bloom" || type === "fractal_tree") {
      // Geometric recursive fractal renderer
      ctx.fillStyle = stops[0].color || "#070815";
      ctx.fillRect(0, 0, width, height);

      const unit = Math.min(width, height) / 1000;
      const depth = Math.max(2, Math.min(9, Math.round(params.recursiveDepth ?? 6)));

      ctx.save();
      ctx.translate(width * (0.5 + center.x * 0.35), height * (0.5 + center.y * 0.35));
      ctx.rotate(rotRad);
      ctx.scale(zoom, zoom);

      if (type === "sacred_bloom") {
        const sym = Math.max(2, Math.min(12, Math.round(params.symmetry ?? 6)));
        const baseR = Math.min(width, height) * 0.22;
        const twist = (random() - 0.5) * 0.7;

        function drawBloom(r, level, maxLevel) {
          if (level <= 0 || r < 2 * unit) return;
          const t = 1 - level / maxLevel;
          const col = utils.sampleGradient(stops, 0.2 + t * 0.8);
          ctx.strokeStyle = utils.rgbaString(col, 0.45 + t * 0.45);
          ctx.lineWidth = Math.max(0.8, (level * 0.9) * unit);

          ctx.beginPath();
          ctx.arc(0, 0, r, 0, Math.PI * 2);
          ctx.stroke();

          if (level > 1) {
            const branches = level === maxLevel ? sym : 3;
            for (let i = 0; i < branches; i++) {
              const a = (i / branches) * Math.PI * 2 + twist * level;
              ctx.save();
              ctx.translate(Math.cos(a) * r, Math.sin(a) * r);
              ctx.rotate(a);
              drawBloom(r * 0.52, level - 1, maxLevel);
              ctx.restore();
            }
          }
        }
        drawBloom(baseR, Math.min(depth, 6), Math.min(depth, 6));
      } else {
        // Recursive Fractal Tree Canopy
        const baseLen = Math.min(width, height) * 0.22;
        const spread = 0.36 + random() * 0.25;
        ctx.translate(0, Math.min(width, height) * 0.34);

        function branch(len, level, maxLevel) {
          if (level <= 0 || len < 2 * unit) return;
          const t = 1 - level / maxLevel;
          ctx.strokeStyle = utils.sampleGradient(stops, 0.15 + t * 0.85);
          ctx.lineWidth = Math.max(1, Math.pow(level, 1.25) * unit * 1.1);
          ctx.lineCap = "round";
          ctx.beginPath();
          ctx.moveTo(0, 0);
          ctx.lineTo(0, -len);
          ctx.stroke();

          ctx.translate(0, -len);
          const jitter = (random() - 0.5) * 0.12;
          ctx.save();
          ctx.rotate(spread + jitter);
          branch(len * 0.72, level - 1, maxLevel);
          ctx.restore();

          ctx.save();
          ctx.rotate(-spread + jitter);
          branch(len * 0.72, level - 1, maxLevel);
          ctx.restore();
        }
        branch(baseLen, Math.min(depth + 2, 10), Math.min(depth + 2, 10));
      }
      ctx.restore();
      return;
    }

    // Escape-time fractal renderer (Julia / Mandelbrot / Burning Ship)
    const maxIter = Math.max(16, Math.min(180, Math.round(params.iterations ?? 68)));
    const lutSize = 512;
    const lut = new Uint8Array(lutSize * 3);
    for (let i = 0; i < lutSize; i++) {
      const rgb = utils.hexToRgb(utils.sampleGradient(stops, i / (lutSize - 1)));
      lut[i * 3] = rgb.r;
      lut[i * 3 + 1] = rgb.g;
      lut[i * 3 + 2] = rgb.b;
    }

    // Seed-derived aesthetic Julia constant on the cardioid boundary
    const juliaSeeds = [
      [-0.745, 0.186],
      [-0.4, 0.6],
      [0.285, 0.01],
      [-0.8, 0.156],
      [-0.7269, 0.1889],
      [-0.123, 0.745]
    ];
    const baseJ = juliaSeeds[Math.floor(random() * juliaSeeds.length)];
    const cReJ = baseJ[0] + (random() - 0.5) * 0.06;
    const cImJ = baseJ[1] + (random() - 0.5) * 0.06;

    const img = ctx.createImageData(width, height);
    const data = img.data;
    const cosR = Math.cos(rotRad);
    const sinR = Math.sin(rotRad);
    const scale = 2.6 / (Math.min(width, height) * zoom);
    const halfW = width * 0.5;
    const halfH = height * 0.5;
    const panX = center.x * 1.4 + (type === "mandelbrot" ? -0.5 : 0);
    const panY = center.y * 1.4 + (type === "burning_ship" ? -0.4 : 0);
    const step = width > 1400 ? 2 : 1;

    for (let y = 0; y < height; y += step) {
      const dy0 = (y - halfH) * scale;
      for (let x = 0; x < width; x += step) {
        const dx0 = (x - halfW) * scale;
        const rx = dx0 * cosR - dy0 * sinR + panX;
        const ry = dx0 * sinR + dy0 * cosR + panY;

        let zx, zy, cx, cy;
        if (type === "julia") {
          zx = rx; zy = ry; cx = cReJ; cy = cImJ;
        } else {
          zx = 0; zy = 0; cx = rx; cy = ry;
        }

        let iter = 0;
        let zx2 = zx * zx;
        let zy2 = zy * zy;
        while (zx2 + zy2 <= 16.0 && iter < maxIter) {
          if (type === "burning_ship") {
            zy = Math.abs(2.0 * zx * zy) + cy;
            zx = zx2 - zy2 + cx;
          } else {
            zy = 2.0 * zx * zy + cy;
            zx = zx2 - zy2 + cx;
          }
          zx2 = zx * zx;
          zy2 = zy * zy;
          iter++;
        }

        let r = lut[0], g = lut[1], b = lut[2];
        if (iter < maxIter) {
          const logZn = Math.log(zx2 + zy2) * 0.5;
          const nu = Math.log(Math.max(1e-6, logZn / Math.LN2)) / Math.LN2;
          const smoothIter = Math.max(0, iter + 1 - nu);
          const norm = utils.clamp(Math.pow(smoothIter / maxIter, 0.72), 0, 1);
          const idx = Math.min(lutSize - 1, Math.floor(norm * (lutSize - 1))) * 3;
          r = lut[idx]; g = lut[idx + 1]; b = lut[idx + 2];
        }

        for (let py = 0; py < step && y + py < height; py++) {
          for (let px = 0; px < step && x + px < width; px++) {
            const pIdx = ((y + py) * width + (x + px)) * 4;
            data[pIdx] = r;
            data[pIdx + 1] = g;
            data[pIdx + 2] = b;
            data[pIdx + 3] = 255;
          }
        }
      }
    }
    ctx.putImageData(img, 0, 0);
  }
};
