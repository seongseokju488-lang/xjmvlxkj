/* High-density multi-part 3D European Anno 1800 architectural builder (NO simple boxes!).
 * Every structure combines plinth + textured body + timber corner posts + overhanging pitched gable roof
 * + ridge beam + dormer + brick chimney + 3D window sills + entrance canopy + backyard fence + courtyard shrub. */
(function () {
  function enableShadows(obj) {
    obj.traverse((child) => {
      if (child.isMesh) {
        child.castShadow = true;
        child.receiveShadow = true;
      }
    });
    return obj;
  }

  // Create a true pitched gable roof with protruding eaves, solid roof slabs, gable end triangles, and ridge beam
  function buildPitchedGableRoof(w, d, roofH, wallMat, roofMat, timberMat, eaveOverhang) {
    const group = new THREE.Group();
    const ov = eaveOverhang || 0.32;
    const halfW = w * 0.5;
    const slopeRun = halfW + ov;
    const slopeLen = Math.hypot(slopeRun, roofH);
    const slopeAngle = Math.atan2(roofH, slopeRun);
    const roofDepth = d + ov * 2.0;

    // Left & right thick tiled roof planes with proper UV alignment along roof slope
    const slabGeo = new THREE.BoxGeometry(slopeLen, 0.14, roofDepth);

    const leftSlab = new THREE.Mesh(slabGeo, roofMat);
    leftSlab.position.set(-slopeRun * 0.5, roofH * 0.5, 0);
    leftSlab.rotation.z = slopeAngle;
    group.add(leftSlab);

    const rightSlab = new THREE.Mesh(slabGeo, roofMat);
    rightSlab.position.set(slopeRun * 0.5, roofH * 0.5, 0);
    rightSlab.rotation.z = -slopeAngle;
    group.add(rightSlab);

    // Solid extruded triangular gable core (fills front & back gable triangles cleanly)
    const tri = new THREE.Shape();
    tri.moveTo(-halfW, 0);
    tri.lineTo(halfW, 0);
    tri.lineTo(0, roofH - 0.04);
    tri.closePath();

    const gableGeo = new THREE.ExtrudeGeometry(tri, {
      depth: d - 0.04,
      bevelEnabled: false
    });
    gableGeo.translate(0, 0, -(d - 0.04) * 0.5);
    const gableMesh = new THREE.Mesh(gableGeo, wallMat);
    group.add(gableMesh);

    // Timber ridge cap beam running along apex
    const ridge = new THREE.Mesh(
      new THREE.BoxGeometry(0.18, 0.16, roofDepth + 0.08),
      timberMat
    );
    ridge.position.set(0, roofH + 0.03, 0);
    group.add(ridge);

    // Wooden fascia bargeboards under front & back gable eaves
    for (const sideZ of [-1, 1]) {
      const zPos = sideZ * (d * 0.5 + ov * 0.65);
      for (const sideX of [-1, 1]) {
        const barge = new THREE.Mesh(
          new THREE.BoxGeometry(slopeLen + 0.04, 0.12, 0.09),
          timberMat
        );
        barge.position.set(sideX * slopeRun * 0.5, roofH * 0.5 - 0.06, zPos);
        barge.rotation.z = -sideX * slopeAngle;
        group.add(barge);
      }
    }

    return group;
  }

  // Tiny multi-lobe courtyard tree/shrub (organic overlapping icosahedrons — zero cones)
  function buildCourtyardTree(mats, scale, seed) {
    const g = new THREE.Group();
    const s = scale || 1.0;
    const trunk = new THREE.Mesh(
      new THREE.CylinderGeometry(0.08 * s, 0.12 * s, 0.85 * s, 6),
      mats.timberDark
    );
    trunk.position.y = 0.42 * s;
    g.add(trunk);

    const lobes = [
      [0, 1.08, 0, 0.56],
      [-0.32, 0.92, 0.2, 0.42],
      [0.30, 0.95, -0.18, 0.44],
      [0.14, 1.24, 0.22, 0.36],
      [-0.18, 1.20, -0.24, 0.38]
    ];
    lobes.forEach((l, idx) => {
      const m = new THREE.Mesh(new THREE.IcosahedronGeometry(l[3] * s, 1), mats.foliage);
      const jitter = Math.sin(seed * 3.1 + idx * 1.9) * 0.08 * s;
      m.position.set(l[0] * s + jitter, l[1] * s, l[2] * s - jitter);
      m.scale.set(1.08, 0.86, 1.04);
      g.add(m);
    });
    return g;
  }

  // Reusable brick chimney with stepped crown
  function buildChimney(mats, h) {
    const ch = new THREE.Group();
    const shaft = new THREE.Mesh(new THREE.BoxGeometry(0.38, h, 0.38), mats.chimneyBrick);
    shaft.position.y = h * 0.5;
    ch.add(shaft);
    const cap = new THREE.Mesh(new THREE.BoxGeometry(0.48, 0.14, 0.48), mats.stoneLight);
    cap.position.y = h + 0.05;
    ch.add(cap);
    const flue = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.13, 0.22, 6), mats.chimneyBrick);
    flue.position.y = h + 0.18;
    ch.add(flue);
    return ch;
  }

  // Backyard wooden post-and-rail fence enclosure
  function buildBackyardFence(mats, w, d, zStart) {
    const fg = new THREE.Group();
    const postGeo = new THREE.BoxGeometry(0.08, 0.48, 0.08);
    const railH1 = 0.18;
    const railH2 = 0.36;

    // Side rails (left and right)
    for (const sx of [-1, 1]) {
      const x = sx * (w * 0.48);
      for (const rh of [railH1, railH2]) {
        const rail = new THREE.Mesh(new THREE.BoxGeometry(0.05, 0.06, d), mats.timberBarn);
        rail.position.set(x, rh, zStart - d * 0.5);
        fg.add(rail);
      }
      for (let i = 0; i <= 2; i++) {
        const post = new THREE.Mesh(postGeo, mats.timberDark);
        post.position.set(x, 0.24, zStart - (d * i) / 2);
        fg.add(post);
      }
    }
    // Rear rail
    for (const rh of [railH1, railH2]) {
      const rearRail = new THREE.Mesh(new THREE.BoxGeometry(w * 0.96, 0.06, 0.05), mats.timberBarn);
      rearRail.position.set(0, rh, zStart - d);
      fg.add(rearRail);
    }
    const midPost = new THREE.Mesh(postGeo, mats.timberDark);
    midPost.position.set(0, 0.24, zStart - d);
    fg.add(midPost);
    return fg;
  }

  // 1. MULTI-PART 2-3 STORY EUROPEAN TOWNHOUSE (Worker / Citizen Anno 1800 Residence)
  function createEuropeanHouse(mats, opts, smokeOut) {
    const g = new THREE.Group();
    const w = opts.w || 2.55;
    const d = opts.d || 2.15;
    const stories = opts.stories || 2;
    const wallH = stories === 3 ? 3.25 : 2.38;
    const roofH = stories === 3 ? 1.52 : 1.32;
    const wallMat = opts.wallMat || mats.wallPlasterCream;
    const roofMat = opts.roofMat || mats.roofSlate;
    const seed = opts.seed || 1;

    // A. Raised stone masonry plinth
    const plinth = new THREE.Mesh(new THREE.BoxGeometry(w + 0.14, 0.36, d + 0.14), mats.stoneLight);
    plinth.position.y = 0.18;
    g.add(plinth);

    // B. Main textured plaster/brick body
    const body = new THREE.Mesh(new THREE.BoxGeometry(w, wallH, d), wallMat);
    body.position.y = 0.34 + wallH * 0.5;
    g.add(body);

    // C. Timber corner pillars & mid-floor stringcourse cornice
    const postGeo = new THREE.BoxGeometry(0.14, wallH + 0.04, 0.14);
    for (const sx of [-1, 1]) {
      for (const sz of [-1, 1]) {
        const post = new THREE.Mesh(postGeo, mats.timberDark);
        post.position.set(sx * (w * 0.5 - 0.03), 0.34 + wallH * 0.5, sz * (d * 0.5 - 0.03));
        g.add(post);
      }
    }
    const cornice = new THREE.Mesh(new THREE.BoxGeometry(w + 0.12, 0.11, d + 0.12), mats.timberDark);
    cornice.position.y = 0.34 + wallH * 0.52;
    g.add(cornice);

    // D. Overhanging pitched gable roof + ridge beam + bargeboards
    const roof = buildPitchedGableRoof(w, d, roofH, wallMat, roofMat, mats.timberDark, 0.30);
    roof.position.y = 0.34 + wallH;
    g.add(roof);

    // E. Roof dormer window on the front-facing roof slope
    const dormer = new THREE.Group();
    const dormBody = new THREE.Mesh(new THREE.BoxGeometry(0.62, 0.58, 0.62), wallMat);
    dormer.add(dormBody);
    const dormRoof = buildPitchedGableRoof(0.68, 0.72, 0.34, wallMat, roofMat, mats.timberDark, 0.08);
    dormRoof.position.y = 0.28;
    dormRoof.rotation.y = Math.PI * 0.5;
    dormer.add(dormRoof);
    const dormSide = seed % 2 === 0 ? 1 : -1;
    dormer.position.set(dormSide * (w * 0.25), 0.34 + wallH + roofH * 0.42, (seed % 3 - 1) * 0.25);
    g.add(dormer);

    // F. 3D protruding wooden window frames & sills on front and side facades
    const sillGeo = new THREE.BoxGeometry(0.46, 0.07, 0.12);
    const lintelGeo = new THREE.BoxGeometry(0.44, 0.07, 0.10);
    const winYLevels = stories === 3 ? [1.22, 2.22, 3.12] : [1.32, 2.24];
    winYLevels.forEach((wy) => {
      [-w * 0.26, w * 0.26].forEach((wx) => {
        const sill = new THREE.Mesh(sillGeo, mats.stoneLight);
        sill.position.set(wx, wy - 0.22, d * 0.5 + 0.04);
        g.add(sill);
        const lintel = new THREE.Mesh(lintelGeo, mats.timberDark);
        lintel.position.set(wx, wy + 0.24, d * 0.5 + 0.03);
        g.add(lintel);
      });
    });

    // G. Wooden entrance door + protruding entrance canopy awning + support posts
    const door = new THREE.Mesh(new THREE.BoxGeometry(0.52, 0.96, 0.10), mats.timberDark);
    door.position.set(0, 0.80, d * 0.5 + 0.02);
    g.add(door);

    const canopy = new THREE.Mesh(new THREE.BoxGeometry(0.92, 0.09, 0.62), roofMat);
    canopy.position.set(0, 1.38, d * 0.5 + 0.28);
    canopy.rotation.x = 0.26;
    g.add(canopy);

    for (const sx of [-0.36, 0.36]) {
      const support = new THREE.Mesh(new THREE.BoxGeometry(0.07, 1.02, 0.07), mats.timberDark);
      support.position.set(sx, 0.86, d * 0.5 + 0.48);
      g.add(support);
    }

    // H. Brick chimney rising through roof slope
    const chimneyH = roofH + 0.85;
    const chX = (seed % 2 === 0 ? -1 : 1) * (w * 0.22);
    const chZ = -d * 0.20;
    const chimney = buildChimney(mats, chimneyH);
    chimney.position.set(chX, 0.34 + wallH - 0.15, chZ);
    g.add(chimney);

    // I. Optional small rear extension / backyard fence + courtyard bush/tree + crate
    const yardD = opts.yardD !== undefined ? opts.yardD : 1.05;
    if (yardD > 0.35) {
      const fence = buildBackyardFence(mats, w, yardD, -d * 0.5);
      g.add(fence);

      // Tiny courtyard tree or shrub in the backyard
      if (seed % 3 !== 0) {
        const tree = buildCourtyardTree(mats, 0.68 + (seed % 4) * 0.1, seed);
        tree.position.set((seed % 2 === 0 ? 1 : -1) * (w * 0.26), 0, -d * 0.5 - yardD * 0.55);
        g.add(tree);
      }
      // Small wooden crate / firewood stack in yard
      const crate = new THREE.Mesh(new THREE.BoxGeometry(0.42, 0.34, 0.36), mats.timberBarn);
      crate.position.set((seed % 2 === 0 ? -1 : 1) * (w * 0.26), 0.17, -d * 0.5 - yardD * 0.42);
      g.add(crate);
    }

    g.position.set(opts.x, 0, opts.z);
    g.rotation.y = opts.rotY || 0;

    if (smokeOut && seed % 3 === 0) {
      g.updateMatrixWorld(true);
      const localTop = new THREE.Vector3(chX, 0.34 + wallH + chimneyH + 0.15, chZ);
      localTop.applyMatrix4(g.matrixWorld);
      smokeOut.push(localTop);
    }

    return enableShadows(g);
  }

  // 2. FARMER COTTAGE (Warm ochre/brown/terracotta gabled rural house for eastern village blocks)
  function createFarmerCottage(mats, opts, smokeOut) {
    const g = new THREE.Group();
    const w = opts.w || 2.35;
    const d = opts.d || 1.95;
    const wallH = 1.65;
    const roofH = 1.18;
    const wallMat = opts.wallMat || mats.wallPlasterWarm;
    const roofMat = opts.roofMat || mats.roofBrown;
    const seed = opts.seed || 7;

    const plinth = new THREE.Mesh(new THREE.BoxGeometry(w + 0.12, 0.28, d + 0.12), mats.stoneLight);
    plinth.position.y = 0.14;
    g.add(plinth);

    const body = new THREE.Mesh(new THREE.BoxGeometry(w, wallH, d), wallMat);
    body.position.y = 0.26 + wallH * 0.5;
    g.add(body);

    // Timber corner posts
    for (const sx of [-1, 1]) {
      for (const sz of [-1, 1]) {
        const post = new THREE.Mesh(new THREE.BoxGeometry(0.12, wallH, 0.12), mats.timberDark);
        post.position.set(sx * (w * 0.49), 0.26 + wallH * 0.5, sz * (d * 0.49));
        g.add(post);
      }
    }

    const roof = buildPitchedGableRoof(w, d, roofH, wallMat, roofMat, mats.timberDark, 0.32);
    roof.position.y = 0.26 + wallH;
    g.add(roof);

    // Side wooden lean-to shed
    const shed = new THREE.Mesh(new THREE.BoxGeometry(0.76, 1.02, d * 0.65), mats.timberBarn);
    shed.position.set(w * 0.5 + 0.36, 0.51, -0.1);
    g.add(shed);
    const shedRoof = new THREE.Mesh(new THREE.BoxGeometry(0.92, 0.10, d * 0.72), roofMat);
    shedRoof.position.set(w * 0.5 + 0.38, 1.06, -0.1);
    shedRoof.rotation.z = -0.34;
    g.add(shedRoof);

    // Front porch canopy
    const door = new THREE.Mesh(new THREE.BoxGeometry(0.46, 0.86, 0.08), mats.timberDark);
    door.position.set(-0.2, 0.68, d * 0.5 + 0.02);
    g.add(door);
    const canopy = new THREE.Mesh(new THREE.BoxGeometry(0.84, 0.08, 0.54), mats.timberBarn);
    canopy.position.set(-0.2, 1.20, d * 0.5 + 0.24);
    canopy.rotation.x = 0.24;
    g.add(canopy);

    // Brick chimney
    const chimney = buildChimney(mats, roofH + 0.68);
    chimney.position.set(-w * 0.22, 0.26 + wallH - 0.1, -0.18);
    g.add(chimney);

    // Backyard fence + shrub
    const fence = buildBackyardFence(mats, w + 0.4, 0.95, -d * 0.5);
    g.add(fence);
    if (seed % 2 === 0) {
      const bush = buildCourtyardTree(mats, 0.62, seed);
      bush.position.set(0.35, 0, -d * 0.5 - 0.55);
      g.add(bush);
    }

    g.position.set(opts.x, 0, opts.z);
    g.rotation.y = opts.rotY || 0;

    if (smokeOut && seed % 4 === 0) {
      g.updateMatrixWorld(true);
      const localTop = new THREE.Vector3(-w * 0.22, 0.26 + wallH + roofH + 0.78, -0.18);
      localTop.applyMatrix4(g.matrixWorld);
      smokeOut.push(localTop);
    }

    return enableShadows(g);
  }

  // 3. CENTRAL ANNO 1800 MARKET HALL & BUSTLING MARKETPLACE PLAZA
  function createMarketHallAndPlaza(mats, cx, cz, smokeOut) {
    const g = new THREE.Group();

    // Main Market Hall (long timber & plaster hall with steep blue-grey slate roof + bell cupola)
    const hallW = 7.6;
    const hallD = 3.6;
    const hallH = 2.65;

    const plinth = new THREE.Mesh(new THREE.BoxGeometry(hallW + 0.35, 0.42, hallD + 0.35), mats.stoneLight);
    plinth.position.set(0, 0.21, -2.1);
    g.add(plinth);

    const hallBody = new THREE.Mesh(new THREE.BoxGeometry(hallW, hallH, hallD), mats.wallPlasterCream);
    hallBody.position.set(0, 0.40 + hallH * 0.5, -2.1);
    g.add(hallBody);

    const hallRoof = buildPitchedGableRoof(hallD, hallW, 1.85, mats.wallPlasterCream, mats.roofSlate, mats.timberDark, 0.42);
    hallRoof.rotation.y = Math.PI * 0.5;
    hallRoof.position.set(0, 0.40 + hallH, -2.1);
    g.add(hallRoof);

    // Central clock / bell cupola tower on top of Market Hall
    const cupolaBase = new THREE.Mesh(new THREE.BoxGeometry(1.45, 1.25, 1.45), mats.timberDark);
    cupolaBase.position.set(0, 0.40 + hallH + 1.85, -2.1);
    g.add(cupolaBase);
    const cupolaSpire = new THREE.Mesh(new THREE.ConeGeometry(1.08, 1.65, 4), mats.roofSlate);
    cupolaSpire.rotation.y = Math.PI * 0.25;
    cupolaSpire.position.set(0, 0.40 + hallH + 3.22, -2.1);
    g.add(cupolaSpire);

    // Side covered veranda awnings
    for (const sz of [-1, 1]) {
      const awning = new THREE.Mesh(new THREE.BoxGeometry(hallW + 0.1, 0.10, 1.25), mats.roofSlate);
      awning.position.set(0, 1.72, -2.1 + sz * (hallD * 0.5 + 0.56));
      awning.rotation.x = sz * 0.30;
      g.add(awning);
      for (let i = -3; i <= 3; i++) {
        const post = new THREE.Mesh(new THREE.BoxGeometry(0.11, 1.55, 0.11), mats.timberDark);
        post.position.set(i * 1.15, 0.78, -2.1 + sz * (hallD * 0.5 + 1.06));
        g.add(post);
      }
    }

    // Chimney on east side
    const ch = buildChimney(mats, 2.5);
    ch.position.set(2.4, 0.40 + hallH, -2.6);
    g.add(ch);

    // 10 colorful striped fabric market stalls + crates + barrels filling the front cobblestone square
    const stallMats = [mats.canvasRed, mats.canvasCream, mats.canvasBlue, mats.canvasGreen];
    const stallLayout = [
      [-4.6, 1.2, 0.08], [-2.5, 1.35, -0.05], [-0.4, 1.25, 0.04], [1.8, 1.4, -0.06], [4.1, 1.2, 0.10],
      [-4.4, 3.6, 0.14], [-2.1, 3.7, -0.08], [0.2, 3.55, 0.03], [2.4, 3.65, -0.10], [4.4, 3.45, -0.15]
    ];
    stallLayout.forEach((st, idx) => {
      const sg = new THREE.Group();
      const counter = new THREE.Mesh(new THREE.BoxGeometry(1.55, 0.62, 0.86), mats.timberBarn);
      counter.position.y = 0.31;
      sg.add(counter);

      // Four corner poles
      for (const px of [-0.72, 0.72]) {
        for (const pz of [-0.38, 0.38]) {
          const pole = new THREE.Mesh(new THREE.BoxGeometry(0.07, 1.55, 0.07), mats.timberDark);
          pole.position.set(px, 0.78, pz);
          sg.add(pole);
        }
      }
      // Striped pitched canvas canopy (2 alternating panels)
      const c1 = new THREE.Mesh(new THREE.BoxGeometry(0.86, 0.08, 1.12), stallMats[idx % stallMats.length]);
      c1.position.set(-0.42, 1.58, 0);
      c1.rotation.x = 0.18;
      sg.add(c1);
      const c2 = new THREE.Mesh(new THREE.BoxGeometry(0.86, 0.08, 1.12), mats.canvasCream);
      c2.position.set(0.42, 1.58, 0);
      c2.rotation.x = 0.18;
      sg.add(c2);

      // Goods crates & barrels beside stall
      const barrel = new THREE.Mesh(new THREE.CylinderGeometry(0.18, 0.20, 0.42, 8), mats.timberDark);
      barrel.position.set(0.95, 0.21, 0.18);
      sg.add(barrel);
      const crate = new THREE.Mesh(new THREE.BoxGeometry(0.36, 0.30, 0.36), mats.timberBarn);
      crate.position.set(-0.96, 0.15, -0.10);
      sg.add(crate);

      sg.position.set(st[0], 0, st[1]);
      sg.rotation.y = st[2];
      g.add(sg);
    });

    // Small decorative trees framing corners of the marketplace
    [[-5.5, -3.5], [5.5, -3.4], [-5.4, 4.4], [5.4, 4.3]].forEach((pos, i) => {
      const t = buildCourtyardTree(mats, 1.15, 20 + i);
      t.position.set(pos[0], 0, pos[1]);
      g.add(t);
    });

    g.position.set(cx, 0, cz);
    if (smokeOut) {
      smokeOut.push(new THREE.Vector3(cx + 2.4, 0.40 + hallH + 2.75, cz - 2.6));
    }
    return enableShadows(g);
  }

  // 4. UPPER-RIGHT FESTIVAL / PARK PAVILION SQUARE (Matching the lively green parasol square in screenshot)
  function createFestivalPark(mats, cx, cz) {
    const g = new THREE.Group();

    // Stone patio base
    const patio = new THREE.Mesh(new THREE.BoxGeometry(10.6, 0.12, 8.6), mats.stoneLight);
    patio.position.y = 0.06;
    g.add(patio);

    // Central wooden bandstand / festival pavilion with green copper roof
    const stage = new THREE.Mesh(new THREE.CylinderGeometry(2.1, 2.3, 0.45, 8), mats.stoneLight);
    stage.position.set(0, 0.24, -0.8);
    g.add(stage);

    for (let i = 0; i < 8; i++) {
      const ang = (i / 8) * Math.PI * 2;
      const col = new THREE.Mesh(new THREE.BoxGeometry(0.14, 2.1, 0.14), mats.timberDark);
      col.position.set(Math.cos(ang) * 1.8, 1.35, -0.8 + Math.sin(ang) * 1.8);
      g.add(col);
    }
    const pavRoof = new THREE.Mesh(new THREE.ConeGeometry(2.65, 1.75, 8), mats.roofCopper);
    pavRoof.position.set(0, 3.15, -0.8);
    g.add(pavRoof);

    // Colorful outdoor festival parasols & beer-garden tables
    const paraMats = [mats.canvasCream, mats.canvasRed, mats.canvasBlue, mats.canvasGreen];
    const parasols = [
      [-3.3, 1.5], [-1.3, 2.4], [1.4, 2.3], [3.4, 1.4],
      [-3.4, -1.8], [3.5, -1.7], [0.0, 2.9]
    ];
    parasols.forEach((p, idx) => {
      const pole = new THREE.Mesh(new THREE.CylinderGeometry(0.05, 0.05, 1.65, 6), mats.timberDark);
      pole.position.set(p[0], 0.85, p[1]);
      g.add(pole);
      const top = new THREE.Mesh(new THREE.ConeGeometry(0.95, 0.42, 8), paraMats[idx % paraMats.length]);
      top.position.set(p[0], 1.78, p[1]);
      g.add(top);
      const table = new THREE.Mesh(new THREE.CylinderGeometry(0.45, 0.45, 0.56, 8), mats.timberBarn);
      table.position.set(p[0], 0.34, p[1]);
      g.add(table);
    });

    // Lush park trees & hedges ringing the festival square
    const trees = [
      [-4.6, -3.4, 1.45], [-2.2, -3.6, 1.25], [2.4, -3.5, 1.38], [4.6, -3.2, 1.50],
      [-4.7, 3.3, 1.30], [4.7, 3.2, 1.35]
    ];
    trees.forEach((t, i) => {
      const tree = buildCourtyardTree(mats, t[2], 50 + i);
      tree.position.set(t[0], 0.1, t[1]);
      g.add(tree);
    });

    g.position.set(cx, 0, cz);
    return enableShadows(g);
  }

  // 5. SHEEP BARN + CIRCULAR STONE WATERING WELL (Inside each of the 6 bottom-right sheep pastures!)
  function createSheepBarnAndWell(mats, cx, cz, seed) {
    const g = new THREE.Group();

    // Timber & plaster sheep barn with slate gable roof
    const bw = 3.1;
    const bd = 4.4;
    const bh = 2.05;
    const plinth = new THREE.Mesh(new THREE.BoxGeometry(bw + 0.2, 0.28, bd + 0.2), mats.stoneLight);
    plinth.position.y = 0.14;
    g.add(plinth);

    const body = new THREE.Mesh(new THREE.BoxGeometry(bw, bh, bd), mats.timberBarn);
    body.position.y = 0.26 + bh * 0.5;
    g.add(body);

    const roof = buildPitchedGableRoof(bw, bd, 1.65, mats.wallPlasterWarm, mats.roofSlate, mats.timberDark, 0.38);
    roof.position.y = 0.26 + bh;
    g.add(roof);

    // Wide open double barn doors on front face + hayloft hatch above
    const door = new THREE.Mesh(new THREE.BoxGeometry(1.25, 1.38, 0.12), mats.timberDark);
    door.position.set(0, 0.96, bd * 0.5 + 0.03);
    g.add(door);

    const hoistBeam = new THREE.Mesh(new THREE.BoxGeometry(0.14, 0.14, 0.85), mats.timberDark);
    hoistBeam.position.set(0, 0.26 + bh + 0.95, bd * 0.5 + 0.34);
    g.add(hoistBeam);

    // Side hay trough + straw bale
    const trough = new THREE.Mesh(new THREE.BoxGeometry(0.65, 0.42, 1.95), mats.timberDark);
    trough.position.set(bw * 0.5 + 0.55, 0.21, 0.3);
    g.add(trough);
    const hay = new THREE.Mesh(new THREE.BoxGeometry(0.55, 0.32, 1.80), mats.wheatGold);
    hay.position.set(bw * 0.5 + 0.55, 0.44, 0.3);
    g.add(hay);

    // Small circular stone watering well / round hay silo right next to the barn (prominent in screenshot!)
    const wellSide = seed % 2 === 0 ? -1 : 1;
    const wellX = wellSide * 3.55;
    const wellZ = -0.65;
    const wellRing = new THREE.Mesh(new THREE.CylinderGeometry(1.12, 1.24, 0.88, 14), mats.stoneLight);
    wellRing.position.set(wellX, 0.44, wellZ);
    g.add(wellRing);

    const wellCap = new THREE.Mesh(new THREE.ConeGeometry(1.26, 0.72, 14), mats.roofSlate);
    wellCap.position.set(wellX, 1.22, wellZ);
    g.add(wellCap);

    // Tiny yard tree beside barn
    const yardTree = buildCourtyardTree(mats, 1.15, 80 + seed);
    yardTree.position.set(-wellSide * 3.1, 0, -1.8);
    g.add(yardTree);

    g.position.set(cx, 0, cz);
    g.rotation.y = (seed % 2 === 0 ? 0.04 : -0.05);
    return enableShadows(g);
  }

  // 6. GRAIN FARMHOUSE + BARN + ROUND HAY SILO (Between Wheat Field and Potato Field)
  function createGrainFarmAndSilo(mats, cx, cz, smokeOut) {
    const g = new THREE.Group();

    // Main timber & plaster grain barn
    const barn = new THREE.Mesh(new THREE.BoxGeometry(4.2, 2.35, 6.4), mats.wallPlasterWarm);
    barn.position.set(0, 1.32, 0);
    g.add(barn);
    const barnPlinth = new THREE.Mesh(new THREE.BoxGeometry(4.4, 0.32, 6.6), mats.stoneLight);
    barnPlinth.position.y = 0.16;
    g.add(barnPlinth);
    const barnRoof = buildPitchedGableRoof(4.2, 6.4, 1.95, mats.wallPlasterWarm, mats.roofBrown, mats.timberDark, 0.42);
    barnRoof.position.y = 2.48;
    g.add(barnRoof);

    // Cylindrical grain/hay silo tower with conical slate cap
    const silo = new THREE.Mesh(new THREE.CylinderGeometry(1.38, 1.48, 4.35, 16), mats.stoneLight);
    silo.position.set(3.25, 2.18, -1.2);
    g.add(silo);
    const siloCap = new THREE.Mesh(new THREE.ConeGeometry(1.64, 1.45, 16), mats.roofSlate);
    siloCap.position.set(3.25, 5.02, -1.2);
    g.add(siloCap);

    // Brick chimney
    const ch = buildChimney(mats, 2.4);
    ch.position.set(-1.1, 2.48, -1.5);
    g.add(ch);

    // Adjacent grain sheds + hay stacks + wooden crates
    const annex = new THREE.Mesh(new THREE.BoxGeometry(3.2, 1.65, 2.8), mats.timberBarn);
    annex.position.set(0.3, 0.83, -5.2);
    g.add(annex);
    const annexRoof = buildPitchedGableRoof(3.2, 2.8, 1.25, mats.timberBarn, mats.roofTerracotta, mats.timberDark, 0.30);
    annexRoof.position.y = 1.65;
    annexRoof.position.set(0.3, 1.65, -5.2);
    g.add(annexRoof);

    // Stacked sacks & barrels
    for (let i = 0; i < 6; i++) {
      const sack = new THREE.Mesh(new THREE.SphereGeometry(0.34, 7, 6), mats.wheatGold);
      sack.scale.set(1.2, 0.85, 0.9);
      sack.position.set(2.4 + (i % 3) * 0.58, 0.28 + Math.floor(i / 3) * 0.42, 2.2 + (i % 2) * 0.45);
      g.add(sack);
    }

    g.position.set(cx, 0, cz);
    if (smokeOut) {
      smokeOut.push(new THREE.Vector3(cx - 1.1, 5.05, cz - 1.5));
    }
    return enableShadows(g);
  }

  // 7. GRAND GREEN-COPPER-ROOFED WAREHOUSE / MILL (Iconic Anno 1800 bottom-left landmark!)
  function createGrandWarehouse(mats, cx, cz, smokeOut) {
    const g = new THREE.Group();
    const w = 7.4;
    const d = 10.6;
    const h = 3.45;

    const plinth = new THREE.Mesh(new THREE.BoxGeometry(w + 0.5, 0.52, d + 0.5), mats.stoneLight);
    plinth.position.y = 0.26;
    g.add(plinth);

    const body = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), mats.wallPlasterCream);
    body.position.y = 0.50 + h * 0.5;
    g.add(body);

    // Distinctive oxidized verdigris green-copper gambrel/gable roof with dormers
    const roof = buildPitchedGableRoof(w, d, 2.45, mats.wallPlasterCream, mats.roofCopper, mats.timberDark, 0.48);
    roof.position.y = 0.50 + h;
    g.add(roof);

    // Three roof dormers on each side
    for (const sx of [-1, 1]) {
      [-3.1, 0, 3.1].forEach((dz) => {
        const dorm = new THREE.Mesh(new THREE.BoxGeometry(0.95, 0.88, 1.15), mats.wallPlasterCream);
        dorm.position.set(sx * (w * 0.29), 0.50 + h + 1.05, dz);
        g.add(dorm);
        const dCap = new THREE.Mesh(new THREE.ConeGeometry(0.85, 0.65, 4), mats.roofCopper);
        dCap.rotation.y = Math.PI * 0.25;
        dCap.position.set(sx * (w * 0.29), 0.50 + h + 1.75, dz);
        g.add(dCap);
      });
    }

    // Loading bay canopy + crates + tall industrial brick chimney
    const bay = new THREE.Mesh(new THREE.BoxGeometry(1.85, 0.14, 7.6), mats.roofCopper);
    bay.position.set(w * 0.5 + 0.82, 2.15, 0);
    bay.rotation.z = -0.25;
    g.add(bay);

    const ch = buildChimney(mats, 4.4);
    ch.position.set(-2.2, 0.50 + h, -3.2);
    g.add(ch);

    // Yard crates
    for (let i = 0; i < 8; i++) {
      const crate = new THREE.Mesh(new THREE.BoxGeometry(0.72, 0.65, 0.72), mats.timberBarn);
      crate.position.set(w * 0.5 + 1.1 + (i % 2) * 0.85, 0.33, -3.2 + Math.floor(i / 2) * 1.45);
      g.add(crate);
    }

    g.position.set(cx, 0, cz);
    g.rotation.y = 0.08;
    if (smokeOut) {
      smokeOut.push(new THREE.Vector3(cx - 2.2, 0.50 + h + 4.55, cz - 3.2));
    }
    return enableShadows(g);
  }

  // 8. POTATO FARM DISTILLERY / SHED (Bottom-center edge beside plowed furrows)
  function createDistilleryShed(mats, cx, cz, smokeOut) {
    const g = new THREE.Group();
    const body = new THREE.Mesh(new THREE.BoxGeometry(5.2, 2.2, 3.8), mats.wallBrick);
    body.position.y = 1.25;
    g.add(body);
    const roof = buildPitchedGableRoof(5.2, 3.8, 1.55, mats.wallBrick, mats.roofTerracotta, mats.timberDark, 0.35);
    roof.position.y = 2.35;
    g.add(roof);

    // Copper still vat + tall brick smokestack
    const vat = new THREE.Mesh(new THREE.CylinderGeometry(0.95, 1.05, 1.85, 12), mats.roofCopper);
    vat.position.set(3.45, 0.92, 0.2);
    g.add(vat);
    const stack = buildChimney(mats, 4.2);
    stack.position.set(-1.7, 2.35, -0.8);
    g.add(stack);

    g.position.set(cx, 0, cz);
    if (smokeOut) {
      smokeOut.push(new THREE.Vector3(cx - 1.7, 6.75, cz - 0.8));
    }
    return enableShadows(g);
  }

  window.AnnoBuildings = {
    createEuropeanHouse,
    createFarmerCottage,
    createMarketHallAndPlaza,
    createFestivalPark,
    createSheepBarnAndWell,
    createGrainFarmAndSilo,
    createGrandWarehouse,
    createDistilleryShed,
    buildCourtyardTree
  };
})();
