export default {
  id: "minimalist-geometry",
  version: "1.0.0",
  name: "Minimalist Geometry",
  author: "Seedscape Studio",
  description: "Modernist Bauhaus and Swiss-grid geometric compositions balancing sharp forms with generous negative space.",
  category: "Geometry",
  tags: ["minimalist", "bauhaus", "geometric", "clean", "modern"],
  engine: "canvas2d",
  supportsTransparency: true,

  parameters: [
    {
      id: "shapeType",
      label: "Shape Motif",
      description: "Primary geometric vocabulary used across the composition.",
      type: "segmented",
      group: "Composition",
      options: [
        { value: "mixed", label: "Bauhaus" },
        { value: "circles", label: "Circles" },
        { value: "polygons", label: "Polygons" },
        { value: "lines", label: "Lines" }
      ],
      default: "mixed"
    },
    {
      id: "density",
      label: "Shape Density",
      description: "Number of grid divisions and geometric elements.",
      type: "slider",
      group: "Composition",
      min: 3,
      max: 16,
      step: 1,
      unit: "cols",
      default: 6
    },
    {
      id: "scale",
      label: "Element Scale",
      type: "slider",
      group: "Composition",
      min: 0.35,
      max: 1.45,
      step: 0.05,
      unit: "x",
      default: 0.92
    },
    {
      id: "spacing",
      label: "Cell Spacing",
      type: "slider",
      group: "Composition",
      min: 0,
      max: 0.4,
      step: 0.02,
      default: 0.1
    },
    {
      id: "rotation",
      label: "Global Rotation",
      type: "angle",
      group: "Transform",
      min: 0,
      max: 360,
      default: 0
    },
    {
      id: "symmetry",
      label: "Mirror Symmetry",
      type: "select",
      group: "Transform",
      options: [
        { value: "none", label: "Asymmetric" },
        { value: "horizontal", label: "Horizontal Mirror" },
        { value: "quad", label: "4-Way Quad" }
      ],
      default: "none"
    },
    {
      id: "strokeWidth",
      label: "Stroke Weight",
      type: "slider",
      group: "Style",
      min: 0,
      max: 12,
      step: 0.5,
      unit: "px",
      default: 2.5
    },
    {
      id: "showGrid",
      label: "Subtle Blueprint Grid",
      type: "boolean",
      group: "Style",
      default: true
    },
    {
      id: "palette",
      label: "Color Palette",
      type: "palette",
      group: "Colors",
      default: ["#FF5E5B", "#FFBE0B", "#00CECB", "#F7F4EA", "#2D3142"]
    },
    {
      id: "background",
      label: "Background Color",
      type: "color",
      group: "Colors",
      default: "#0E1018"
    }
  ],

  presets: [
    {
      name: "Bauhaus Midnight",
      seed: "bauhaus-88",
      params: {
        shapeType: "mixed",
        density: 6,
        scale: 0.92,
        spacing: 0.1,
        rotation: 0,
        symmetry: "none",
        strokeWidth: 2.5,
        showGrid: true,
        palette: ["#FF5E5B", "#FFBE0B", "#00CECB", "#F7F4EA", "#2D3142"],
        background: "#0E1018"
      }
    },
    {
      name: "Swiss Paper",
      seed: "swiss-1964",
      params: {
        shapeType: "circles",
        density: 5,
        scale: 1.0,
        spacing: 0.08,
        rotation: 0,
        symmetry: "horizontal",
        strokeWidth: 3.0,
        showGrid: true,
        palette: ["#E63946", "#1D3557", "#457B9D", "#F4A261"],
        background: "#F4F1EA"
      }
    },
    {
      name: "Obsidian Lines",
      seed: "mono-404",
      params: {
        shapeType: "lines",
        density: 9,
        scale: 1.05,
        spacing: 0.06,
        rotation: 45,
        symmetry: "quad",
        strokeWidth: 4.0,
        showGrid: false,
        palette: ["#E2E8F0", "#94A3B8", "#38BDF8", "#818CF8"],
        background: "#090B10"
      }
    }
  ],

  render({ ctx, width, height, params, random, utils, transparent }) {
    const unit = Math.min(width, height) / 1000;
    const cols = Math.max(2, Math.round(params.density ?? 6));
    const cellSize = Math.min(width, height) / cols;
    const rows = Math.ceil(height / cellSize);
    const actualCols = Math.ceil(width / cellSize);
    const scale = params.scale ?? 0.92;
    const spacing = params.spacing ?? 0.1;
    const strokeW = (params.strokeWidth ?? 2.5) * unit * 2.2;
    const palette = Array.isArray(params.palette) && params.palette.length > 0
      ? params.palette
      : ["#FF5E5B", "#FFBE0B", "#00CECB", "#F7F4EA"];
    const bg = params.background || "#0E1018";
    const shapeType = params.shapeType || "mixed";
    const symmetry = params.symmetry || "none";

    if (!transparent) {
      ctx.fillStyle = bg;
      ctx.fillRect(0, 0, width, height);
    }

    const offsetX = (width - actualCols * cellSize) * 0.5;
    const offsetY = (height - rows * cellSize) * 0.5;

    ctx.save();
    ctx.translate(width * 0.5, height * 0.5);
    ctx.rotate(((params.rotation || 0) * Math.PI) / 180);
    ctx.translate(-width * 0.5, -height * 0.5);

    if (params.showGrid) {
      ctx.strokeStyle = utils.rgbaString(palette[palette.length - 1], 0.12);
      ctx.lineWidth = Math.max(1, unit * 1.4);
      for (let c = -2; c <= actualCols + 2; c++) {
        const x = offsetX + c * cellSize;
        ctx.beginPath();
        ctx.moveTo(x, -height * 0.5);
        ctx.lineTo(x, height * 1.5);
        ctx.stroke();
      }
      for (let r = -2; r <= rows + 2; r++) {
        const y = offsetY + r * cellSize;
        ctx.beginPath();
        ctx.moveTo(-width * 0.5, y);
        ctx.lineTo(width * 1.5, y);
        ctx.stroke();
      }
    }

    // Pre-generate cell descriptors so symmetry mirrors cleanly
    const grid = [];
    for (let r = 0; r < rows; r++) {
      grid[r] = [];
      for (let c = 0; c < actualCols; c++) {
        grid[r][c] = {
          skip: random() < 0.24,
          color: palette[Math.floor(random() * palette.length)],
          accent: palette[Math.floor(random() * palette.length)],
          variant: Math.floor(random() * 5),
          quarterTurn: Math.floor(random() * 4),
          filled: random() > 0.22,
          sides: 3 + Math.floor(random() * 4)
        };
      }
    }

    const getCell = (r, c) => {
      let rr = r;
      let cc = c;
      if (symmetry === "horizontal" || symmetry === "quad") {
        cc = Math.min(c, actualCols - 1 - c);
      }
      if (symmetry === "quad") {
        rr = Math.min(r, rows - 1 - r);
      }
      return grid[Math.max(0, rr)][Math.max(0, cc)];
    };

    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < actualCols; c++) {
        const cell = getCell(r, c);
        if (cell.skip) continue;

        const pad = cellSize * spacing;
        const size = Math.max(4, (cellSize - pad * 2) * scale);
        const cx = offsetX + (c + 0.5) * cellSize;
        const cy = offsetY + (r + 0.5) * cellSize;

        ctx.save();
        ctx.translate(cx, cy);
        ctx.rotate((cell.quarterTurn * Math.PI) / 2);
        ctx.fillStyle = cell.color;
        ctx.strokeStyle = cell.accent;
        ctx.lineWidth = strokeW;
        ctx.lineCap = "round";

        const kind = shapeType === "mixed"
          ? ["circle", "quarterArc", "polygon", "halfCircle", "lines"][cell.variant]
          : shapeType;

        if (kind === "circles" || kind === "circle") {
          ctx.beginPath();
          ctx.arc(0, 0, size * 0.48, 0, Math.PI * 2);
          if (cell.filled) ctx.fill();
          if (strokeW > 0 && !cell.filled) ctx.stroke();
          if (cell.filled && cell.variant % 2 === 0) {
            ctx.fillStyle = cell.accent;
            ctx.beginPath();
            ctx.arc(0, 0, size * 0.2, 0, Math.PI * 2);
            ctx.fill();
          }
        } else if (kind === "quarterArc") {
          const half = size * 0.5;
          ctx.beginPath();
          ctx.moveTo(-half, -half);
          ctx.arc(-half, -half, size, 0, Math.PI * 0.5);
          ctx.closePath();
          if (cell.filled) ctx.fill();
          else if (strokeW > 0) ctx.stroke();
        } else if (kind === "halfCircle") {
          ctx.beginPath();
          ctx.arc(0, 0, size * 0.48, 0, Math.PI);
          ctx.closePath();
          if (cell.filled) ctx.fill();
          else if (strokeW > 0) ctx.stroke();
        } else if (kind === "polygons" || kind === "polygon") {
          const rad = size * 0.48;
          ctx.beginPath();
          for (let i = 0; i < cell.sides; i++) {
            const a = (i / cell.sides) * Math.PI * 2 - Math.PI / 2;
            const px = Math.cos(a) * rad;
            const py = Math.sin(a) * rad;
            if (i === 0) ctx.moveTo(px, py);
            else ctx.lineTo(px, py);
          }
          ctx.closePath();
          if (cell.filled) ctx.fill();
          if (strokeW > 0) ctx.stroke();
        } else {
          const count = 3 + (cell.variant % 3);
          const half = size * 0.48;
          ctx.strokeStyle = cell.color;
          ctx.lineWidth = Math.max(unit * 2.5, strokeW);
          for (let i = 0; i < count; i++) {
            const t = count === 1 ? 0 : -half + (i / (count - 1)) * size * 0.96;
            ctx.beginPath();
            ctx.moveTo(-half, t);
            ctx.lineTo(half, t);
            ctx.stroke();
          }
        }
        ctx.restore();
      }
    }
    ctx.restore();
  }
};
