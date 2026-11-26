/**
 * Seedscape Isolated JavaScript Wallpaper Execution Sandbox
 * Supports Canvas 2D and p5.js instance-mode scripts with deterministic seeding,
 * console capture, strict API sandboxing, and chunked high-res bitmap transfer.
 */
(function () {
  "use strict";

  const CHUNK_SIZE = 262144; // 256 KB per bridge chunk for safe 4K/8K transfer

  function sendBridge(method, payload) {
    if (window.SeedscapeBridge && typeof window.SeedscapeBridge[method] === "function") {
      window.SeedscapeBridge[method](payload);
    }
  }

  // Deterministic math, noise, and color helpers exposed to scripts
  function hexToRgb(hex) {
    if (typeof hex !== "string") return { r: 255, g: 255, b: 255 };
    const clean = hex.replace("#", "").trim();
    if (clean.length === 3) {
      return {
        r: parseInt(clean[0] + clean[0], 16),
        g: parseInt(clean[1] + clean[1], 16),
        b: parseInt(clean[2] + clean[2], 16)
      };
    }
    if (clean.length >= 6) {
      return {
        r: parseInt(clean.slice(0, 2), 16) || 0,
        g: parseInt(clean.slice(2, 4), 16) || 0,
        b: parseInt(clean.slice(4, 6), 16) || 0
      };
    }
    return { r: 255, g: 255, b: 255 };
  }

  function rgbToHex(r, g, b) {
    const toH = (n) => Math.max(0, Math.min(255, Math.round(n))).toString(16).padStart(2, "0");
    return "#" + toH(r) + toH(g) + toH(b);
  }

  function rgbaString(hex, alpha) {
    const { r, g, b } = hexToRgb(hex);
    return `rgba(${r},${g},${b},${Math.max(0, Math.min(1, alpha))})`;
  }

  function lerp(a, b, t) {
    return a + (b - a) * t;
  }

  function clamp(v, min, max) {
    return Math.max(min, Math.min(max, v));
  }

  function mapRange(v, inMin, inMax, outMin, outMax) {
    if (inMax === inMin) return outMin;
    return outMin + ((v - inMin) / (inMax - inMin)) * (outMax - outMin);
  }

  function smoothstep(edge0, edge1, x) {
    const t = clamp((x - edge0) / (edge1 - edge0), 0, 1);
    return t * t * (3 - 2 * t);
  }

  function lerpHexColor(hex1, hex2, t) {
    const c1 = hexToRgb(hex1);
    const c2 = hexToRgb(hex2);
    const k = clamp(t, 0, 1);
    return rgbToHex(lerp(c1.r, c2.r, k), lerp(c1.g, c2.g, k), lerp(c1.b, c2.b, k));
  }

  function samplePalette(palette, t) {
    if (!Array.isArray(palette) || palette.length === 0) return "#6366F1";
    if (palette.length === 1) return palette[0];
    const clamped = clamp(t, 0, 1);
    const scaled = clamped * (palette.length - 1);
    const idx = Math.floor(scaled);
    const next = Math.min(palette.length - 1, idx + 1);
    return lerpHexColor(palette[idx], palette[next], scaled - idx);
  }

  function sampleGradient(stops, t) {
    if (!Array.isArray(stops) || stops.length === 0) return "#6366F1";
    if (typeof stops[0] === "string") return samplePalette(stops, t);
    const sorted = stops.slice().sort((a, b) => (a.pos || 0) - (b.pos || 0));
    const k = clamp(t, 0, 1);
    if (k <= (sorted[0].pos || 0)) return sorted[0].color || "#000000";
    if (k >= (sorted[sorted.length - 1].pos || 1)) return sorted[sorted.length - 1].color || "#FFFFFF";
    for (let i = 0; i < sorted.length - 1; i++) {
      const a = sorted[i];
      const b = sorted[i + 1];
      if (k >= a.pos && k <= b.pos) {
        const span = Math.max(0.0001, b.pos - a.pos);
        return lerpHexColor(a.color, b.color, (k - a.pos) / span);
      }
    }
    return sorted[sorted.length - 1].color;
  }

  const sharedUtils = Object.freeze({
    hexToRgb,
    rgbToHex,
    rgbaString,
    lerp,
    clamp,
    map: mapRange,
    smoothstep,
    lerpColor: lerpHexColor,
    samplePalette,
    sampleGradient
  });

  /**
   * Transform ESM `export default { ... }` or CommonJS `module.exports = ...`
   * into a function returning the plugin object inside an isolated scope.
   */
  function compilePluginModule(sourceCode) {
    if (typeof sourceCode !== "string" || !sourceCode.trim()) {
      throw new Error("Script source code is empty.");
    }

    // Rewrite `export default` to `return` cleanly while keeping helper declarations intact
    let transformed = sourceCode.replace(/\bexport\s+default\s+/g, "const __seedscape_export__ = ");
    const hasExportDefault = transformed !== sourceCode;

    const wrappedBody = hasExportDefault
      ? `"use strict";\n${transformed}\nreturn __seedscape_export__;`
      : `"use strict";\nconst module = { exports: {} };\nconst exports = module.exports;\n${transformed}\nreturn module.exports;`;

    // Shadow sensitive globals so untrusted scripts cannot access WebView bridge, DOM, network, or storage
    const sandboxArgNames = [
      "window",
      "document",
      "globalThis",
      "self",
      "fetch",
      "XMLHttpRequest",
      "WebSocket",
      "EventSource",
      "localStorage",
      "sessionStorage",
      "indexedDB",
      "navigator",
      "location",
      "history",
      "SeedscapeBridge",
      "alert",
      "confirm",
      "prompt",
      "open",
      "console",
      "p5"
    ];

    const factory = new Function(...sandboxArgNames, wrappedBody);
    return function instantiate(safeConsole) {
      const plugin = factory(
        undefined, // window
        undefined, // document
        undefined, // globalThis
        undefined, // self
        undefined, // fetch
        undefined, // XMLHttpRequest
        undefined, // WebSocket
        undefined, // EventSource
        undefined, // localStorage
        undefined, // sessionStorage
        undefined, // indexedDB
        undefined, // navigator
        undefined, // location
        undefined, // history
        undefined, // SeedscapeBridge
        undefined, // alert
        undefined, // confirm
        undefined, // prompt
        undefined, // open
        safeConsole,
        Object.freeze({ Vector: window.p5.Vector, Color: window.p5.Color })
      );
      if (!plugin || typeof plugin !== "object") {
        throw new Error("Script must export a default plugin object.");
      }
      return plugin;
    };
  }

  function makeSafeConsole(logs) {
    const push = (level, args) => {
      if (logs.length >= 100) return;
      const msg = Array.from(args)
        .map((a) => {
          if (typeof a === "string") return a;
          try { return JSON.stringify(a); } catch (_) { return String(a); }
        })
        .join(" ");
      logs.push({ level, message: msg.slice(0, 500) });
    };
    return Object.freeze({
      log: (...a) => push("INFO", a),
      info: (...a) => push("INFO", a),
      warn: (...a) => push("WARN", a),
      error: (...a) => push("ERROR", a)
    });
  }

  /**
   * Inspect a script's metadata, parameter schema, and presets without rendering.
   */
  window.__seedscapeInspect = function (requestId, sourceCode) {
    const logs = [];
    const safeConsole = makeSafeConsole(logs);
    try {
      const instantiate = compilePluginModule(sourceCode);
      const plugin = instantiate(safeConsole);
      const result = {
        requestId,
        ok: true,
        metadata: {
          id: plugin.id || "",
          version: plugin.version || "1.0.0",
          name: plugin.name || "Untitled Style",
          author: plugin.author || "Custom",
          description: plugin.description || "",
          category: plugin.category || "Abstract",
          tags: Array.isArray(plugin.tags) ? plugin.tags : [],
          engine: plugin.engine || "canvas2d",
          supportsTransparency: Boolean(plugin.supportsTransparency),
          parameters: Array.isArray(plugin.parameters) ? plugin.parameters : [],
          presets: Array.isArray(plugin.presets) ? plugin.presets : []
        },
        hasRender: typeof plugin.render === "function" || typeof plugin.sketch === "function",
        logs
      };
      sendBridge("onInspectResult", JSON.stringify(result));
    } catch (err) {
      sendBridge("onInspectResult", JSON.stringify({
        requestId,
        ok: false,
        error: err && err.message ? String(err.message) : String(err),
        logs
      }));
    }
  };

  /**
   * Execute a wallpaper render job and return the encoded bitmap in chunks.
   */
  window.__seedscapeRender = function (payloadJson) {
    const logs = [];
    const safeConsole = makeSafeConsole(logs);
    let requestId = "";
    const startTs = performance.now();

    try {
      const req = JSON.parse(payloadJson);
      requestId = req.requestId || "";
      const width = Math.max(64, Math.min(8192, Math.round(req.width || 540)));
      const height = Math.max(64, Math.min(8192, Math.round(req.height || 960)));
      const seed = String(req.seed || "seedscape-42");
      const params = req.params || {};
      const format = (req.format || "image/png").toLowerCase();
      const quality = typeof req.quality === "number" ? clamp(req.quality, 0.1, 1.0) : 0.92;
      const transparent = Boolean(req.transparent);

      const instantiate = compilePluginModule(req.sourceCode);
      const plugin = instantiate(safeConsole);

      const stage = document.getElementById("stage");
      stage.innerHTML = "";
      const canvas = document.createElement("canvas");
      canvas.width = width;
      canvas.height = height;
      stage.appendChild(canvas);

      const random = window.p5._createRandom(seed);
      const noise = window.p5._createNoise(seed);

      // Fill dark fallback if non-transparent so JPEG / partial scripts never flash white
      const ctx = canvas.getContext("2d", { willReadFrequently: true });
      if (!transparent) {
        ctx.fillStyle = "#0B0D14";
        ctx.fillRect(0, 0, width, height);
      } else {
        ctx.clearRect(0, 0, width, height);
      }

      const engine = (plugin.engine || "canvas2d").toLowerCase();

      if (engine === "p5" || engine === "p5js") {
        new window.p5(function (p) {
          p.createCanvas(width, height);
          p.randomSeed(seed);
          p.noiseSeed(seed);
          if (typeof plugin.render === "function") {
            plugin.render({
              p,
              canvas,
              ctx: p.drawingContext,
              width,
              height,
              params,
              seed,
              random,
              noise,
              utils: sharedUtils,
              transparent,
              console: safeConsole
            });
          } else if (typeof plugin.sketch === "function") {
            plugin.sketch(p, { width, height, params, seed, random, noise, utils: sharedUtils, transparent });
          } else {
            throw new Error("p5 script must define render({ p, ... }) or sketch(p, context).");
          }
        }, canvas);
      } else {
        if (typeof plugin.render !== "function") {
          throw new Error("Canvas 2D script must define a render({ canvas, ctx, ... }) function.");
        }
        plugin.render({
          canvas,
          ctx,
          width,
          height,
          params,
          seed,
          random,
          noise,
          utils: sharedUtils,
          transparent,
          console: safeConsole
        });
      }

      // Encode output image
      const mimeType =
        format === "jpeg" || format === "image/jpeg" ? "image/jpeg" :
        format === "webp" || format === "image/webp" ? "image/webp" :
        "image/png";

      const dataUrl = canvas.toDataURL(mimeType, quality);
      const commaIdx = dataUrl.indexOf(",");
      const base64 = commaIdx >= 0 ? dataUrl.slice(commaIdx + 1) : dataUrl;
      const renderMs = Math.round(performance.now() - startTs);

      // Release canvas backing store promptly to keep WebView memory lean
      canvas.width = 1;
      canvas.height = 1;
      stage.innerHTML = "";

      const totalChunks = Math.max(1, Math.ceil(base64.length / CHUNK_SIZE));
      sendBridge("onRenderStart", JSON.stringify({
        requestId,
        width,
        height,
        mimeType,
        totalChunks,
        renderMs,
        logs
      }));

      for (let i = 0; i < totalChunks; i++) {
        const chunk = base64.slice(i * CHUNK_SIZE, (i + 1) * CHUNK_SIZE);
        sendBridge("onRenderChunk", requestId + "|" + i + "|" + chunk);
      }

      sendBridge("onRenderComplete", JSON.stringify({ requestId }));
    } catch (err) {
      const renderMs = Math.round(performance.now() - startTs);
      sendBridge("onRenderError", JSON.stringify({
        requestId,
        error: err && err.message ? String(err.message) : String(err),
        stack: err && err.stack ? String(err.stack).slice(0, 600) : "",
        renderMs,
        logs
      }));
    }
  };

  sendBridge("onRendererReady", "ready");
})();
