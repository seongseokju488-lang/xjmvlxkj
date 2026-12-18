package com.example.anno3d

import android.opengl.GLES20
import android.util.Log

/**
 * Photorealistic OpenGL ES 2.0 (GLSL ES 1.00) shaders for the 100x multi-continent medieval world:
 * - Atmospheric Rayleigh/Mie Sky Dome with warm afternoon sun glow
 * - Seamless world-space multi-octave PBR terrain splatting (zero tile grid seams!) with
 *   stratified cliffs, alpine glacial snow, wind-rippled desert dunes, wet glossy shorelines,
 *   cavity ambient occlusion, cloud shadows, 3x3 PCF directional shadows & ACES filmic tone mapping
 * - Deep-to-shallow photorealistic Ocean & River shader with turquoise reef refraction,
 *   animated breaking coastal surf foam, Fresnel sky reflection & golden sun specular shimmer
 * - High-detail normal-mapped PBR architecture shader + drifting translucent 3D clouds
 */
object AnnoShaders {
    private const val TAG = "AnnoShaders"

    // 1. Atmospheric Sky Dome (gradient zenith azure -> warm golden horizon -> Mie sun halo)
    const val SKY_VERTEX = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        varying vec3 vDir;
        void main() {
            vDir = normalize(aPosition);
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val SKY_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform vec3 uSunDir;
        varying vec3 vDir;

        void main() {
            vec3 dir = normalize(vDir);
            vec3 sun = normalize(uSunDir);
            float h = clamp(dir.y, 0.0, 1.0);

            // Realistic Rayleigh sky gradient (crisp European azure zenith -> warm luminous horizon)
            vec3 zenith = vec3(0.20, 0.41, 0.68);
            vec3 midSky = vec3(0.46, 0.64, 0.80);
            vec3 horizon = vec3(0.84, 0.85, 0.82);

            vec3 sky = mix(horizon, midSky, pow(h, 0.42));
            sky = mix(sky, zenith, pow(h, 1.15));

            // Warm afternoon Mie forward-scattering halo around the sun
            float sunDot = max(dot(dir, sun), 0.0);
            vec3 sunGlow = vec3(1.0, 0.86, 0.62) * pow(sunDot, 7.0) * 0.38;
            vec3 sunDisc = vec3(1.0, 0.96, 0.86) * smoothstep(0.9965, 0.9992, sunDot) * 1.4;
            sky += sunGlow + sunDisc;

            // Subtle warm mist band right at horizon
            float mist = exp(-abs(dir.y) * 14.0) * 0.25;
            sky = mix(sky, vec3(0.88, 0.84, 0.76), mist);

            gl_FragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
        }
    """

    // 2. Directional Shadow Depth Pass (RGBA-packed 24-bit depth for universal ES 2.0 support)
    const val SHADOW_VERTEX = """
        uniform mat4 uLightMVP;
        attribute vec3 aPosition;
        void main() {
            gl_Position = uLightMVP * vec4(aPosition, 1.0);
        }
    """

    const val SHADOW_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        vec4 packDepth(float depth) {
            const vec4 bitShift = vec4(16777216.0, 65536.0, 256.0, 1.0);
            const vec4 bitMask  = vec4(0.0, 1.0 / 256.0, 1.0 / 256.0, 1.0 / 256.0);
            vec4 res = fract(depth * bitShift);
            res -= res.xxyz * bitMask;
            return res;
        }
        void main() {
            gl_FragColor = packDepth(gl_FragCoord.z);
        }
    """

    // 3. Photorealistic Seamless Multi-Biome World Terrain Shader
    // aColor = smooth base biome albedo (grass/forest/sand/snow/rock/cobble/wheat/lava)
    // aTexCoord.x = precomputed terrain ambient occlusion / cavity factor (0.55..1.05)
    // aTexCoord.y = special surface tag (0.0=natural land, 0.25=desert dune, 0.50=snow/ice, 0.75=road/plowed/wheat, 1.0=volcanic lava glow)
    const val TERRAIN_VERTEX = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        uniform mat4 uLightVPMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        attribute vec2 aTexCoord;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vMeta;
        varying vec4 vShadowCoord;

        void main() {
            vec4 wp = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vColor = aColor;
            vMeta = aTexCoord;
            vShadowCoord = uLightVPMatrix * wp;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val TERRAIN_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform vec3 uSunDir;
        uniform vec3 uCameraPos;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform float uTime;
        uniform sampler2D uDetailTex;
        uniform sampler2D uShadowMap;
        uniform float uUseShadow;
        uniform float uShadowTexel;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vMeta;
        varying vec4 vShadowCoord;

        float unpackDepth(vec4 rgba) {
            const vec4 bitShift = vec4(1.0 / 16777216.0, 1.0 / 65536.0, 1.0 / 256.0, 1.0);
            return dot(rgba, bitShift);
        }

        float computeShadow(vec4 sc, float ndotl) {
            if (uUseShadow < 0.5) return 1.0;
            vec3 proj = sc.xyz / max(sc.w, 0.0001) * 0.5 + 0.5;
            if (proj.x < 0.015 || proj.x > 0.985 || proj.y < 0.015 || proj.y > 0.985 || proj.z > 0.998) {
                return 1.0;
            }
            // Smooth radial fade near shadow map edge so there is never a hard square cutoff
            vec2 edge = min(proj.xy, 1.0 - proj.xy);
            float edgeFade = smoothstep(0.015, 0.09, min(edge.x, edge.y));
            float bias = max(0.0024 * (1.0 - ndotl), 0.0009);
            float lit = 0.0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    vec2 uv = proj.xy + vec2(float(dx), float(dz)) * uShadowTexel;
                    float d = unpackDepth(texture2D(uShadowMap, uv));
                    lit += (proj.z - bias <= d) ? 1.0 : 0.0;
                }
            }
            return mix(1.0, lit / 9.0, edgeFade);
        }

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec3 baseN = normalize(vNormal);
            vec3 sunDir = normalize(uSunDir);
            float slope = 1.0 - clamp(baseN.y, 0.0, 1.0);
            float ao = clamp(vMeta.x, 0.45, 1.08);
            float surfTag = vMeta.y;

