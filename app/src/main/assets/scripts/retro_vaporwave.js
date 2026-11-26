export default {
  id: "retro-vaporwave",
  version: "1.0.0",
  name: "Retro Vaporwave",
  author: "Seedscape Studio",
  description: "Synthwave 1980s horizon featuring a glowing sliced sunset, neon perspective grid, cyber peaks, and analog CRT scanlines.",
  category: "Retro",
  tags: ["vaporwave", "synthwave", "neon", "80s", "outrun", "cyber"],
  engine: "canvas2d",
  supportsTransparency: false,

  parameters: [
    {
      id: "horizon",
      label: "Horizon Position",
      type: "slider",
      group: "Scene",
      min: 0.35,
      max: 0.72,
      step: 0.01,
      default: 0.56
    },
    {
      id: "sunsetSize",
      label: "Sunset Diameter",
      type: "slider",
      group: "Scene",
      min: 0.14,
      max: 0.55,
      step: 0.01,
      default: 0.34
    },
    {
      id: "gridDensity",
      label: "Grid Density",
      type: "slider",
      group: "Grid",
      min: 6,
      max: 32,
      step: 1,
      default: 16
    },
    {
      id: "perspectiveDepth",
      label: "Perspective Depth",
      type: "slider",
      group: "Grid",
      min: 1.2,
      max: 4.5,
      step: 0.1,
      default: 2.4
    },
    {
      id: "neonIntensity",
      label: "Neon Intensity",
      type: "slider",
      group: "Effects",
      min: 0.2,
      max: 1.5,
      step: 0.05,
      default: 1.0
    },
    {
      id: "glowIntensity",
      label: "Atmosphere Glow",
      type: "slider",
      group: "Effects",
      min: 0.0,
      max: 1.5,
      step: 0.05,
      default: 0.9
    },
    {
      id: "scanlines",
      label: "CRT Scanlines",
      type: "slider",
      group: "Effects",
      min: 0.0,
      max: 0.65,
      step: 0.02,
      default: 0.22
    },
    {
      id: "showMountains",
      label: "Neon Mountain Range",
      type: "boolean",
      group: "Scene",
      default: true
    },
    {
      id: "palette",
      label: "Neon Palette",
      type: "palette",
      group: "Colors",
      default: ["#0A031E", "#2D0B59", "#FF2A85", "#FFB800", "#00F5D4"]
    }
  ],

  presets: [
    {
      name: "Miami 1984",
      seed: "miami-84",
      params: {
        horizon: 0.56,
        sunsetSize: 0.34,
        gridDensity: 16,
        perspectiveDepth: 2.4,
        neonIntensity: 1.0,
        glowIntensity: 0.9,
        scanlines: 0.22,
        showMountains: true,
        palette: ["#0A031E", "#2D0B59", "#FF2A85", "#FFB800", "#00F5D4"]
      }
    },
    {
      name: "Cyber Tokyo",
      seed: "neo-tokyo-2099",
      params: {
        horizon: 0.6,
        sunsetSize: 0.3,
        gridDensity: 22,
        perspectiveDepth: 3.1,
        neonIntensity: 1.25,
        glowIntensity: 1.1,
        scanlines: 0.3,
        showMountains: true,
        palette: ["#050714", "#101B47", "#00E5FF", "#FF2E93", "#A855F7"]
      }
    },
    {
      name: "Solar Outrun",
      seed: "outrun-55",
      params: {
        horizon: 0.52,
        sunsetSize: 0.42,
        gridDensity: 14,
        perspectiveDepth: 2.0,
        neonIntensity: 0.95,
        glowIntensity: 1.2,
        scanlines: 0.14,
        showMountains: true,
        palette: ["#120416", "#4A0E3C", "#FF4D00", "#FFE600", "#FF00A8"]
      }
    }
  ],

  render({ ctx, width, height, params, random, utils }) {
    const unit = Math.min(width, height) / 1000;
    const palette = Array.isArray(params.palette) && params.palette.length >= 5
      ? params.palette
      : ["#0A031E", "#2D0B59", "#FF2A85", "#FFB800", "#00F5D4"];

    const skyTop = palette[0];
    const skyMid = palette[1];
    const sunBottom = palette[2];
    const sunTop = palette[3];
    const gridNeon = palette[4];

    const horizonY = height * (params.horizon ?? 0.56);
    const sunRadius = Math.min(width, height) * (params.sunsetSize ?? 0.34) * 0.5;
    const glowAmt = params.glowIntensity ?? 0.9;
    const neonAmt = params.neonIntensity ?? 1.0;

    // 1. Sky gradient
    const skyGrad = ctx.createLinearGradient(0, 0, 0, horizonY);
    skyGrad.addColorStop(0, skyTop);
    skyGrad.addColorStop(0.65, skyMid);
    skyGrad.addColorStop(1, sunBottom);
    ctx.fillStyle = skyGrad;
    ctx.fillRect(0, 0, width, horizonY + 2);

    // 2. Deterministic starfield
    const starCount = 140;
    for (let i = 0; i < starCount; i++) {
      const sx = random() * width;
      const sy = random() * horizonY * 0.85;
      const sr = (0.7 + random() * 1.9) * unit;
      const alpha = 0.25 + random() * 0.75;
      ctx.fillStyle = `rgba(255,255,255,${alpha.toFixed(2)})`;
      ctx.beginPath();
      ctx.arc(sx, sy, sr, 0, Math.PI * 2);
      ctx.fill();
    }

    // 3. Atmospheric sunset halo
    const sunX = width * 0.5;
    const sunY = horizonY - sunRadius * 0.35;
    if (glowAmt > 0) {
      const halo = ctx.createRadialGradient(sunX, sunY, sunRadius * 0.4, sunX, sunY, sunRadius * 2.6);
      halo.addColorStop(0, utils.rgbaString(sunTop, 0.45 * glowAmt));
      halo.addColorStop(0.45, utils.rgbaString(sunBottom, 0.28 * glowAmt));
      halo.addColorStop(1, "rgba(0,0,0,0)");
      ctx.fillStyle = halo;
      ctx.fillRect(0, 0, width, horizonY);
    }

    // 4. Retro sliced sunset disc
    ctx.save();
    ctx.beginPath();
    ctx.arc(sunX, sunY, sunRadius, 0, Math.PI * 2);
    ctx.clip();

    const sunGrad = ctx.createLinearGradient(sunX, sunY - sunRadius, sunX, sunY + sunRadius);
    sunGrad.addColorStop(0, sunTop);
    sunGrad.addColorStop(0.55, utils.lerpColor(sunTop, sunBottom, 0.55));
    sunGrad.addColorStop(1, sunBottom);
    ctx.fillStyle = sunGrad;
    ctx.fillRect(sunX - sunRadius, sunY - sunRadius, sunRadius * 2, sunRadius * 2);

    // Horizontal synthwave cutouts in lower half of sun
    ctx.fillStyle = skyMid;
    const sliceCount = 7;
    for (let i = 0; i < sliceCount; i++) {
      const t = i / sliceCount;
      const sy = sunY + sunRadius * (0.08 + t * 0.88);
      const sh = sunRadius * (0.025 + t * 0.075);
      ctx.fillRect(sunX - sunRadius - 2, sy, sunRadius * 2 + 4, sh);
    }
    ctx.restore();

    // 5. Mountain silhouettes
    if (params.showMountains !== false) {
      const peaks = 18;
      const pts = [];
      for (let i = 0; i <= peaks; i++) {
        const px = (i / peaks) * width;
        const distFromCenter = Math.abs(i / peaks - 0.5) * 2;
        const peakHeight = (0.05 + distFromCenter * 0.16) * height * (0.45 + random() * 0.9);
        pts.push({ x: px, y: horizonY - peakHeight });
      }
      ctx.beginPath();
      ctx.moveTo(0, horizonY);
      for (const pt of pts) ctx.lineTo(pt.x, pt.y);
      ctx.lineTo(width, horizonY);
      ctx.closePath();
      ctx.fillStyle = skyTop;
      ctx.fill();

      ctx.strokeStyle = utils.rgbaString(sunBottom, 0.85 * Math.min(1, neonAmt));
      ctx.lineWidth = Math.max(1.5, 2.2 * unit);
      ctx.stroke();
    }

    // 6. Ground plane
    const groundGrad = ctx.createLinearGradient(0, horizonY, 0, height);
    groundGrad.addColorStop(0, skyMid);
    groundGrad.addColorStop(0.25, skyTop);
    groundGrad.addColorStop(1, "#04020B");
    ctx.fillStyle = groundGrad;
    ctx.fillRect(0, horizonY, width, height - horizonY);

    // 7. Neon perspective grid
    const density = Math.max(4, Math.round(params.gridDensity ?? 16));
    const depth = params.perspectiveDepth ?? 2.4;
    const groundH = height - horizonY;

    ctx.save();
    ctx.beginPath();
    ctx.rect(0, horizonY, width, groundH);
    ctx.clip();

    // Glow pass + core crisp line pass
    const passes = glowAmt > 0.05
      ? [
          { w: 5.5 * unit * neonAmt, a: 0.25 * glowAmt },
          { w: 1.8 * unit * Math.max(0.7, neonAmt), a: 0.92 * Math.min(1, neonAmt) }
        ]
      : [{ w: 1.8 * unit, a: 0.9 }];

    for (const pass of passes) {
      ctx.strokeStyle = utils.rgbaString(gridNeon, utils.clamp(pass.a, 0, 1));
      ctx.lineWidth = Math.max(1, pass.w);

      // Horizontal depth-foreshortened lines
      for (let i = 1; i <= density; i++) {
        const t = i / density;
        const y = horizonY + Math.pow(t, depth) * groundH;
        ctx.beginPath();
        ctx.moveTo(0, y);
        ctx.lineTo(width, y);
        ctx.stroke();
      }

      // Radiating vertical perspective lines
      const vLines = density * 2;
      for (let i = -vLines; i <= vLines; i++) {
        const spread = (i / (density * 0.5)) * width * 1.4;
        ctx.beginPath();
        ctx.moveTo(width * 0.5, horizonY);
        ctx.lineTo(width * 0.5 + spread, height);
        ctx.stroke();
      }
    }
    ctx.restore();

    // Glowing horizon seam
    const seamGrad = ctx.createLinearGradient(0, horizonY - 14 * unit, 0, horizonY + 14 * unit);
    seamGrad.addColorStop(0, "rgba(0,0,0,0)");
    seamGrad.addColorStop(0.5, utils.rgbaString(gridNeon, 0.85 * Math.min(1, neonAmt)));
    seamGrad.addColorStop(1, "rgba(0,0,0,0)");
    ctx.fillStyle = seamGrad;
    ctx.fillRect(0, horizonY - 14 * unit, width, 28 * unit);

    // 8. Analog CRT scanlines
    const scan = params.scanlines ?? 0.22;
    if (scan > 0.01) {
      const gap = Math.max(3, Math.round(4 * unit));
      ctx.fillStyle = `rgba(0,0,0,${utils.clamp(scan, 0, 0.7).toFixed(3)})`;
      for (let y = 0; y < height; y += gap) {
        ctx.fillRect(0, y, width, Math.max(1, Math.round(gap * 0.45)));
      }
    }
  }
};
