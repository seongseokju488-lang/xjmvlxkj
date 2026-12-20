/* Dense natural environment, wind-swaying 3D wheat & crop rows, multi-lobe broadleaf & conifer forests,
 * fenced sheep pastures with animated grazing flocks, wooden carts, bushes, hedges, and strolling villagers. */
(function () {
  function seededRandom(seed) {
    let s = seed >>> 0;
    return function () {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 4294967296;
    };
  }

  // Create jittered organic icosahedron geometry for natural multi-lobe tree crowns (NO simple cones!)
  function makeOrganicLobeGeo(radius, detail, seed) {
    const geo = new THREE.IcosahedronGeometry(radius, detail);
    const pos = geo.attributes.position;
    for (let i = 0; i < pos.count; i++) {
      const vx = pos.getX(i);
      const vy = pos.getY(i);
      const vz = pos.getZ(i);
      const n =
        Math.sin(vx * 3.7 + seed) * 0.12 +
        Math.cos(vy * 4.3 + seed * 1.7) * 0.10 +
        Math.sin(vz * 3.9 - seed * 0.8) * 0.12;
      const scale = 1.0 + n;
      pos.setXYZ(i, vx * scale, vy * scale * 0.88, vz * scale);
    }
    geo.computeVertexNormals();
    return geo;
  }

  // Build dense multi-sphere broadleaf + layered irregular conifer woodlands using InstancedMesh for 60fps performance
  function populateForests(scene, mats, layout, worldW, worldD) {
    const rng = seededRandom(4242);

    // Build exclusion test so trees densely pack ALL margins, meadows, and interstitial spaces without clipping buildings/roads/fields
    const rects = [
      { x: layout.wheatField.x, z: layout.wheatField.z, w: layout.wheatField.w + 2.2, d: layout.wheatField.d + 2.2 },
      { x: layout.potatoField.x, z: layout.potatoField.z, w: layout.potatoField.w + 2.2, d: layout.potatoField.d + 2.2 },
      { x: layout.marketPlaza.x, z: layout.marketPlaza.z, w: layout.marketPlaza.w + 2.5, d: layout.marketPlaza.d + 2.5 },
      { x: layout.festivalPark.x, z: layout.festivalPark.z, w: layout.festivalPark.w + 2.0, d: layout.festivalPark.d + 2.0 },
      { x: layout.warehouse.x, z: layout.warehouse.z, w: 12.5, d: 14.5 },
      { x: layout.grainFarm.x, z: layout.grainFarm.z, w: 10.5, d: 14.5 },
      { x: layout.distillery.x, z: layout.distillery.z, w: 10.5, d: 8.5 }
    ];
    layout.cityBlocks.forEach((b) => rects.push({ x: b.x, z: b.z, w: b.w + 2.4, d: b.d + 2.4 }));
    layout.pastures.forEach((p) => rects.push({ x: p.x, z: p.z, w: p.w + 1.8, d: p.d + 1.8 }));

    function isBlocked(x, z) {
      for (let i = 0; i < rects.length; i++) {
        const r = rects[i];
        if (Math.abs(x - r.x) < r.w * 0.5 && Math.abs(z - r.z) < r.d * 0.5) return true;
      }
      // Keep clear of dirt roads
      for (let i = 0; i < layout.roads.length; i++) {
        const rd = layout.roads[i];
        const minX = Math.min(rd.x1, rd.x2) - rd.w * 0.95;
        const maxX = Math.max(rd.x1, rd.x2) + rd.w * 0.95;
        const minZ = Math.min(rd.z1, rd.z2) - rd.w * 0.95;
        const maxZ = Math.max(rd.z1, rd.z2) + rd.w * 0.95;
        if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) return true;
      }
      return false;
    }

    const treePositions = [];
    // Dense perimeter & top-left European oak/pine forest + border copses along pastures & fields
    const maxCandidates = 950;
    for (let i = 0; i < maxCandidates; i++) {
      const x = (rng() - 0.5) * (worldW - 4);
      const z = (rng() - 0.5) * (worldD - 4);
      if (isBlocked(x, z)) continue;

      // Leave a gentle natural meadow clearing patch on far upper-left while keeping thick woods all around
      const inUpperLeftClearing = x < -34 && x > -54 && z < -20 && z > -42 && rng() < 0.55;
      if (inUpperLeftClearing) continue;

      let tooClose = false;
      for (let j = 0; j < treePositions.length; j++) {
        const dx = treePositions[j].x - x;
        const dz = treePositions[j].z - z;
        if (dx * dx + dz * dz < 6.8) {
          tooClose = true;
          break;
        }
      }
      if (!tooClose) {
        treePositions.push({
          x,
          z,
          scale: 0.78 + rng() * 0.75,
          isConifer: rng() < 0.28,
          rotY: rng() * Math.PI * 2,
          tint: rng()
        });
      }
    }

    // Add intentional hedgerow trees bordering the wheat field, sheep pastures & city edge
    const edgeClusters = [
      [-55, 8], [-56, 16], [-57, 25], [-55, 34], [-56, 44],
      [-28, -28], [-32, -16], [-34, -4], [-35, 6],
      [60, -35], [61, -22], [60, -10], [61, 4], [60, 18], [61, 32], [59, 44],
      [18, 52], [30, 53], [44, 52], [54, 51], [-44, 52], [-30, 53]
    ];
    edgeClusters.forEach((pt) => {
      if (!isBlocked(pt[0], pt[1])) {
        treePositions.push({
          x: pt[0] + (rng() - 0.5) * 1.6,
          z: pt[1] + (rng() - 0.5) * 1.6,
          scale: 0.95 + rng() * 0.55,
          isConifer: rng() < 0.35,
          rotY: rng() * Math.PI * 2,
          tint: rng()
        });
      }
    });

    const totalTrees = treePositions.length;
    const trunkGeo = new THREE.CylinderGeometry(0.18, 0.34, 2.35, 7);
    const trunkMat = mats.timberDark;
    const trunkInst = new THREE.InstancedMesh(trunkGeo, trunkMat, totalTrees);
    trunkInst.castShadow = true;
    trunkInst.receiveShadow = true;

    // 6 overlapping organic multi-lobe crown clusters per tree (zero simple cones!)
    const lobesPerTree = 6;
    const lobeGeo = makeOrganicLobeGeo(1.0, 1, 7.3);
    const foliageMat = mats.foliage.clone();
    const lobeInst = new THREE.InstancedMesh(lobeGeo, foliageMat, totalTrees * lobesPerTree);
    lobeInst.castShadow = true;
    lobeInst.receiveShadow = true;

    const dummy = new THREE.Object3D();
    const color = new THREE.Color();
    const broadleafPalette = [0x8ea352, 0x7b9144, 0x9ab059, 0x6f843b, 0xa8b55c];
    const coniferPalette = [0x4c6838, 0x3e582d, 0x567340];

    let lobeIdx = 0;
    treePositions.forEach((t, i) => {
      const s = t.scale;
      // Trunk
      dummy.position.set(t.x, 1.12 * s, t.z);
      dummy.rotation.set((rng() - 0.5) * 0.08, t.rotY, (rng() - 0.5) * 0.08);
      dummy.scale.set(s, s, s);
      dummy.updateMatrix();
      trunkInst.setMatrixAt(i, dummy.matrix);

      const palette = t.isConifer ? coniferPalette : broadleafPalette;
      const baseHex = palette[Math.floor(t.tint * palette.length) % palette.length];

      if (!t.isConifer) {
        // Broadleaf oak/beech: wide billowing multi-sphere canopy of 6 overlapping lobes
        const offsets = [
          [0.0, 2.85, 0.0, 1.38, 1.05, 1.38],
          [-0.85, 2.38, 0.52, 1.05, 0.88, 1.02],
          [0.88, 2.42, -0.46, 1.08, 0.90, 1.04],
          [0.44, 2.55, 0.82, 0.96, 0.84, 0.98],
          [-0.52, 2.48, -0.78, 1.00, 0.86, 0.96],
          [0.12, 3.45, -0.10, 0.98, 0.82, 0.96]
        ];
        offsets.forEach((o, k) => {
          const cos = Math.cos(t.rotY);
          const sin = Math.sin(t.rotY);
          const rx = o[0] * cos - o[2] * sin;
          const rz = o[0] * sin + o[2] * cos;
          dummy.position.set(t.x + rx * s, o[1] * s, t.z + rz * s);
          dummy.rotation.set(k * 0.7, t.rotY + k * 1.1, k * 0.4);
          dummy.scale.set(o[3] * s, o[4] * s, o[5] * s);
          dummy.updateMatrix();
          lobeInst.setMatrixAt(lobeIdx, dummy.matrix);
          color.setHex(baseHex).offsetHSL(0, 0, (k === 5 ? 0.05 : (k % 2 === 0 ? 0.02 : -0.04)));
          lobeInst.setColorAt(lobeIdx, color);
          lobeIdx++;
        });
      } else {
        // Irregular layered conifer built from stacked ruffled polyhedral bough clusters (NO smooth cone!)
        const tiers = [
          [0.0, 1.55, 0.0, 1.28, 0.65, 1.28],
          [0.14, 2.25, -0.10, 1.10, 0.62, 1.10],
          [-0.12, 2.95, 0.12, 0.92, 0.60, 0.92],
          [0.08, 3.60, 0.05, 0.74, 0.58, 0.74],
          [-0.05, 4.18, -0.04, 0.55, 0.56, 0.55],
          [0.0, 4.70, 0.0, 0.36, 0.55, 0.36]
        ];
        tiers.forEach((o, k) => {
          dummy.position.set(t.x + o[0] * s, o[1] * s, t.z + o[2] * s);
          dummy.rotation.set(0.06 * k, t.rotY + k * 0.9, -0.05 * k);
          dummy.scale.set(o[3] * s, o[4] * s, o[5] * s);
          dummy.updateMatrix();
          lobeInst.setMatrixAt(lobeIdx, dummy.matrix);
          color.setHex(baseHex).offsetHSL(0, 0, k * 0.015 - 0.03);
          lobeInst.setColorAt(lobeIdx, color);
          lobeIdx++;
        });
      }
    });

    trunkInst.instanceMatrix.needsUpdate = true;
    lobeInst.instanceMatrix.needsUpdate = true;
    if (lobeInst.instanceColor) lobeInst.instanceColor.needsUpdate = true;

    scene.add(trunkInst);
    scene.add(lobeInst);

    // Dense ground shrubs & bushes tucked along woods, fences & meadows so zero bare flat floor shows
    const bushCount = 260;
    const bushGeo = makeOrganicLobeGeo(0.55, 1, 13.7);
    const bushInst = new THREE.InstancedMesh(bushGeo, foliageMat, bushCount);
    bushInst.castShadow = true;
    bushInst.receiveShadow = true;
    let bPlaced = 0;
    for (let i = 0; i < 650 && bPlaced < bushCount; i++) {
      const x = (rng() - 0.5) * (worldW - 6);
      const z = (rng() - 0.5) * (worldD - 6);
      if (isBlocked(x, z)) continue;
      const sc = 0.65 + rng() * 0.95;
      dummy.position.set(x, 0.32 * sc, z);
      dummy.rotation.set(0, rng() * Math.PI * 2, 0);
      dummy.scale.set(sc * 1.25, sc * 0.72, sc * 1.15);
      dummy.updateMatrix();
      bushInst.setMatrixAt(bPlaced, dummy.matrix);
      color.setHex(broadleafPalette[(rng() * broadleafPalette.length) | 0]).offsetHSL(0, 0, -0.05);
      bushInst.setColorAt(bPlaced, color);
      bPlaced++;
    }
    bushInst.count = bPlaced;
    bushInst.instanceMatrix.needsUpdate = true;
    if (bushInst.instanceColor) bushInst.instanceColor.needsUpdate = true;
    scene.add(bushInst);
  }

  // 2. GOLDEN WHEAT FIELD: Dense wind-swaying 3D wheat stalks + 18 conical haystacks + wooden farm carts!
  function populateWheatField(scene, mats, wf) {
    const rng = seededRandom(777);
    const cols = 38;
    const rows = 36;
    const total = cols * rows;

    // Crossed upright sheaf tuft geometry for rich sunlit wheat depth
    const stalkGeo = new THREE.ConeGeometry(0.46, 1.05, 5);
    stalkGeo.translate(0, 0.52, 0);
    const wheatMat = mats.wheatGold.clone();
    const wheatInst = new THREE.InstancedMesh(stalkGeo, wheatMat, total);
    wheatInst.castShadow = false; // Ground texture + haystacks cast primary shadows; stalks receive sunlit contrast
    wheatInst.receiveShadow = true;

    const dummy = new THREE.Object3D();
    const color = new THREE.Color();
    const wheatData = [];
    const tones = [0xf2d97e, 0xe2c15c, 0xd4b24f, 0xc9a23d, 0xebd075];

    let idx = 0;
    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        const px = wf.x - wf.w * 0.48 + (c / (cols - 1)) * (wf.w * 0.96) + (rng() - 0.5) * 0.55;
        const pz = wf.z - wf.d * 0.48 + (r / (rows - 1)) * (wf.d * 0.96) + (rng() - 0.5) * 0.55;
        const sx = 0.85 + rng() * 0.55;
        const sy = 0.72 + rng() * 0.48;
        const rotY = rng() * Math.PI * 2;
        const phase = px * 0.19 + pz * 0.14;
        wheatData.push({ px, pz, sx, sy, rotY, phase });

        dummy.position.set(px, 0, pz);
        dummy.rotation.set(0.08, rotY, 0.06);
        dummy.scale.set(sx, sy, sx);
        dummy.updateMatrix();
        wheatInst.setMatrixAt(idx, dummy.matrix);
        color.setHex(tones[(rng() * tones.length) | 0]);
        wheatInst.setColorAt(idx, color);
        idx++;
      }
    }
    wheatInst.instanceMatrix.needsUpdate = true;
    if (wheatInst.instanceColor) wheatInst.instanceColor.needsUpdate = true;
    scene.add(wheatInst);

    // 18 Iconic Anno 1800 rounded conical haystacks with crisp shadows across the golden wheat field
    const haystackGroup = new THREE.Group();
    const hsPositions = [
      [-0.36, -0.34], [-0.14, -0.32], [0.16, -0.36], [0.34, -0.26],
      [-0.38, -0.10], [-0.18, -0.06], [0.06, -0.12], [0.28, -0.04],
      [-0.32, 0.14], [-0.08, 0.16], [0.18, 0.12], [0.36, 0.20],
      [-0.28, 0.34], [-0.02, 0.36], [0.24, 0.34], [-0.16, -0.19],
      [0.04, 0.02], [0.32, -0.16]
    ];
    hsPositions.forEach((hp) => {
      const h = new THREE.Group();
      const base = new THREE.Mesh(new THREE.CylinderGeometry(0.68, 0.82, 0.62, 10), mats.wheatGold);
      base.position.y = 0.31;
      h.add(base);
      const top = new THREE.Mesh(new THREE.ConeGeometry(0.76, 1.05, 10), mats.wheatGold);
      top.position.y = 1.12;
      h.add(top);
      h.position.set(wf.x + hp[0] * wf.w, 0, wf.z + hp[1] * wf.d);
      const sc = 0.82 + rng() * 0.42;
      h.scale.set(sc, sc, sc);
      h.traverse((m) => { if (m.isMesh) { m.castShadow = true; m.receiveShadow = true; } });
      haystackGroup.add(h);
    });
    scene.add(haystackGroup);

    return {
      update(t) {
        // Gentle traveling wind wave sweeping across the golden wheat stalks
        for (let i = 0; i < wheatData.length; i++) {
          const w = wheatData[i];
          const wave = Math.sin(t * 1.9 + w.phase) * 0.16;
          dummy.position.set(w.px, 0, w.pz);
          dummy.rotation.set(0.08 + wave, w.rotY, 0.06 + wave * 0.7);
          dummy.scale.set(w.sx, w.sy, w.sx);
          dummy.updateMatrix();
          wheatInst.setMatrixAt(i, dummy.matrix);
        }
        wheatInst.instanceMatrix.needsUpdate = true;
      }
    };
  }

  // 3. PLOWED POTATO / CROP FIELD: 3D leafy green crop rows aligned precisely with the 38 dark soil furrows!
  function populatePotatoField(scene, mats, pf) {
    const rng = seededRandom(9090);
    const numRows = 38;
    const plantsPerRow = 34;
    const total = numRows * plantsPerRow;

    const bushGeo = new THREE.IcosahedronGeometry(0.24, 0);
    const plantMat = new THREE.MeshStandardMaterial({
      map: mats.foliage.map,
      bumpMap: mats.foliage.bumpMap,
      bumpScale: 0.16,
      roughness: 0.88,
      metalness: 0.02
    });
    const inst = new THREE.InstancedMesh(bushGeo, plantMat, total);
    inst.castShadow = true;
    inst.receiveShadow = true;

    const dummy = new THREE.Object3D();
    const color = new THREE.Color();
    const greens = [0x4d612d, 0x5c7235, 0x415224, 0x677e3b];
    const stepX = pf.w / numRows;

    let idx = 0;
    for (let r = 0; r < numRows; r++) {
      const rx = pf.x - pf.w * 0.5 + (r + 0.56) * stepX;
      for (let p = 0; p < plantsPerRow; p++) {
        const rz = pf.z - pf.d * 0.48 + (p / (plantsPerRow - 1)) * (pf.d * 0.96) + (rng() - 0.5) * 0.35;
        const sc = 0.72 + rng() * 0.58;
        dummy.position.set(rx + (rng() - 0.5) * 0.12, 0.16 * sc, rz);
        dummy.rotation.set(rng(), rng() * Math.PI, rng());
        dummy.scale.set(sc * 1.15, sc * 0.78, sc * 1.15);
        dummy.updateMatrix();
        inst.setMatrixAt(idx, dummy.matrix);
        color.setHex(greens[(rng() * greens.length) | 0]);
        inst.setColorAt(idx, color);
        idx++;
      }
    }
    inst.instanceMatrix.needsUpdate = true;
    if (inst.instanceColor) inst.instanceColor.needsUpdate = true;
    scene.add(inst);

    // Harvest crates & potato sacks scattered in the field just like the screenshot
    for (let i = 0; i < 10; i++) {
      const crate = new THREE.Mesh(new THREE.BoxGeometry(0.58, 0.46, 0.52), mats.timberBarn);
      crate.position.set(
        pf.x + (rng() - 0.5) * pf.w * 0.82,
        0.23,
        pf.z + (rng() - 0.5) * pf.d * 0.82
      );
      crate.rotation.y = rng() * Math.PI;
      crate.castShadow = true;
      crate.receiveShadow = true;
      scene.add(crate);
    }
  }

  // 4. ENCLOSED SHEEP PASTURES: Crisp wooden post-and-rail fences + 85+ animated grazing white sheep!
  function populatePastures(scene, mats, pastures) {
    const rng = seededRandom(5555);
    const fenceGroup = new THREE.Group();
    const postGeo = new THREE.BoxGeometry(0.11, 0.62, 0.11);

    pastures.forEach((p) => {
      const halfW = p.w * 0.5;
      const halfD = p.d * 0.5;

      // Top & bottom horizontal rails
      for (const sz of [-1, 1]) {
        const z = p.z + sz * halfD;
        for (const rh of [0.22, 0.44]) {
          const rail = new THREE.Mesh(new THREE.BoxGeometry(p.w, 0.07, 0.06), mats.timberBarn);
          rail.position.set(p.x, rh, z);
          fenceGroup.add(rail);
        }
        const postsX = Math.max(4, Math.round(p.w / 2.2));
        for (let i = 0; i <= postsX; i++) {
          const post = new THREE.Mesh(postGeo, mats.timberDark);
          post.position.set(p.x - halfW + (p.w * i) / postsX, 0.31, z);
          fenceGroup.add(post);
        }
      }
      // Left & right rails
      for (const sx of [-1, 1]) {
        const x = p.x + sx * halfW;
        for (const rh of [0.22, 0.44]) {
          const rail = new THREE.Mesh(new THREE.BoxGeometry(0.06, 0.07, p.d), mats.timberBarn);
          rail.position.set(x, rh, p.z);
          fenceGroup.add(rail);
        }
        const postsZ = Math.max(4, Math.round(p.d / 2.2));
        for (let i = 1; i < postsZ; i++) {
          const post = new THREE.Mesh(postGeo, mats.timberDark);
          post.position.set(x, 0.31, p.z - halfD + (p.d * i) / postsZ);
          fenceGroup.add(post);
        }
      }
    });
    fenceGroup.traverse((m) => { if (m.isMesh) { m.castShadow = true; m.receiveShadow = true; } });
    scene.add(fenceGroup);

    // Multi-part fluffy white sheep flocks grazing inside all 6 pastures
    const woolMat = new THREE.MeshStandardMaterial({ color: 0xf0ebe0, roughness: 0.94, metalness: 0.0 });
    const headMat = new THREE.MeshStandardMaterial({ color: 0x302b26, roughness: 0.90, metalness: 0.0 });
    const sheepList = [];

    pastures.forEach((p) => {
      const count = 14;
      for (let i = 0; i < count; i++) {
        let sx, sz;
        // Keep sheep in pasture grass outside central barn footprint
        for (let tries = 0; tries < 12; tries++) {
          sx = p.x + (rng() - 0.5) * (p.w - 1.8);
          sz = p.z + (rng() - 0.5) * (p.d - 1.8);
          if (Math.hypot(sx - p.x, sz - p.z) > 3.1) break;
        }
        const sg = new THREE.Group();
        const body = new THREE.Mesh(new THREE.IcosahedronGeometry(0.26, 1), woolMat);
        body.scale.set(1.0, 0.92, 1.38);
        body.position.y = 0.30;
        sg.add(body);

        const head = new THREE.Mesh(new THREE.BoxGeometry(0.16, 0.16, 0.22), headMat);
        head.position.set(0, 0.34, 0.34);
        sg.add(head);

        sg.position.set(sx, 0, sz);
        sg.rotation.y = rng() * Math.PI * 2;
        sg.traverse((m) => { if (m.isMesh) { m.castShadow = true; m.receiveShadow = true; } });
        scene.add(sg);

        sheepList.push({
          mesh: sg,
          homeX: sx,
          homeZ: sz,
          radius: 0.65 + rng() * 0.9,
          speed: 0.25 + rng() * 0.35,
          phase: rng() * Math.PI * 2
        });
      }
    });

    return {
      update(t) {
        for (let i = 0; i < sheepList.length; i++) {
          const s = sheepList[i];
          const ang = t * s.speed + s.phase;
          const nx = s.homeX + Math.cos(ang) * s.radius;
          const nz = s.homeZ + Math.sin(ang * 0.7) * s.radius;
          const dx = nx - s.mesh.position.x;
          const dz = nz - s.mesh.position.z;
          s.mesh.position.x = nx;
          s.mesh.position.z = nz;
          s.mesh.position.y = Math.abs(Math.sin(t * 2.4 + s.phase)) * 0.04;
          if (dx * dx + dz * dz > 0.000001) {
            s.mesh.rotation.y = Math.atan2(dx, dz);
          }
        }
      }
    };
  }

  // 5. WOODEN FARM WAGONS + STROLLING ANIMATED VILLAGERS ALONG ROADS & MARKETPLACE
  function buildWoodenCart(mats, x, z, rotY, loadedWithHay) {
    const g = new THREE.Group();
    const bed = new THREE.Mesh(new THREE.BoxGeometry(1.15, 0.38, 1.95), mats.timberBarn);
    bed.position.y = 0.56;
    g.add(bed);

    const wheelGeo = new THREE.CylinderGeometry(0.36, 0.36, 0.11, 10);
    wheelGeo.rotateZ(Math.PI * 0.5);
    [[-0.64, -0.58], [0.64, -0.58], [-0.64, 0.58], [0.64, 0.58]].forEach((wp) => {
      const w = new THREE.Mesh(wheelGeo, mats.timberDark);
      w.position.set(wp[0], 0.36, wp[1]);
      g.add(w);
    });

    // Harness shafts
    for (const sx of [-0.32, 0.32]) {
      const shaft = new THREE.Mesh(new THREE.BoxGeometry(0.08, 0.08, 1.05), mats.timberDark);
      shaft.position.set(sx, 0.52, 1.45);
      g.add(shaft);
    }

    if (loadedWithHay) {
      const load = new THREE.Mesh(new THREE.IcosahedronGeometry(0.62, 1), mats.wheatGold);
      load.scale.set(0.95, 0.65, 1.45);
      load.position.set(0, 0.92, 0);
      g.add(load);
    } else {
      const b1 = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.26, 0.52, 8), mats.timberDark);
      b1.position.set(-0.22, 0.94, -0.24);
      g.add(b1);
      const c1 = new THREE.Mesh(new THREE.BoxGeometry(0.46, 0.44, 0.52), mats.timberBarn);
      c1.position.set(0.24, 0.92, 0.28);
      g.add(c1);
    }

    g.position.set(x, 0, z);
    g.rotation.y = rotY;
    g.traverse((m) => { if (m.isMesh) { m.castShadow = true; m.receiveShadow = true; } });
    return g;
  }

  function populatePropsAndVillagers(scene, mats, layout) {
    const rng = seededRandom(2026);

    // Park 12 detailed wooden farm wagons / merchant carts around roads, market, grain barn, wheat field & pastures
    const carts = [
      [-15.5, 14.5, 0.3, true],
      [-16.2, 26.5, -0.2, true],
      [-4.8, 3.2, 1.55, false],
      [6.2, 4.4, 0.15, false],
      [14.5, 10.2, 1.58, false],
      [-10.2, -9.8, 0.05, false],
      [21.0, -5.2, 1.62, false],
      [28.5, 13.8, 0.12, true],
      [-28.0, 12.2, 1.48, true],
      [3.5, 42.5, 0.4, false],
      [-22.0, 39.5, -0.35, false],
      [16.0, -21.0, 1.52, false]
    ];
    carts.forEach((c) => scene.add(buildWoodenCart(mats, c[0], c[1], c[2], c[3])));

    // 60 Animated strolling villagers along the unpaved dirt roads & bustling marketplace square
    const tunicColors = [0x6e4736, 0x3b536b, 0x7d653e, 0x526341, 0x873c34, 0x9b8b72, 0x45454a];
    const headMat = new THREE.MeshStandardMaterial({ color: 0xe2bc98, roughness: 0.85 });
    const hatMat = new THREE.MeshStandardMaterial({ color: 0x3c2e22, roughness: 0.9 });
    const tunicMats = tunicColors.map((hex) => new THREE.MeshStandardMaterial({ color: hex, roughness: 0.88 }));

    const villagers = [];
    for (let i = 0; i < 60; i++) {
      const road = layout.roads[i % layout.roads.length];
      const vg = new THREE.Group();
      const body = new THREE.Mesh(
        new THREE.CylinderGeometry(0.11, 0.17, 0.54, 6),
        tunicMats[i % tunicMats.length]
      );
      body.position.y = 0.30;
      vg.add(body);
      const head = new THREE.Mesh(new THREE.SphereGeometry(0.11, 6, 6), headMat);
      head.position.y = 0.66;
      vg.add(head);
      if (i % 2 === 0) {
        const hat = new THREE.Mesh(new THREE.CylinderGeometry(0.13, 0.16, 0.07, 6), hatMat);
        hat.position.y = 0.76;
        vg.add(hat);
      }
      vg.traverse((m) => { if (m.isMesh) { m.castShadow = true; } });
      scene.add(vg);

      const dx = road.x2 - road.x1;
      const dz = road.z2 - road.z1;
      const len = Math.hypot(dx, dz) || 1;
      const nx = -dz / len;
      const nz = dx / len;
      const lane = (rng() - 0.5) * road.w * 0.58;

      villagers.push({
        mesh: vg,
        x1: road.x1 + nx * lane,
        z1: road.z1 + nz * lane,
        x2: road.x2 + nx * lane,
        z2: road.z2 + nz * lane,
        t: rng(),
        dir: rng() > 0.5 ? 1 : -1,
        speed: (0.9 + rng() * 0.9) / len,
        bobPhase: rng() * Math.PI * 2
      });
    }

    return {
      update(dt, elapsed) {
        for (let i = 0; i < villagers.length; i++) {
          const v = villagers[i];
          v.t += v.dir * v.speed * dt;
          if (v.t > 1) { v.t = 1; v.dir = -1; }
          else if (v.t < 0) { v.t = 0; v.dir = 1; }
          const px = v.x1 + (v.x2 - v.x1) * v.t;
          const pz = v.z1 + (v.z2 - v.z1) * v.t;
          v.mesh.position.set(px, Math.abs(Math.sin(elapsed * 7.5 + v.bobPhase)) * 0.055, pz);
          v.mesh.rotation.y = Math.atan2((v.x2 - v.x1) * v.dir, (v.z2 - v.z1) * v.dir);
        }
      }
    };
  }

  // 6. SOFT RISING CHIMNEY SMOKE PUFFS (Atmospheric European town life!)
  function createChimneySmokeSystem(scene, smokeOrigins) {
    const puffs = [];
    const geo = new THREE.IcosahedronGeometry(0.28, 1);
    const mat = new THREE.MeshStandardMaterial({
      color: 0xe6e4de,
      roughness: 1.0,
      transparent: true,
      opacity: 0.34,
      depthWrite: false
    });

    smokeOrigins.slice(0, 26).forEach((origin, idx) => {
      for (let k = 0; k < 3; k++) {
        const m = new THREE.Mesh(geo, mat);
        scene.add(m);
        puffs.push({
          mesh: m,
          origin,
          age: (k / 3 + (idx * 0.17)) % 1.0,
          speed: 0.16 + (idx % 4) * 0.025
        });
      }
    });

    return {
      update(dt) {
        for (let i = 0; i < puffs.length; i++) {
          const p = puffs[i];
          p.age = (p.age + dt * p.speed) % 1.0;
          const rise = p.age * 4.4;
          const driftX = p.age * 2.2;
          const driftZ = p.age * 1.4;
          p.mesh.position.set(p.origin.x + driftX, p.origin.y + rise, p.origin.z + driftZ);
          const sc = 0.55 + p.age * 2.1;
          p.mesh.scale.set(sc, sc * 0.82, sc);
        }
      }
    };
  }

  window.AnnoEnv = {
    populateForests,
    populateWheatField,
    populatePotatoField,
    populatePastures,
    populatePropsAndVillagers,
    createChimneySmokeSystem
  };
})();