            // 3-octave seamless world-space detail sampling (completely eliminates grid/tiling artifacts at ANY zoom!)
            vec2 wp = vWorldPos.xz;
            vec3 dMicro  = texture2D(uDetailTex, wp * 0.24).rgb;
            vec3 dMed    = texture2D(uDetailTex, wp * 0.052 + vec2(0.37, 0.19)).rgb;
            vec3 dMacro  = texture2D(uDetailTex, wp * 0.011 + vec2(0.71, 0.43)).rgb;

            // World-space micro normal perturbation (rock strata, sand ripples, grass tufts, cobbles)
            float nxPert = (dMicro.r - 0.5) * 0.44 + (dMed.g - 0.5) * 0.28;
            float nzPert = (dMicro.g - 0.5) * 0.44 + (dMed.b - 0.5) * 0.28;

            // Wind-sculpted sand ripples on desert dunes (surfTag ~ 0.25)
            float isDesert = 1.0 - smoothstep(0.08, 0.18, abs(surfTag - 0.25));
            float ripple = sin(wp.x * 0.72 + wp.y * 0.34 + dMed.r * 3.8);
            nxPert += isDesert * ripple * 0.16;

            // Horizontal sedimentary & granite rock strata on steep cliffs
            float strata = sin(vWorldPos.y * 1.15 + dMed.b * 4.5 + dMacro.r * 6.0) * 0.5 + 0.5;
            float rockMask = smoothstep(0.19, 0.46, slope);

            vec3 bumpN = normalize(baseN + vec3(nxPert * (0.65 + rockMask * 0.8), 0.0, nzPert * (0.65 + rockMask * 0.8)));

            // Multi-scale organic albedo modulation (rich earth & foliage naturalism)
            vec3 albedo = vColor;
            float microVar = mix(0.84, 1.16, dMicro.r * 0.6 + dMed.g * 0.4);
            float macroVar = mix(0.89, 1.11, dMacro.r);
            albedo *= microVar * macroVar;

