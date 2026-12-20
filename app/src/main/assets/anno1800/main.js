/* Full-3D Photorealistic Anno 1800 Diorama Scene
 * - 4096x4096 PCFSoftShadowMap warm afternoon sunlight from upper-left to lower-right
 * - ACESFilmicToneMapping + sRGBEncoding
 * - Dense European town blocks, marketplace, festival square, golden wheat field,
 *   plowed potato furrows, 6 fenced sheep pastures, multi-sphere forests, villagers & smoke. */
(function () {
  const WORLD_W = 144;
  const WORLD_D = 124;

  function seededRandom(seed) {
    let s = seed >>> 0;
    return function () {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 4294967296;
    };
  }

  // Exact world layout modeled after the Anno 1800 reference screenshot
  const layout = {
    wheatField: { x: -42.0, z: 27.5, w: 30.0, d: 29.0 },
    potatoField: { x: 2.0, z: 27.5, w: 32.0, d: 29.0 },
    marketPlaza: { x: -1.5, z: 4.5, w: 12.2, d: 10.4 },
    festivalPark: { x: 13.5, z: -21.5, w: 12.2, d: 10.4 },
    grainFarm: { x: -20.5, z: 22.0 },
    warehouse: { x: -22.5, z: 41.5 },
    distillery: { x: 7.0, z: 47.0 },
    cityBlocks: [
      // Column 1 (West urban European townhouses)
      { x: -16.5, z: -34.5, w: 12.2, d: 10.4, style: "urban" },
      { x: -16.5, z: -21.5, w: 12.2, d: 10.4, style: "urban" },
      { x: -16.5, z: -8.5, w: 12.2, d: 10.4, style: "urban" },
      { x: -16.5, z: 4.5, w: 12.2, d: 10.4, style: "urban" },
      // Column 2 (Central urban townhouses north of Marketplace Square)
      { x: -1.5, z: -34.5, w: 12.2, d: 10.4, style: "urban" },
      { x: -1.5, z: -21.5, w: 12.2, d: 10.4, style: "urban" },
      { x: -1.5, z: -8.5, w: 12.2, d: 10.4, style: "urban" },
      // Column 3 (Center-East townhouses surrounding Festival Park)
      { x: 13.5, z: -34.5, w: 12.2, d: 10.4, style: "urban" },
      { x: 13.5, z: -8.5, w: 12.2, d: 10.4, style: "urban" },
      { x: 13.5, z: 4.5, w: 12.2, d: 10.4, style: "urban" },
      // Column 4 (Eastern warm-roofed farmer cottages)
      { x: 29.0, z: -34.5, w: 13.2, d: 10.4, style: "farmer" },
      { x: 29.0, z: -21.5, w: 13.2, d: 10.4, style: "farmer" },
      { x: 29.0, z: -8.5, w: 13.2, d: 10.4, style: "farmer" },
      { x: 29.0, z: 4.5, w: 13.2, d: 10.4, style: "farmer" },
      // Column 5 (Far-East farmer cottages)
      { x: 45.0, z: -34.5, w: 13.2, d: 10.4, style: "farmer" },
      { x: 45.0, z: -21.5, w: 13.2, d: 10.4, style: "farmer" },
      { x: 45.0, z: -8.5, w: 13.2, d: 10.4, style: "farmer" },
      { x: 45.0, z: 4.5, w: 13.2, d: 10.4, style: "farmer" }
    ],
    // 2x3 = 6 Enclosed Sheep Pastures at Bottom-Right
    pastures: [
      { x: 29.0, z: 18.5, w: 13.0, d: 11.6 },
      { x: 45.0, z: 18.5, w: 13.0, d: 11.6 },
      { x: 29.0, z: 33.5, w: 13.0, d: 11.6 },
      { x: 45.0, z: 33.5, w: 13.0, d: 11.6 },
      { x: 29.0, z: 48.0, w: 13.0, d: 11.4 },
      { x: 45.0, z: 48.0, w: 13.0, d: 11.4 }
    ],
    // Orthogonal unpaved dirt roads (#a69574 / #8a795b) with wheel ruts & grass-feathered borders
    roads: [
      // Vertical avenues
      { x1: -24.0, z1: -44.0, x2: -24.0, z2: 49.0, w: 2.5 },
      { x1: -9.0, z1: -44.0, x2: -9.0, z2: 11.0, w: 2.5 },
      { x1: 6.0, z1: -44.0, x2: 6.0, z2: 11.0, w: 2.5 },
      { x1: 21.0, z1: -44.0, x2: 21.0, z2: 55.0, w: 2.6 },
      { x1: 37.0, z1: -44.0, x2: 37.0, z2: 55.0, w: 2.5 },
      { x1: 53.0, z1: -44.0, x2: 53.0, z2: 55.0, w: 2.4 },
      // Horizontal streets
      { x1: -24.0, z1: -41.0, x2: 53.0, z2: -41.0, w: 2.5 },
      { x1: -24.0, z1: -28.0, x2: 53.0, z2: -28.0, w: 2.5 },
      { x1: -24.0, z1: -15.0, x2: 53.0, z2: -15.0, w: 2.5 },
      { x1: -24.0, z1: -2.0, x2: 53.0, z2: -2.0, w: 2.5 },
      { x1: -58.0, z1: 11.0, x2: 53.0, z2: 11.0, w: 2.7 },
      // Sheep pasture lanes
      { x1: 21.0, z1: 26.0, x2: 53.0, z2: 26.0, w: 2.4 },
      { x1: 21.0, z1: 41.0, x2: 53.0, z2: 41.0, w: 2.4 },
      { x1: -24.0, z1: 44.0, x2: 21.0, z2: 44.0, w: 2.4 }
    ]
  };

  function boot() {
    const container = document.getElementById("canvas-host") || document.body;

    // 1. WebGLRenderer with PCFSoftShadowMap + ACESFilmicToneMapping + sRGBEncoding
    const renderer = new THREE.WebGLRenderer({
      antialias: true,
      powerPreference: "high-performance"
    });
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    renderer.setSize(window.innerWidth, window.innerHeight);
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.07;
    renderer.outputEncoding = THREE.sRGBEncoding;
    container.appendChild(renderer.domElement);

    const maxAniso = renderer.capabilities.getMaxAnisotropy ? renderer.capabilities.getMaxAnisotropy() : 4;
    const shadowRes = Math.min(4096, renderer.capabilities.maxTextureSize || 2048);

    // 2. Scene & Atmospheric Haze
    const scene = new THREE.Scene();
    scene.background = new THREE.Color(0xc9d4db);
    scene.fog = new THREE.FogExp2(0xd6d3c4, 0.0022);

    // 3. Camera configured to match the iconic Anno 1800 elevated 3/4 isometric perspective
    const camera = new THREE.PerspectiveCamera(
      36,
      window.innerWidth / window.innerHeight,
      1.0,
      420
    );

    // 4. Warm Afternoon Sunlight (Upper-Left -> Lower-Right long crisp shadows, 4096x4096 shadow map!)
    const sunLight = new THREE.DirectionalLight(0xfff1d6, 2.55);
    sunLight.position.set(-78, 86, -66);
    sunLight.castShadow = true;
    sunLight.shadow.mapSize.width = shadowRes;
    sunLight.shadow.mapSize.height = shadowRes;
    sunLight.shadow.camera.near = 20;
    sunLight.shadow.camera.far = 260;
    const frustum = 76;
    sunLight.shadow.camera.left = -frustum;
    sunLight.shadow.camera.right = frustum;
    sunLight.shadow.camera.top = frustum;
    sunLight.shadow.camera.bottom = -frustum;
    sunLight.shadow.bias = -0.00035;
    sunLight.shadow.normalBias = 0.032;
    scene.add(sunLight);

    // Cool sky fill + warm olive ground bounce so deep alleys & under-eaves have rich cinematic contrast
    const hemiLight = new THREE.HemisphereLight(0xcbe0fa, 0x4b5334, 0.72);
    scene.add(hemiLight);

    // Subtle secondary rim fill from opposite warm horizon to define roof shingle reliefs
    const rimLight = new THREE.DirectionalLight(0xd9e3f0, 0.34);
    rimLight.position.set(60, 40, 58);
    scene.add(rimLight);

    // 5. High-Resolution Procedural PBR Material Palette + 2048x2048 Seamless Ground Mesh
    const mats = window.AnnoTextures.createMaterialPalette(maxAniso);
    const groundMat = window.AnnoTextures.createMasterGroundMaterial(WORLD_W, WORLD_D, layout, maxAniso);

    const groundGeo = new THREE.PlaneGeometry(WORLD_W, WORLD_D, 1, 1);
    groundGeo.rotateX(-Math.PI * 0.5);
    const groundMesh = new THREE.Mesh(groundGeo, groundMat);
    groundMesh.receiveShadow = true;
    scene.add(groundMesh);

    // 6. Populate High-Density Multi-Part 3D European Town Blocks (Zero Empty Gaps!)
    const rng = seededRandom(180001);
    const smokeOrigins = [];
    const urbanRoofMats = [mats.roofSlate, mats.roofSlate, mats.roofBrown, mats.roofTerracotta];
    const urbanWallMats = [mats.wallPlasterCream, mats.wallPlasterWarm, mats.wallBrick];
    const farmerRoofMats = [mats.roofBrown, mats.roofTerracotta, mats.roofThatch, mats.roofBrown];
    const farmerWallMats = [mats.wallPlasterWarm, mats.wallPlasterCream, mats.timberBarn];

    let houseCounter = 1;
    layout.cityBlocks.forEach((blk) => {
      const cols = blk.style === "urban" ? 4 : 4;
      const rows = 2;
      const cellW = blk.w / cols;
      const cellD = blk.d / rows;

      for (let r = 0; r < rows; r++) {
        for (let c = 0; c < cols; c++) {
          const hx = blk.x - blk.w * 0.5 + (c + 0.5) * cellW + (rng() - 0.5) * 0.22;
          const hz = blk.z - blk.d * 0.5 + (r + 0.5) * cellD + (rng() - 0.5) * 0.18;
          // Front row faces south (0), back row faces north (PI), occasional 90deg gable variety for authentic European silhouette!
          let rotY = r === 0 ? Math.PI : 0;
          if (rng() < 0.24) {
            rotY += (rng() > 0.5 ? 1 : -1) * Math.PI * 0.5;
          }

          if (blk.style === "urban") {
            const house = window.AnnoBuildings.createEuropeanHouse(
              mats,
              {
                x: hx,
                z: hz,
                w: 2.38 + rng() * 0.34,
                d: 2.02 + rng() * 0.28,
                stories: rng() > 0.42 ? 3 : 2,
                wallMat: urbanWallMats[(rng() * urbanWallMats.length) | 0],
                roofMat: urbanRoofMats[(rng() * urbanRoofMats.length) | 0],
                rotY,
                yardD: 0.95,
                seed: houseCounter++
              },
              smokeOrigins
            );
            scene.add(house);
          } else {
            const cottage = window.AnnoBuildings.createFarmerCottage(
              mats,
              {
                x: hx,
                z: hz,
                w: 2.25 + rng() * 0.36,
                d: 1.88 + rng() * 0.26,
                wallMat: farmerWallMats[(rng() * farmerWallMats.length) | 0],
                roofMat: farmerRoofMats[(rng() * farmerRoofMats.length) | 0],
                rotY,
                seed: houseCounter++
              },
              smokeOrigins
            );
            scene.add(cottage);
          }
        }
      }
    });

    // 7. Landmark Structures Matching the Reference Screenshot
    scene.add(
      window.AnnoBuildings.createMarketHallAndPlaza(
        mats,
        layout.marketPlaza.x,
        layout.marketPlaza.z,
        smokeOrigins
      )
    );
    scene.add(
      window.AnnoBuildings.createFestivalPark(
        mats,
        layout.festivalPark.x,
        layout.festivalPark.z
      )
    );
    scene.add(
      window.AnnoBuildings.createGrainFarmAndSilo(
        mats,
        layout.grainFarm.x,
        layout.grainFarm.z,
        smokeOrigins
      )
    );
    scene.add(
      window.AnnoBuildings.createGrandWarehouse(
        mats,
        layout.warehouse.x,
        layout.warehouse.z,
        smokeOrigins
      )
    );
    scene.add(
      window.AnnoBuildings.createDistilleryShed(
        mats,
        layout.distillery.x,
        layout.distillery.z,
        smokeOrigins
      )
    );

    // 6 Sheep Barns + Circular Stone Wells inside all 6 pastures
    layout.pastures.forEach((p, idx) => {
      scene.add(window.AnnoBuildings.createSheepBarnAndWell(mats, p.x, p.z, idx + 1));
    });

    // 8. Natural Environment: Dense Multi-Sphere Forests, Swaying Wheat, Plowed Crops, Sheep, Carts, Villagers & Smoke
    window.AnnoEnv.populateForests(scene, mats, layout, WORLD_W, WORLD_D);
    const wheatAnim = window.AnnoEnv.populateWheatField(scene, mats, layout.wheatField);
    window.AnnoEnv.populatePotatoField(scene, mats, layout.potatoField);
    const sheepAnim = window.AnnoEnv.populatePastures(scene, mats, layout.pastures);
    const villagerAnim = window.AnnoEnv.populatePropsAndVillagers(scene, mats, layout);
    const smokeAnim = window.AnnoEnv.createChimneySmokeSystem(scene, smokeOrigins);

    // 9. Smooth Touch + Mouse Isometric Camera Controller (1-finger pan, 2-finger pinch zoom & rotate, wheel zoom)
    const camState = {
      targetX: 2.5,
      targetZ: 8.5,
      desiredTargetX: 2.5,
      desiredTargetZ: 8.5,
      distance: 102,
      desiredDistance: 102,
      yaw: 0.0,
      desiredYaw: 0.0,
      pitch: 0.84 // ~48 deg classic Anno 1800 elevated camera angle
    };

    const defaultCam = {
      targetX: 2.5,
      targetZ: 8.5,
      distance: 102,
      yaw: 0.0
    };

    function clampCam() {
      camState.desiredTargetX = Math.max(-52, Math.min(52, camState.desiredTargetX));
      camState.desiredTargetZ = Math.max(-44, Math.min(46, camState.desiredTargetZ));
      camState.desiredDistance = Math.max(26, Math.min(148, camState.desiredDistance));
    }

    function applyCamera(lerp) {
      camState.targetX += (camState.desiredTargetX - camState.targetX) * lerp;
      camState.targetZ += (camState.desiredTargetZ - camState.targetZ) * lerp;
      camState.distance += (camState.desiredDistance - camState.distance) * lerp;
      camState.yaw += (camState.desiredYaw - camState.yaw) * lerp;

      const horiz = Math.cos(camState.pitch) * camState.distance;
      const height = Math.sin(camState.pitch) * camState.distance;
      camera.position.set(
        camState.targetX + Math.sin(camState.yaw) * horiz,
        height,
        camState.targetZ + Math.cos(camState.yaw) * horiz
      );
      camera.lookAt(camState.targetX, 0, camState.targetZ);
    }
    applyCamera(1.0);

    // Expose camera bridge for native Compose HUD buttons
    window.annoCamera = {
      zoomIn() {
        camState.desiredDistance *= 0.80;
        clampCam();
      },
      zoomOut() {
        camState.desiredDistance *= 1.24;
        clampCam();
      },
      rotateLeft() {
        camState.desiredYaw -= 0.45;
      },
      rotateRight() {
        camState.desiredYaw += 0.45;
      },
      resetView() {
        camState.desiredTargetX = defaultCam.targetX;
        camState.desiredTargetZ = defaultCam.targetZ;
        camState.desiredDistance = defaultCam.distance;
        camState.desiredYaw = defaultCam.yaw;
      }
    };

    // Touch & Pointer gestures
    const dom = renderer.domElement;
    let isDragging = false;
    let isRotating = false;
    let lastX = 0;
    let lastY = 0;
    let lastPinchDist = 0;
    let lastPinchAngle = 0;

    function panByScreenDelta(dx, dy) {
      const panSpeed = camState.distance * 0.00145;
      const cos = Math.cos(camState.yaw);
      const sin = Math.sin(camState.yaw);
      camState.desiredTargetX -= (dx * cos + dy * sin) * panSpeed;
      camState.desiredTargetZ -= (-dx * sin + dy * cos) * panSpeed;
      clampCam();
    }

    dom.addEventListener("touchstart", (e) => {
      if (e.touches.length === 1) {
        isDragging = true;
        lastX = e.touches[0].clientX;
        lastY = e.touches[0].clientY;
      } else if (e.touches.length === 2) {
        isDragging = false;
        const dx = e.touches[1].clientX - e.touches[0].clientX;
        const dy = e.touches[1].clientY - e.touches[0].clientY;
        lastPinchDist = Math.hypot(dx, dy);
        lastPinchAngle = Math.atan2(dy, dx);
        lastX = (e.touches[0].clientX + e.touches[1].clientX) * 0.5;
        lastY = (e.touches[0].clientY + e.touches[1].clientY) * 0.5;
      }
    }, { passive: true });

    dom.addEventListener("touchmove", (e) => {
      if (e.touches.length === 1 && isDragging) {
        const cx = e.touches[0].clientX;
        const cy = e.touches[0].clientY;
        panByScreenDelta(cx - lastX, cy - lastY);
        lastX = cx;
        lastY = cy;
      } else if (e.touches.length === 2) {
        const dx = e.touches[1].clientX - e.touches[0].clientX;
        const dy = e.touches[1].clientY - e.touches[0].clientY;
        const dist = Math.hypot(dx, dy);
        const angle = Math.atan2(dy, dx);
        if (lastPinchDist > 10) {
          camState.desiredDistance *= lastPinchDist / Math.max(10, dist);
        }
        let dAngle = angle - lastPinchAngle;
        if (dAngle > Math.PI) dAngle -= Math.PI * 2;
        if (dAngle < -Math.PI) dAngle += Math.PI * 2;
        camState.desiredYaw -= dAngle * 0.85;
        lastPinchDist = dist;
        lastPinchAngle = angle;

        const midX = (e.touches[0].clientX + e.touches[1].clientX) * 0.5;
        const midY = (e.touches[0].clientY + e.touches[1].clientY) * 0.5;
        panByScreenDelta((midX - lastX) * 0.7, (midY - lastY) * 0.7);
        lastX = midX;
        lastY = midY;
        clampCam();
      }
    }, { passive: true });

    dom.addEventListener("touchend", () => {
      isDragging = false;
      lastPinchDist = 0;
    }, { passive: true });

    // Mouse support (emulator / desktop)
    dom.addEventListener("mousedown", (e) => {
      if (e.button === 2 || e.shiftKey) isRotating = true;
      else isDragging = true;
      lastX = e.clientX;
      lastY = e.clientY;
    });
    window.addEventListener("mousemove", (e) => {
      if (!isDragging && !isRotating) return;
      const dx = e.clientX - lastX;
      const dy = e.clientY - lastY;
      if (isRotating) {
        camState.desiredYaw -= dx * 0.007;
      } else {
        panByScreenDelta(dx, dy);
      }
      lastX = e.clientX;
      lastY = e.clientY;
    });
    window.addEventListener("mouseup", () => {
      isDragging = false;
      isRotating = false;
    });
    dom.addEventListener("contextmenu", (e) => e.preventDefault());
    dom.addEventListener("wheel", (e) => {
      e.preventDefault();
      camState.desiredDistance *= e.deltaY > 0 ? 1.12 : 0.89;
      clampCam();
    }, { passive: false });

    window.addEventListener("resize", () => {
      camera.aspect = window.innerWidth / window.innerHeight;
      camera.updateProjectionMatrix();
      renderer.setSize(window.innerWidth, window.innerHeight);
    });

    // 10. Render Loop + Smooth Reveal
    const clock = new THREE.Clock();
    let frameCount = 0;
    let firstFrameHidden = false;

    function animate() {
      requestAnimationFrame(animate);
      const dt = Math.min(clock.getDelta(), 0.05);
      const elapsed = clock.elapsedTime;

      applyCamera(0.14);

      // Update swaying golden wheat at 30Hz cadence to keep mobile GPU ultra-smooth
      if ((frameCount & 1) === 0) {
        wheatAnim.update(elapsed);
      }
      sheepAnim.update(elapsed);
      villagerAnim.update(dt, elapsed);
      smokeAnim.update(dt);

      renderer.render(scene, camera);
      frameCount++;

      if (!firstFrameHidden) {
        firstFrameHidden = true;
        const veil = document.getElementById("loading-veil");
        if (veil) {
          veil.style.opacity = "0";
          setTimeout(() => veil.remove(), 420);
        }
      }
    }

    animate();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", boot);
  } else {
    boot();
  }
})();
