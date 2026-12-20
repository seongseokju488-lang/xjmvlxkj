/* High-resolution (>= 512x512) procedural CanvasTexture + BumpMap + RoughnessMap library
 * implementing every surface spec for Anno 1800 photorealistic European diorama quality. */
(function () {
  function seededRandom(seed) {
    let s = seed >>> 0;
    return function () {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 4294967296;
    };
  }

  function makeCanvas(w, h) {
    const c = document.createElement("canvas");
    c.width = w;
    c.height = h;
    return c;
  }

  function configureTex(canvas, repeatX, repeatY, isColor, maxAniso) {
    const tex = new THREE.CanvasTexture(canvas);
    tex.wrapS = THREE.RepeatWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    tex.repeat.set(repeatX, repeatY);
    tex.anisotropy = Math.min(8, maxAniso || 4);
    if (isColor) {
      tex.encoding = THREE.sRGBEncoding;
    }
    tex.needsUpdate = true;
    return tex;
  }

  // Generate paired bumpMap (height grayscale) & roughnessMap from a diffuse canvas + optional custom pass
  function deriveBumpAndRough(diffuseCanvas, bumpContrast, roughBase, roughSpread) {
    const w = diffuseCanvas.width;
    const h = diffuseCanvas.height;
    const src = diffuseCanvas.getContext("2d").getImageData(0, 0, w, h).data;

    const bumpCanvas = makeCanvas(w, h);
    const bCtx = bumpCanvas.getContext("2d");
    const bImg = bCtx.createImageData(w, h);

    const roughCanvas = makeCanvas(w, h);
    const rCtx = roughCanvas.getContext("2d");
    const rImg = rCtx.createImageData(w, h);

    for (let i = 0; i < src.length; i += 4) {
      const lum = (src[i] * 0.299 + src[i + 1] * 0.587 + src[i + 2] * 0.114) / 255;
      const bVal = Math.max(0, Math.min(255, Math.round((0.5 + (lum - 0.5) * bumpContrast) * 255)));
      bImg.data[i] = bVal;
      bImg.data[i + 1] = bVal;
      bImg.data[i + 2] = bVal;
      bImg.data[i + 3] = 255;

      const rVal = Math.max(25, Math.min(250, Math.round((roughBase + (1 - lum) * roughSpread) * 255)));
      rImg.data[i] = rVal;
      rImg.data[i + 1] = rVal;
      rImg.data[i + 2] = rVal;
      rImg.data[i + 3] = 255;
    }
    bCtx.putImageData(bImg, 0, 0);
    rCtx.putImageData(rImg, 0, 0);
    return { bumpCanvas, roughCanvas };
  }

  function buildPBRSet(diffuseCanvas, opts, maxAniso) {
    const { repeatX = 1, repeatY = 1, bumpContrast = 1.6, roughBase = 0.65, roughSpread = 0.30, bumpScale = 0.14, metalness = 0.04 } = opts;
    const { bumpCanvas, roughCanvas } = deriveBumpAndRough(diffuseCanvas, bumpContrast, roughBase, roughSpread);
    return new THREE.MeshStandardMaterial({
      map: configureTex(diffuseCanvas, repeatX, repeatY, true, maxAniso),
      bumpMap: configureTex(bumpCanvas, repeatX, repeatY, false, maxAniso),
      bumpScale: bumpScale,
      roughnessMap: configureTex(roughCanvas, repeatX, repeatY, false, maxAniso),
      roughness: 1.0,
      metalness: metalness
    });
  }

  // 1. Building Plaster + Dark Oak Half-Timbering + Recessed Lattice Glass Windows (512x512)
  function drawPlasterWallCanvas(seed, plasterHex, warmTint) {
    const S = 512;
    const c = makeCanvas(S, S);
    const ctx = c.getContext("2d");
    const rng = seededRandom(seed);

    // Base weathered lime plaster (#d4c9b4)
    ctx.fillStyle = plasterHex;
    ctx.fillRect(0, 0, S, S);

    // Subtle organic aged plaster blotches & eaves weathering
    for (let i = 0; i < 650; i++) {
      const x = rng() * S;
      const y = rng() * S;
      const r = 6 + rng() * 24;
      const d = (rng() - 0.5) * 24;
      const base = warmTint ? [208, 195, 170] : [212, 201, 180];
      ctx.fillStyle = `rgba(${(base[0] + d) | 0}, ${(base[1] + d) | 0}, ${(base[2] + d * 0.8) | 0}, 0.16)`;
      ctx.beginPath();
      ctx.arc(x, y, r, 0, Math.PI * 2);
      ctx.fill();
    }

    // Stone masonry ground foundation plinth (bottom 22%)
    ctx.fillStyle = "#7a7368";
    ctx.fillRect(0, 400, S, 112);
    for (let row = 0; row < 5; row++) {
      const y = 402 + row * 22;
      const off = (row % 2) * 24;
      for (let col = -1; col < 12; col++) {
        const x = col * 48 + off;
        const v = 104 + ((rng() * 34) | 0);
        ctx.fillStyle = `rgb(${v + 4}, ${v}, ${v - 8})`;
        ctx.fillRect(x + 2, y + 2, 44, 18);
      }
    }

    // Authentic dark oak timber framing (#4a3728)
    ctx.fillStyle = "#4a3728";
    ctx.fillRect(0, 0, S, 18);
    ctx.fillRect(0, 198, S, 18);
    ctx.fillRect(0, 392, S, 16);
    [0, 164, 336, 496].forEach((x) => ctx.fillRect(x, 0, 16, 404));

    // Diagonal oak braces
    ctx.strokeStyle = "#4a3728";
    ctx.lineWidth = 12;
    ctx.beginPath();
    ctx.moveTo(12, 204); ctx.lineTo(74, 14);
    ctx.moveTo(500, 204); ctx.lineTo(438, 14);
    ctx.moveTo(12, 396); ctx.lineTo(68, 214);
    ctx.moveTo(500, 396); ctx.lineTo(444, 214);
    ctx.stroke();

    // Recessed dark lattice glass windows with wood frames & shutters (2 stories x 3 bays)
    const winCols = [56, 216, 384];
    const winRows = [54, 246];
    winRows.forEach((wy) => {
      winCols.forEach((wx) => {
        // Wooden surround + deep sill shadow
        ctx.fillStyle = "#3a2b1e";
        ctx.fillRect(wx - 7, wy - 7, 86, 110);
        ctx.fillStyle = "#9e907a";
        ctx.fillRect(wx - 10, wy + 98, 92, 10);
        // Dark reflective glass panes
        ctx.fillStyle = "#1f272e";
        ctx.fillRect(wx, wy, 72, 94);
        // Subtle sky reflection + warm interior glow in occasional panes
        const grad = ctx.createLinearGradient(wx, wy, wx + 72, wy + 94);
        grad.addColorStop(0, "rgba(130, 156, 178, 0.34)");
        grad.addColorStop(0.55, "rgba(35, 44, 52, 0.10)");
        grad.addColorStop(1, rng() > 0.55 ? "rgba(218, 172, 92, 0.32)" : "rgba(22, 28, 34, 0.2)");
        ctx.fillStyle = grad;
        ctx.fillRect(wx, wy, 72, 94);
        // White/cream lattice muntins
        ctx.fillStyle = "#cfc3ad";
        ctx.fillRect(wx + 34, wy, 4, 94);
        ctx.fillRect(wx, wy + 32, 72, 4);
        ctx.fillRect(wx, wy + 64, 72, 4);
      });
    });

    // Dark moisture shadow right under roofline
    const eaveGrad = ctx.createLinearGradient(0, 0, 0, 48);
    eaveGrad.addColorStop(0, "rgba(26, 20, 14, 0.45)");
    eaveGrad.addColorStop(1, "rgba(26, 20, 14, 0)");
    ctx.fillStyle = eaveGrad;
    ctx.fillRect(0, 0, S, 48);
    return c;
  }

  // 2. Aged European Brick + Timber Townhouse Wall (512x512)
  function drawBrickWallCanvas(seed) {
    const S = 512;
    const c = makeCanvas(S, S);
    const ctx = c.getContext("2d");
    const rng = seededRandom(seed);

    ctx.fillStyle = "#8a7a68";
    ctx.fillRect(0, 0, S, S);
    const bh = 16;
    const bw = 38;
    for (let row = 0; row < S / bh; row++) {
      const y = row * bh;
      const off = (row % 2) * (bw * 0.5);
      for (let col = -1; col < S / bw + 1; col++) {
        const x = col * bw + off;
        const d = (rng() - 0.5) * 28;
        ctx.fillStyle = `rgb(${(134 + d) | 0}, ${(92 + d * 0.7) | 0}, ${(72 + d * 0.5) | 0})`;
        ctx.fillRect(x + 1.5, y + 1.5, bw - 3, bh - 3);
      }
    }
    // Stone trim bands
    ctx.fillStyle = "#b8ae9b";
    ctx.fillRect(0, 206, S, 14);
    ctx.fillRect(0, 412, S, 14);

    // Lattice windows with stone lintels
    [54, 214, 376].forEach((wx) => {
      [52, 248].forEach((wy) => {
        ctx.fillStyle = "#b5aa95";
        ctx.fillRect(wx - 8, wy - 10, 88, 12);
        ctx.fillRect(wx - 8, wy + 96, 88, 10);
        ctx.fillStyle = "#222930";
        ctx.fillRect(wx, wy, 72, 96);
        ctx.fillStyle = "rgba(145, 165, 180, 0.25)";
        ctx.fillRect(wx + 4, wy + 4, 30, 40);
        ctx.fillStyle = "#d5ccb8";
        ctx.fillRect(wx + 34, wy, 4, 96);
        ctx.fillRect(wx, wy + 34, 72, 4);
        ctx.fillRect(wx, wy + 66, 72, 4);
      });
    });
    return c;
  }

  // 3. Detailed Slate / Brown / Terracotta Shingle Roofs (512x512 — every tile rib & course visible!)
  function drawRoofTileCanvas(seed, baseRgb, darkRgb, ribbed) {
    const S = 512;
    const c = makeCanvas(S, S);
    const ctx = c.getContext("2d");
    const rng = seededRandom(seed);

    ctx.fillStyle = `rgb(${darkRgb[0]}, ${darkRgb[1]}, ${darkRgb[2]})`;
    ctx.fillRect(0, 0, S, S);

    const rows = 22;
    const cols = 16;
    const rh = S / rows;
    const cw = S / cols;

    for (let r = 0; r < rows; r++) {
      const y = r * rh;
      const off = (r % 2) * (cw * 0.5);
      for (let col = -1; col <= cols; col++) {
        const x = col * cw + off;
        const d = (rng() - 0.5) * 26;
        const cr = Math.max(20, Math.min(240, (baseRgb[0] + d) | 0));
        const cg = Math.max(20, Math.min(240, (baseRgb[1] + d * 0.9) | 0));
        const cb = Math.max(20, Math.min(240, (baseRgb[2] + d * 0.9) | 0));
        ctx.fillStyle = `rgb(${cr}, ${cg}, ${cb})`;
        ctx.fillRect(x + 1.5, y + 2.5, cw - 3, rh - 3.5);

        if (ribbed) {
          // Barrel-tile vertical highlight & shadow crease
          ctx.fillStyle = "rgba(255, 240, 215, 0.16)";
          ctx.fillRect(x + 4, y + 3, cw * 0.34, rh - 5);
          ctx.fillStyle = "rgba(18, 12, 8, 0.25)";
          ctx.fillRect(x + cw - 5, y + 2, 3.5, rh - 3);
        } else {
          // Slate highlight lip & subtle weathering
          ctx.fillStyle = "rgba(255, 255, 255, 0.08)";
          ctx.fillRect(x + 2, y + 3, cw - 4, 2.5);
        }
      }
      // Crisp horizontal overlap shadow between shingle rows
      ctx.fillStyle = "rgba(15, 12, 10, 0.42)";
      ctx.fillRect(0, y, S, 3);
    }

    // Subtle organic lichen/moss dust on aged roofs
    for (let i = 0; i < 60; i++) {
      ctx.fillStyle = "rgba(84, 98, 48, 0.14)";
      ctx.beginPath();
      ctx.arc(rng() * S, rng() * S, 4 + rng() * 14, 0, Math.PI * 2);
      ctx.fill();
    }
    return c;
  }

  // 4. Timber Planks (Barns, Fences, Wagons, Silos — 512x512)
  function drawTimberCanvas(seed, baseHex) {
    const S = 512;
    const c = makeCanvas(S, S);
    const ctx = c.getContext("2d");
    const rng = seededRandom(seed);
    ctx.fillStyle = baseHex;
    ctx.fillRect(0, 0, S, S);
    const planks = 16;
    const ph = S / planks;
    for (let i = 0; i < planks; i++) {
      const y = i * ph;
      const d = (rng() - 0.5) * 24;
      ctx.fillStyle = `rgb(${(94 + d) | 0}, ${(72 + d * 0.8) | 0}, ${(50 + d * 0.6) | 0})`;
      ctx.fillRect(0, y + 2, S, ph - 3);
      // Wood grain fibers
      ctx.strokeStyle = "rgba(38, 24, 14, 0.26)";
      ctx.lineWidth = 1.5;
      for (let g = 0; g < 6; g++) {
        ctx.beginPath();
        const gy = y + 4 + rng() * (ph - 8);
        ctx.moveTo(0, gy);
        ctx.lineTo(S, gy + (rng() - 0.5) * 4);
        ctx.stroke();
      }
      ctx.fillStyle = "rgba(22, 14, 8, 0.55)";
      ctx.fillRect(0, y, S, 2.2);
    }
    return c;
  }

  // 5. Golden Wheat Stalk Texture (512x512: #d4b24f, #b59233, #ebd075)
  function drawWheatCanvas(seed) {
    const S = 512;
    const c = makeCanvas(S, S);
    const ctx = c.getContext("2d");
    const rng = seededRandom(seed);
    ctx.fillStyle = "#b59233";
    ctx.fillRect(0, 0, S, S);
    const tones = ["#d4b24f", "#b59233", "#ebd075", "#c7a33d", "#9e7c24"];
    for (let i = 0; i < 4200; i++) {
      const x = rng() * S;
      const y = rng() * S;
      const len = 14 + rng() * 24;
      const lean = 5 + Math.sin(y * 0.03 + x * 0.018) * 6;
      ctx.strokeStyle = tones[(rng() * tones.length) | 0];
      ctx.lineWidth = 1.4 + rng() * 1.8;
      ctx.beginPath();
      ctx.moveTo(x, y);
      ctx.lineTo(x + lean, y - len);
      ctx.stroke();
    }
    return c;
  }

  // 6. Clustered Leaf Foliage Texture (512x512 for multi-sphere broadleaf & conifer crowns)
  function drawFoliageCanvas(seed) {
    const S = 512;
    const c = makeCanvas(S, S);
    const ctx = c.getContext("2d");
    const rng = seededRandom(seed);
    ctx.fillStyle = "#3f5023";
    ctx.fillRect(0, 0, S, S);
    const greens = ["#556633", "#475629", "#67783e", "#36451e", "#768746"];
    for (let i = 0; i < 2200; i++) {
      ctx.fillStyle = greens[(rng() * greens.length) | 0];
      ctx.beginPath();
      ctx.ellipse(rng() * S, rng() * S, 4 + rng() * 10, 3 + rng() * 7, rng() * Math.PI, 0, Math.PI * 2);
      ctx.fill();
    }
    return c;
  }

  // 7. Brick Chimney Texture (512x512)
  function drawChimneyCanvas(seed) {
    const S = 512;
    const c = makeCanvas(S, S);
    const ctx = c.getContext("2d");
    const rng = seededRandom(seed);
    ctx.fillStyle = "#5c4d42";
    ctx.fillRect(0, 0, S, S);
    for (let r = 0; r < 24; r++) {
      const y = r * (S / 24);
      const off = (r % 2) * 22;
      for (let col = -1; col < 14; col++) {
        const x = col * 44 + off;
        const d = (rng() - 0.5) * 26;
        ctx.fillStyle = `rgb(${(128 + d) | 0}, ${(68 + d * 0.6) | 0}, ${(52 + d * 0.5) | 0})`;
        ctx.fillRect(x + 2, y + 2, 40, S / 24 - 3);
      }
    }
    return c;
  }

  // 8. MASTER 2048x2048 SEAMLESS WORLD GROUND MAP + BUMP + ROUGHNESS
  // Paints olive meadow grass (#556633, #475629, #67783e), blended beige dirt roads (#a69574, #8a795b)
  // with wheel ruts & pebbles, central marketplace cobblestones, golden wheat floor (#d4b24f/#b59233/#ebd075),
  // dark plowed furrows (#423528 + #4d612d crop lines), and 6 sheep pasture paddocks!
  function createMasterGroundMaterial(worldW, worldD, layout, maxAniso) {
    const W = 2048;
    const H = 2048;
    const c = makeCanvas(W, H);
    const ctx = c.getContext("2d");
    const rng = seededRandom(1800);

    const toU = (x) => ((x + worldW * 0.5) / worldW) * W;
    const toV = (z) => ((z + worldD * 0.5) / worldD) * H;
    const toSW = (dx) => (dx / worldW) * W;
    const toSH = (dz) => (dz / worldD) * H;

    // A. Base mottled olive-green European meadow (#556633, #475629, #67783e)
    ctx.fillStyle = "#556633";
    ctx.fillRect(0, 0, W, H);
    const grassColors = ["#475629", "#556633", "#67783e", "#3f4d24", "#708044"];
    for (let i = 0; i < 4800; i++) {
      ctx.fillStyle = grassColors[(rng() * grassColors.length) | 0];
      ctx.globalAlpha = 0.24 + rng() * 0.22;
      ctx.beginPath();
      ctx.ellipse(rng() * W, rng() * H, 8 + rng() * 34, 6 + rng() * 24, rng() * Math.PI, 0, Math.PI * 2);
      ctx.fill();
    }
    // Fine grass blade noise
    for (let i = 0; i < 16000; i++) {
      ctx.fillStyle = rng() > 0.5 ? "rgba(108, 126, 62, 0.28)" : "rgba(56, 68, 30, 0.28)";
      ctx.fillRect(rng() * W, rng() * H, 2 + rng() * 3, 2 + rng() * 3);
    }
    ctx.globalAlpha = 1.0;

    // B. Golden Wheat Field Ground (#d4b24f, #b59233, #ebd075)
    {
      const wf = layout.wheatField;
      const x0 = toU(wf.x - wf.w * 0.5), y0 = toV(wf.z - wf.d * 0.5);
      const pw = toSW(wf.w), ph = toSH(wf.d);
      ctx.save();
      ctx.beginPath();
      ctx.rect(x0, y0, pw, ph);
      ctx.clip();
      ctx.fillStyle = "#c4a03c";
      ctx.fillRect(x0, y0, pw, ph);
      // Soft wind-wave patches & dense grain strokes
      const wTones = ["#d4b24f", "#b59233", "#ebd075", "#c8a440", "#9c7b25"];
      for (let i = 0; i < 6500; i++) {
        const gx = x0 + rng() * pw;
        const gy = y0 + rng() * ph;
        ctx.strokeStyle = wTones[(rng() * wTones.length) | 0];
        ctx.lineWidth = 1.5 + rng() * 1.8;
        ctx.beginPath();
        ctx.moveTo(gx, gy);
        ctx.lineTo(gx + 3 + Math.sin(gy * 0.04) * 4, gy - 7 - rng() * 9);
        ctx.stroke();
      }
      ctx.restore();
    }

    // C. Bottom-Center Plowed Potato / Crop Field (#423528 dark furrows + #4d612d green leafy rows)
    {
      const pf = layout.potatoField;
      const x0 = toU(pf.x - pf.w * 0.5), y0 = toV(pf.z - pf.d * 0.5);
      const pw = toSW(pf.w), ph = toSH(pf.d);
      ctx.save();
      ctx.beginPath();
      ctx.rect(x0, y0, pw, ph);
      ctx.clip();
      ctx.fillStyle = "#423528";
      ctx.fillRect(x0, y0, pw, ph);
      const numRows = 38;
      const step = pw / numRows;
      for (let r = 0; r < numRows; r++) {
        const rx = x0 + r * step;
        // Deep shadowed furrow trough + lighter earth ridge
        ctx.fillStyle = "#2f251b";
        ctx.fillRect(rx, y0, step * 0.34, ph);
        ctx.fillStyle = "#544333";
        ctx.fillRect(rx + step * 0.34, y0, step * 0.44, ph);
        // Repeating green leafy potato plants (#4d612d) along each ridge!
        for (let py = y0 + 4; py < y0 + ph; py += 7.5) {
          ctx.fillStyle = rng() > 0.35 ? "#4d612d" : "#5e7437";
          ctx.beginPath();
          ctx.arc(rx + step * 0.56 + (rng() - 0.5) * 2, py + (rng() - 0.5) * 2, 2.3 + rng() * 1.6, 0, Math.PI * 2);
          ctx.fill();
        }
      }
      ctx.restore();
    }

    // D. Six Enclosed Sheep Pastures (lush grass + muddy worn barn yards + pebble tracks)
    layout.pastures.forEach((p) => {
      const x0 = toU(p.x - p.w * 0.5), y0 = toV(p.z - p.d * 0.5);
      const pw = toSW(p.w), ph = toSH(p.d);
      ctx.fillStyle = "rgba(86, 108, 48, 0.58)";
      ctx.fillRect(x0, y0, pw, ph);
      // Worn earth yard around barn & watering well
      const mudGrad = ctx.createRadialGradient(toU(p.x), toV(p.z), 4, toU(p.x), toV(p.z), pw * 0.36);
      mudGrad.addColorStop(0, "rgba(136, 118, 86, 0.72)");
      mudGrad.addColorStop(1, "rgba(136, 118, 86, 0)");
      ctx.fillStyle = mudGrad;
      ctx.fillRect(x0, y0, pw, ph);
    });

    // E. Subtle dirt courtyard backing under dense residential city blocks (eliminates raw green gaps between tightly packed houses!)
    layout.cityBlocks.forEach((b) => {
      const x0 = toU(b.x - b.w * 0.5), y0 = toV(b.z - b.d * 0.5);
      const pw = toSW(b.w), ph = toSH(b.d);
      ctx.fillStyle = "rgba(116, 106, 80, 0.52)";
      ctx.fillRect(x0, y0, pw, ph);
      for (let i = 0; i < 90; i++) {
        ctx.fillStyle = rng() > 0.5 ? "rgba(82, 98, 48, 0.35)" : "rgba(148, 134, 104, 0.35)";
        ctx.fillRect(x0 + rng() * pw, y0 + rng() * ph, 6 + rng() * 14, 6 + rng() * 14);
      }
    });

    // F. Central Marketplace Cobblestone Square
    {
      const m = layout.marketPlaza;
      const x0 = toU(m.x - m.w * 0.5), y0 = toV(m.z - m.d * 0.5);
      const pw = toSW(m.w), ph = toSH(m.d);
      ctx.fillStyle = "#94866e";
      ctx.fillRect(x0, y0, pw, ph);
      for (let y = y0; y < y0 + ph; y += 6) {
        for (let x = x0; x < x0 + pw; x += 6) {
          const v = 132 + ((rng() * 34) | 0);
          ctx.fillStyle = `rgb(${v}, ${(v * 0.94) | 0}, ${(v * 0.82) | 0})`;
          ctx.fillRect(x + 0.8, y + 0.8, 4.4, 4.4);
        }
      }
    }

    // G. Unpaved Dirt Roads (#a69574, #8a795b) with organic grassy feathered borders, wheel ruts & pebbles!
    function drawDirtRoadSegment(x1, z1, x2, z2, roadW) {
      const u1 = toU(x1), v1 = toV(z1), u2 = toU(x2), v2 = toV(z2);
      const pxW = toSW(roadW);
      ctx.lineCap = "round";

      // 1. Soft grass-blended outer shoulder
      ctx.strokeStyle = "rgba(138, 121, 91, 0.45)";
      ctx.lineWidth = pxW * 1.38;
      ctx.beginPath(); ctx.moveTo(u1, v1); ctx.lineTo(u2, v2); ctx.stroke();

      // 2. Main warm ochre-beige unpaved road surface (#a69574)
      ctx.strokeStyle = "#a69574";
      ctx.lineWidth = pxW;
      ctx.beginPath(); ctx.moveTo(u1, v1); ctx.lineTo(u2, v2); ctx.stroke();

      // 3. Dual darkened wagon wheel tracks (#8a795b)
      const dx = u2 - u1, dy = v2 - v1;
      const len = Math.hypot(dx, dy) || 1;
      const nx = -dy / len, ny = dx / len;
      const rutOff = pxW * 0.22;
      ctx.strokeStyle = "rgba(122, 104, 74, 0.65)";
      ctx.lineWidth = pxW * 0.14;
      for (const s of [-1, 1]) {
        ctx.beginPath();
        ctx.moveTo(u1 + nx * rutOff * s, v1 + ny * rutOff * s);
        ctx.lineTo(u2 + nx * rutOff * s, v2 + ny * rutOff * s);
        ctx.stroke();
      }

      // 4. Scattered fine gravel pebbles & edge grass tufts along the road
      const steps = Math.max(8, (len / 5) | 0);
      for (let i = 0; i < steps; i++) {
        const t = rng();
        const off = (rng() - 0.5) * pxW * 0.92;
        const px = u1 + dx * t + nx * off;
        const py = v1 + dy * t + ny * off;
        ctx.fillStyle = rng() > 0.45 ? "rgba(184, 170, 140, 0.55)" : "rgba(104, 88, 62, 0.55)";
        ctx.fillRect(px, py, 2 + rng() * 2.5, 2 + rng() * 2.5);
      }
    }

    layout.roads.forEach((r) => drawDirtRoadSegment(r.x1, r.z1, r.x2, r.z2, r.w));

    // Derive crisp 1024x1024 bump & roughness maps from the 2048x2048 master diffuse for speed + razor relief!
    const halfCanvas = makeCanvas(1024, 1024);
    halfCanvas.getContext("2d").drawImage(c, 0, 0, 1024, 1024);
    const { bumpCanvas, roughCanvas } = deriveBumpAndRough(halfCanvas, 2.2, 0.78, 0.22);

    const mapTex = configureTex(c, 1, 1, true, maxAniso);
    mapTex.wrapS = THREE.ClampToEdgeWrapping;
    mapTex.wrapT = THREE.ClampToEdgeWrapping;

    const bumpTex = configureTex(bumpCanvas, 1, 1, false, maxAniso);
    bumpTex.wrapS = THREE.ClampToEdgeWrapping;
    bumpTex.wrapT = THREE.ClampToEdgeWrapping;

    const roughTex = configureTex(roughCanvas, 1, 1, false, maxAniso);
    roughTex.wrapS = THREE.ClampToEdgeWrapping;
    roughTex.wrapT = THREE.ClampToEdgeWrapping;

    return new THREE.MeshStandardMaterial({
      map: mapTex,
      bumpMap: bumpTex,
      bumpScale: 0.42,
      roughnessMap: roughTex,
      roughness: 0.96,
      metalness: 0.02
    });
  }

  window.AnnoTextures = {
    createMaterialPalette(maxAniso) {
      return {
        wallPlasterCream: buildPBRSet(drawPlasterWallCanvas(101, "#d4c9b4", false), { bumpScale: 0.16, roughBase: 0.72, roughSpread: 0.24 }, maxAniso),
        wallPlasterWarm: buildPBRSet(drawPlasterWallCanvas(202, "#cfc0a4", true), { bumpScale: 0.16, roughBase: 0.74, roughSpread: 0.22 }, maxAniso),
        wallBrick: buildPBRSet(drawBrickWallCanvas(303), { bumpScale: 0.20, roughBase: 0.76, roughSpread: 0.22 }, maxAniso),
        roofSlate: buildPBRSet(drawRoofTileCanvas(404, [77, 84, 91], [46, 51, 56], false), { bumpScale: 0.22, roughBase: 0.56, roughSpread: 0.30, metalness: 0.08 }, maxAniso),
        roofBrown: buildPBRSet(drawRoofTileCanvas(505, [92, 74, 61], [58, 45, 36], true), { bumpScale: 0.24, roughBase: 0.68, roughSpread: 0.25 }, maxAniso),
        roofTerracotta: buildPBRSet(drawRoofTileCanvas(606, [110, 67, 54], [72, 42, 33], true), { bumpScale: 0.25, roughBase: 0.66, roughSpread: 0.26 }, maxAniso),
        roofCopper: buildPBRSet(drawRoofTileCanvas(707, [84, 126, 114], [52, 82, 74], true), { bumpScale: 0.18, roughBase: 0.48, roughSpread: 0.30, metalness: 0.26 }, maxAniso),
        roofThatch: buildPBRSet(drawWheatCanvas(808), { bumpScale: 0.26, roughBase: 0.84, roughSpread: 0.16 }, maxAniso),
        timberDark: buildPBRSet(drawTimberCanvas(909, "#4a3728"), { bumpScale: 0.18, roughBase: 0.78, roughSpread: 0.20 }, maxAniso),
        timberBarn: buildPBRSet(drawTimberCanvas(950, "#634b35"), { bumpScale: 0.20, roughBase: 0.80, roughSpread: 0.18 }, maxAniso),
        chimneyBrick: buildPBRSet(drawChimneyCanvas(990), { bumpScale: 0.22, roughBase: 0.80, roughSpread: 0.18 }, maxAniso),
        wheatGold: buildPBRSet(drawWheatCanvas(1111), { bumpScale: 0.28, roughBase: 0.82, roughSpread: 0.18 }, maxAniso),
        foliage: buildPBRSet(drawFoliageCanvas(1212), { bumpScale: 0.32, roughBase: 0.82, roughSpread: 0.16 }, maxAniso),
        stoneLight: buildPBRSet(drawRoofTileCanvas(1313, [156, 149, 134], [116, 110, 98], false), { bumpScale: 0.22, roughBase: 0.80, roughSpread: 0.18 }, maxAniso),
        canvasRed: new THREE.MeshStandardMaterial({ color: 0x9b3a30, roughness: 0.85, metalness: 0.02 }),
        canvasCream: new THREE.MeshStandardMaterial({ color: 0xe6dbc4, roughness: 0.86, metalness: 0.02 }),
        canvasBlue: new THREE.MeshStandardMaterial({ color: 0x3b5878, roughness: 0.84, metalness: 0.02 }),
        canvasGreen: new THREE.MeshStandardMaterial({ color: 0x3f6438, roughness: 0.84, metalness: 0.02 })
      };
    },
    createMasterGroundMaterial
  };
})();