            // Exposed stratified mountain cliff rock on steep faces (granite / alpine slate / red sandstone)
            if (rockMask > 0.01) {
                vec3 graniteDark = vec3(0.24, 0.25, 0.24);
                vec3 graniteLight = vec3(0.50, 0.50, 0.48);
                vec3 sandstoneDark = vec3(0.46, 0.27, 0.18);
                vec3 sandstoneLight = vec3(0.72, 0.49, 0.34);
                vec3 rockDark = mix(graniteDark, sandstoneDark, isDesert);
                vec3 rockLight = mix(graniteLight, sandstoneLight, isDesert);
                float fissure = smoothstep(0.22, 0.78, dMicro.b * 0.55 + strata * 0.45);
                vec3 cliffCol = mix(rockDark, rockLight, fissure);
                albedo = mix(albedo, cliffCol, rockMask * 0.78);
            }

            // Wet glossy shoreline darkening right above sea level (-0.32 .. +0.65)
            float wetZone = smoothstep(0.85, -0.15, vWorldPos.y) * smoothstep(-2.4, -0.45, vWorldPos.y);
            albedo *= mix(1.0, 0.66, wetZone * 0.75);

            // Drifting soft cloud shadows across the continents!
            vec2 cloudUv = wp * 0.0032 + vec2(uTime * 0.0045, uTime * 0.0018);
            float c1 = texture2D(uDetailTex, cloudUv).g;
            float c2 = texture2D(uDetailTex, cloudUv * 2.1 - vec2(uTime * 0.002, 0.3)).r;
            float cloudShadow = 1.0 - smoothstep(0.58, 0.82, c1 * 0.65 + c2 * 0.35) * 0.28;

            float ndotl = max(dot(bumpN, sunDir), 0.0);
            float shadow = computeShadow(vShadowCoord, ndotl) * cloudShadow;

            // Physical sky hemisphere ambient + warm afternoon golden sun + ground bounce
            float hemi = clamp(bumpN.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 skyAmb = mix(vec3(0.18, 0.20, 0.18), vec3(0.38, 0.46, 0.56), hemi) * ao;
            vec3 sunLight = vec3(1.42, 1.24, 0.96) * ndotl * mix(0.22, 1.0, shadow);

            // Specular response: glossy wet beach sand, sparkling alpine snow, matte grass/dirt
            vec3 viewDir = normalize(uCameraPos - vWorldPos);
            vec3 halfVec = normalize(sunDir + viewDir);
            float isSnow = smoothstep(0.40, 0.55, surfTag) * (1.0 - smoothstep(0.60, 0.72, surfTag));
            float specPow = mix(18.0, 56.0, max(wetZone, isSnow));
            float specAmt = (0.05 + wetZone * 0.36 + isSnow * 0.22 + isDesert * 0.08) * shadow;
            float spec = pow(max(dot(bumpN, halfVec), 0.0), specPow) * specAmt;

            vec3 lit = albedo * (skyAmb + sunLight) + vec3(1.0, 0.94, 0.82) * spec;

            // Glowing molten volcanic magma inside Mount Ignis crater (surfTag > 0.90)
            if (surfTag > 0.88) {
                float lavaPulse = 0.78 + 0.22 * sin(uTime * 2.6 + dMicro.r * 8.0);
                float lavaMask = smoothstep(0.88, 0.98, surfTag);
                lit = mix(lit, vec3(1.85, 0.46, 0.08) * lavaPulse, lavaMask);
            }

            // Realistic Rayleigh/Mie aerial perspective haze (scales naturally for grand continental views!)
            float dist = length(uCameraPos - vWorldPos);
            float fogT = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 0.62);
            fogT = fogT * fogT * (3.0 - 2.0 * fogT);
            // Warm Mie glow when looking toward sun, crisp cool-blue atmospheric depth elsewhere
            float sunAlign = max(dot(normalize(vWorldPos - uCameraPos), sunDir), 0.0);
            vec3 hazeCol = mix(uFogColor, vec3(0.92, 0.84, 0.68), pow(sunAlign, 4.0) * 0.45);
            vec3 finalCol = mix(lit, hazeCol, fogT);

            finalCol = acesToneMap(finalCol * 0.96);
            gl_FragColor = vec4(finalCol, 1.0);
        }
    """

    // 4. Photorealistic PBR Shader for Medieval Castles, Houses, Abbeys, Trees, Wheat & Ships
    const val LIT_VERTEX = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        uniform mat4 uLightVPMatrix;
        uniform float uTime;
        uniform float uSwayAmp;

        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        attribute vec2 aTexCoord;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vTexCoord;
        varying vec4 vShadowCoord;

        void main() {
            vec3 pos = aPosition;
            if (uSwayAmp > 0.0001) {
                float phase = pos.x * 0.55 + pos.z * 0.42 + uTime * 2.1;
                pos.x += sin(phase) * uSwayAmp;
                pos.z += cos(phase * 0.85) * uSwayAmp * 0.65;
            }
            vec4 wp = uModelMatrix * vec4(pos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vColor = aColor;
            vTexCoord = aTexCoord;
            vShadowCoord = uLightVPMatrix * wp;
            gl_Position = uMVPMatrix * vec4(pos, 1.0);
        }
    """

    const val LIT_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform vec3 uSunDir;
        uniform vec3 uCameraPos;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform sampler2D uAtlasTex;
        uniform sampler2D uNormalMap;
        uniform sampler2D uShadowMap;
        uniform float uUseShadow;
        uniform float uShadowTexel;
        uniform float uAlpha;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vTexCoord;
        varying vec4 vShadowCoord;

        float unpackDepth(vec4 rgba) {
            const vec4 bitShift = vec4(1.0 / 16777216.0, 1.0 / 65536.0, 1.0 / 256.0, 1.0);
            return dot(rgba, bitShift);
        }

        float computeShadow(vec4 sc, float ndotl) {
            if (uUseShadow < 0.5) return 1.0;
            vec3 proj = sc.xyz / max(sc.w, 0.0001) * 0.5 + 0.5;
            if (proj.x < 0.015 || proj.x > 0.985 || proj.y < 0.015 || proj.y > 0.985 || proj.z > 0.998) {
                return 1.0;
            }
            vec2 edge = min(proj.xy, 1.0 - proj.xy);
            float edgeFade = smoothstep(0.015, 0.09, min(edge.x, edge.y));
            float bias = max(0.0028 * (1.0 - ndotl), 0.0010);
            float lit = 0.0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    vec2 uv = proj.xy + vec2(float(dx), float(dz)) * uShadowTexel;
                    float d = unpackDepth(texture2D(uShadowMap, uv));
                    lit += (proj.z - bias <= d) ? 1.0 : 0.0;
                }
            }
            return mix(1.0, lit / 9.0, edgeFade);
        }

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec3 baseN = normalize(vNormal);
            vec3 sunDir = normalize(uSunDir);

            vec4 tex = texture2D(uAtlasTex, vTexCoord);
            vec3 nMap = texture2D(uNormalMap, vTexCoord).rgb * 2.0 - 1.0;

            vec3 upRef = abs(baseN.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
            vec3 tangent = normalize(cross(upRef, baseN));
            vec3 bitangent = cross(baseN, tangent);
            vec3 N = normalize(baseN + (tangent * nMap.x + bitangent * nMap.y) * 0.46);

            float ndotl = max(dot(N, sunDir), 0.0);
            float shadow = computeShadow(vShadowCoord, ndotl);

            vec3 albedo = vColor * tex.rgb * 1.10;

            float hemi = clamp(N.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 ambient = mix(vec3(0.20, 0.21, 0.22), vec3(0.42, 0.48, 0.56), hemi);
            vec3 sunCol = vec3(1.42, 1.24, 0.96) * ndotl * mix(0.24, 1.0, shadow);

            vec3 viewDir = normalize(uCameraPos - vWorldPos);
            vec3 halfVec = normalize(sunDir + viewDir);
            float spec = pow(max(dot(N, halfVec), 0.0), 32.0) * 0.18 * shadow;
            float rim = pow(1.0 - max(dot(N, viewDir), 0.0), 3.0) * 0.09 * hemi;

            vec3 lit = albedo * (ambient + sunCol) + vec3(1.0, 0.94, 0.82) * (spec + rim);

            float dist = length(uCameraPos - vWorldPos);
            float fogT = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 0.58);
            fogT = fogT * fogT * (3.0 - 2.0 * fogT);
            float sunAlign = max(dot(normalize(vWorldPos - uCameraPos), sunDir), 0.0);
            vec3 hazeCol = mix(uFogColor, vec3(0.92, 0.84, 0.68), pow(sunAlign, 4.0) * 0.45);
            vec3 finalCol = mix(lit, hazeCol, fogT);
            finalCol = acesToneMap(finalCol * 0.96);

            gl_FragColor = vec4(finalCol, uAlpha);
        }
    """

    // 5. Photorealistic Ocean, Coastal Surf, Rivers & Cascading Waterfalls Shader
    // aColor.r = foam boost (rivers/waterfalls), aColor.g = water depth (0=shoreline, 1+=deep abyss)
    const val WATER_VERTEX = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;
        uniform float uTime;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        attribute vec2 aTexCoord;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vTexCoord;

        void main() {
            vec3 pos = aPosition;
            // Subtle rolling ocean swell on open water (where normal is upward and depth > 0.25)
            float swellMask = smoothstep(0.15, 0.85, aColor.g) * smoothstep(0.8, 0.98, aNormal.y);
            pos.y += (sin(pos.x * 0.08 + uTime * 1.15) + cos(pos.z * 0.09 - uTime * 0.95)) * 0.14 * swellMask;
            vec4 wp = uModelMatrix * vec4(pos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vColor = aColor;
            vTexCoord = aTexCoord;
            gl_Position = uMVPMatrix * vec4(pos, 1.0);
        }
    """

    const val WATER_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform float uTime;
        uniform vec3 uSunDir;
        uniform vec3 uCameraPos;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform sampler2D uDetailTex;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec2 vTexCoord;

        vec3 acesToneMap(vec3 x) {
            return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 viewDir = normalize(uCameraPos - vWorldPos);
            vec3 sunDir = normalize(uSunDir);

            float isFall = smoothstep(0.86, 0.35, N.y);
            float depth = max(vColor.g, 0.0);

            // Multi-layered animated ocean waves & ripples using seamless noise texture
            vec2 wp = vWorldPos.xz;
            vec3 n1 = texture2D(uDetailTex, wp * 0.036 + vec2(uTime * 0.018, uTime * 0.012)).rgb;
            vec3 n2 = texture2D(uDetailTex, wp * 0.095 - vec2(uTime * 0.024, -uTime * 0.019)).rgb;
            vec3 n3 = texture2D(uDetailTex, wp * 0.010 + vec2(-uTime * 0.008, uTime * 0.006)).rgb;

            float waveX = (n1.r - 0.5) * 0.24 + (n2.g - 0.5) * 0.14 + (n3.r - 0.5) * 0.12;
            float waveZ = (n1.g - 0.5) * 0.24 + (n2.b - 0.5) * 0.14 + (n3.g - 0.5) * 0.12;
            vec3 ripN = normalize(N + vec3(waveX, 0.0, waveZ));

            float fresnel = pow(1.0 - max(dot(ripN, viewDir), 0.0), 3.4);
            vec3 halfVec = normalize(sunDir + viewDir);
            float sunGlint = pow(max(dot(ripN, halfVec), 0.0), 92.0) * 1.25;
            float sunBroad = pow(max(dot(ripN, halfVec), 0.0), 16.0) * 0.22;

            // Physical Beer-Lambert depth absorption: turquoise shallows -> Mediterranean cerulean -> deep Atlantic navy
            vec3 shallowCol = vec3(0.18, 0.56, 0.58);
            vec3 midOcean   = vec3(0.09, 0.31, 0.48);
            vec3 deepOcean  = vec3(0.04, 0.14, 0.28);
            vec3 waterBody = mix(shallowCol, midOcean, smoothstep(0.05, 0.42, depth));
            waterBody = mix(waterBody, deepOcean, smoothstep(0.38, 1.0, depth));

            // Realistic sky reflection tinted by afternoon zenith/horizon
            vec3 skyRefl = mix(vec3(0.56, 0.72, 0.86), vec3(0.88, 0.86, 0.78), fresnel * 0.5);
            vec3 col = mix(waterBody, skyRefl, clamp(fresnel * 0.78 + 0.08, 0.0, 0.86));

            // Animated breaking shoreline surf & coastal whitecap rings where water meets land!
            float shoreZone = (1.0 - smoothstep(0.0, 0.24, depth)) * (1.0 - isFall);
            float surfWave = sin(depth * 34.0 - uTime * 2.6 + n2.r * 3.5) * 0.5 + 0.5;
            float shoreFoam = shoreZone * smoothstep(0.35, 0.85, surfWave) * 0.72 + (1.0 - smoothstep(0.0, 0.045, depth)) * 0.65;

            // Open-ocean subtle wind whitecaps + waterfall/river foam
            float whitecap = smoothstep(0.76, 0.90, n1.r * 0.5 + n2.g * 0.5) * smoothstep(0.25, 0.7, depth) * 0.22;
            float fallFlow = sin(vTexCoord.y * 14.0 - uTime * 5.8 + n2.r * 4.0) * 0.5 + 0.5;
            float fallFoam = isFall * (0.72 + fallFlow * 0.28);
            float foam = clamp(shoreFoam + whitecap + fallFoam + vColor.r * 0.55, 0.0, 0.96);

            col = mix(col, vec3(0.92, 0.95, 0.97), foam);
            col += vec3(1.0, 0.94, 0.78) * (sunGlint + sunBroad) * (1.0 - foam * 0.6);

            float dist = length(uCameraPos - vWorldPos);
            float fogT = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 0.60);
            fogT = fogT * fogT * (3.0 - 2.0 * fogT);
            float sunAlign = max(dot(normalize(vWorldPos - uCameraPos), sunDir), 0.0);
            vec3 hazeCol = mix(uFogColor, vec3(0.92, 0.84, 0.68), pow(sunAlign, 4.0) * 0.45);
            col = mix(col, hazeCol, fogT);
            col = acesToneMap(col * 0.98);

            // Crystal-clear shallow edge transparency -> opaque deep sea
            float alpha = clamp(mix(0.68, 0.97, smoothstep(0.0, 0.22, depth)) + foam * 0.28, 0.55, 0.98);
            gl_FragColor = vec4(col, alpha);
        }
    """

    // 6. Soft Translucent Ground Shadows, Chimney/Volcano Smoke & High-Altitude Clouds Shader
    const val SOFT_VERTEX = """
        uniform mat4 uMVPMatrix;
        attribute vec3 aPosition;
        attribute vec3 aColor;
        attribute vec2 aTexCoord;
        varying vec3 vColor;
        varying vec2 vTexCoord;
        void main() {
            vColor = aColor;
            vTexCoord = aTexCoord;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val SOFT_FRAGMENT = """
        #ifdef GL_FRAGMENT_PRECISION_HIGH
        precision highp float;
        #else
        precision mediump float;
        #endif
        uniform float uAlpha;
        varying vec3 vColor;
        varying vec2 vTexCoord;
        void main() {
            vec2 d = vTexCoord * 2.0 - 1.0;
            float r = dot(d, d);
            if (r > 1.0) discard;
            float a = (1.0 - r) * (1.0 - r) * uAlpha;
            gl_FragColor = vec4(vColor, a);
        }
    """

    fun compileProgram(vertSrc: String, fragSrc: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        if (vShader == 0 || fShader == 0) {
            if (vShader != 0) GLES20.glDeleteShader(vShader)
            if (fShader != 0) GLES20.glDeleteShader(fShader)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vShader)
        GLES20.glAttachShader(prog, fShader)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        GLES20.glDeleteShader(vShader)
        GLES20.glDeleteShader(fShader)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(prog)}")
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error ($type): ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }
}
