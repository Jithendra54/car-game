package com.example.game.gl

import android.opengl.GLES30
import android.util.Log

object ApexPbrShaders {

    private const val SHADOW_VS = """#version 300 es
layout(location = 0) in vec3 aPosition;
uniform mat4 uLightMvp;
void main() {
    gl_Position = uLightMvp * vec4(aPosition, 1.0);
}
"""

    private const val SHADOW_FS = """#version 300 es
precision mediump float;
void main() {
    // Depth written automatically
}
"""

    private const val SKY_VS = """#version 300 es
layout(location = 0) in vec2 aPosition;
out vec2 vNdc;
void main() {
    vNdc = aPosition;
    gl_Position = vec4(aPosition, 0.9999, 1.0);
}
"""

    private const val SKY_FS = """#version 300 es
precision highp float;
in vec2 vNdc;
out vec4 fragColor;

uniform vec3 uCamForward;
uniform vec3 uCamRight;
uniform vec3 uCamUp;
uniform float uTanHalfFov;
uniform float uAspect;
uniform vec3 uSunDir;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform vec3 uSkySunGlow;
uniform float uStarVisibility;
uniform float uNitroGlow;
uniform float uTime;

float hash21(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

void main() {
    vec3 ray = normalize(
        uCamForward +
        uCamRight * (vNdc.x * uAspect * uTanHalfFov) +
        uCamUp * (vNdc.y * uTanHalfFov)
    );
    float up = clamp(ray.y, -0.2, 1.0);
    float horizonT = smoothstep(-0.02, 0.35, up);
    float zenithT = smoothstep(0.20, 0.92, up);

    vec3 col = mix(uSkyHorizon, mix(uSkyHorizon * 0.72, uSkyZenith, 0.45), horizonT);
    col = mix(col, uSkyZenith, zenithT);

    // Mie Solar / Lunar Aureole & Disc
    float sunDot = max(dot(ray, normalize(uSunDir)), 0.0);
    float mieGlow = pow(sunDot, 12.0) * 0.55 + pow(sunDot, 96.0) * 1.4;
    float sunDisc = smoothstep(0.9988, 0.9997, sunDot) * 4.5;
    col += uSkySunGlow * (mieGlow + sunDisc) * smoothstep(-0.15, 0.12, ray.y);

    // Subtle high-altitude wispy cloud layer
    if (ray.y > 0.02) {
        vec2 cloudUv = ray.xz / (ray.y + 0.18) * 1.35 + vec2(uTime * 0.008, uTime * 0.004);
        float c1 = noise2(cloudUv);
        float c2 = noise2(cloudUv * 2.3 + 4.1);
        float cloud = smoothstep(0.52, 0.85, c1 * 0.65 + c2 * 0.35) * smoothstep(0.02, 0.28, ray.y);
        vec3 cloudCol = mix(uSkyHorizon * 0.9, uSkySunGlow * 1.15, pow(sunDot, 4.0) * 0.65 + 0.15);
        col = mix(col, cloudCol, cloud * 0.38);
    }

    // Distant horizon metropolis glow band
    float cityHaze = exp(-pow(abs(ray.y - 0.015) * 18.0, 2.0));
    col += mix(vec3(0.0, 0.42, 0.68), uSkySunGlow * 0.55, 0.4) * cityHaze * (0.28 + uNitroGlow * 0.32);

    // Twinkling stars in clear upper night sky
    if (uStarVisibility > 0.05 && ray.y > 0.16) {
        vec2 starGrid = floor(vec2(atan(ray.z, ray.x) * 95.0, ray.y * 160.0));
        float st = hash21(starGrid);
        if (st > 0.992) {
            float twinkle = 0.55 + 0.45 * sin(uTime * 2.8 + st * 60.0);
            col += vec3(0.78, 0.88, 1.0) * twinkle * uStarVisibility * smoothstep(0.16, 0.55, ray.y);
        }
    }

    fragColor = vec4(col, 1.0);
}
"""

    private const val PBR_VS = """#version 300 es
layout(location = 0) in vec3 aPosition;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec3 aTangent;
layout(location = 3) in vec2 aUv;
layout(location = 4) in vec3 aColor;
layout(location = 5) in vec3 aMatAttr;

uniform mat4 uMvpMatrix;
uniform mat4 uModelMatrix;
uniform mat4 uLightVpMatrix;

out vec3 vWorldPos;
out vec3 vNormal;
out vec3 vTangent;
out vec2 vUv;
out vec3 vColor;
out vec3 vMatAttr;
out vec4 vShadowCoord;

void main() {
    vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
    vWorldPos = worldPos.xyz;
    mat3 normalMat = mat3(uModelMatrix);
    vNormal = normalize(normalMat * aNormal);
    vTangent = normalize(normalMat * aTangent);
    vUv = aUv;
    vColor = aColor;
    vMatAttr = aMatAttr;
    vShadowCoord = uLightVpMatrix * worldPos;
    gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
}
"""

    private const val PBR_FS = """#version 300 es
precision highp float;
precision highp sampler2D;

in vec3 vWorldPos;
in vec3 vNormal;
in vec3 vTangent;
in vec2 vUv;
in vec3 vColor;
in vec3 vMatAttr;
in vec4 vShadowCoord;

out vec4 fragColor;

uniform sampler2D uAsphaltTex;
uniform sampler2D uAsphaltNormalTex;
uniform sampler2D uCarbonTex;
uniform sampler2D uCarbonNormalTex;
uniform sampler2D uBuildingTex;
uniform sampler2D uWaterNormalTex;
uniform sampler2D uTireTex;
uniform sampler2D uShadowMap;

uniform vec3 uCameraPos;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyZenith;
uniform vec3 uSkyHorizon;
uniform vec3 uSkySunGlow;
uniform vec3 uAmbientSky;
uniform vec3 uAmbientGround;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uRoadWetness;
uniform float uHeadlightStrength;
uniform float uCityGlowIntensity;
uniform float uTime;

uniform vec3 uHeadlightPos;
uniform vec3 uHeadlightDir;

uniform vec3 uPaintColor;
uniform float uUsePaintOverride;
uniform float uBrakeIntensity;
uniform float uIndicatorSignal;
uniform float uNitroIntensity;
uniform float uShadowEnabled;
uniform float uShadowSamples; // 1.0 = single tap fast path, 9.0 = 3x3 PCF
uniform float uEnvQuality;
uniform float uAlphaMode; // 0=opaque, 1=contact AO shadow, 2=underglow neon, 3=tire skidmark, 4=soft radial puff, 5=volumetric flame jet

const float PI = 3.14159265;

float D_GGX(float NdotH, float roughness) {
    float a = roughness * roughness;
    float a2 = a * a;
    float denom = NdotH * NdotH * (a2 - 1.0) + 1.0;
    return a2 / max(PI * denom * denom, 0.0001);
}

float G_Smith(float NdotV, float NdotL, float roughness) {
    float r = roughness + 1.0;
    float k = (r * r) / 8.0;
    float g1 = NdotV / (NdotV * (1.0 - k) + k);
    float g2 = NdotL / (NdotL * (1.0 - k) + k);
    return g1 * g2;
}

vec3 F_Schlick(float cosTheta, vec3 F0) {
    return F0 + (1.0 - F0) * pow(clamp(1.0 - cosTheta, 0.0, 1.0), 5.0);
}

vec3 sampleEnvReflection(vec3 R, float roughness) {
    float y = clamp(R.y, -0.35, 1.0);
    vec3 skyCol = mix(uSkyHorizon, uSkyZenith, smoothstep(0.0, 0.65, max(y, 0.0)));
    vec3 groundCol = mix(uAmbientGround * 0.7, uSkyHorizon * 0.45, smoothstep(-0.35, 0.02, y));
    vec3 baseEnv = mix(groundCol, skyCol, smoothstep(-0.04, 0.05, y));

    // Sun specular reflection lobe softened by roughness
    float sunDot = max(dot(R, normalize(uSunDir)), 0.0);
    float specExp = mix(210.0, 8.0, roughness);
    baseEnv += uSkySunGlow * pow(sunDot, specExp) * mix(2.0, 0.25, roughness);

    // Overhead automotive softbox / bridge reflection highlight strip (gives crisp curved body highlights)
    float softboxStrip = exp(-pow((y - 0.42) * 7.5, 2.0));
    float stripMod = 0.55 + 0.45 * smoothstep(-0.3, 0.7, cos(atan(R.z, R.x) * 2.0));
    baseEnv += mix(uSkyHorizon, vec3(0.92, 0.96, 1.0), 0.55) * softboxStrip * stripMod * mix(0.58, 0.08, roughness);

    // Metropolis city light reflection band along horizon
    if (uEnvQuality > 1.5) {
        float cityMask = exp(-pow((y - 0.08) * 9.0, 2.0));
        float azimuth = atan(R.z, R.x);
        float towers = smoothstep(0.25, 0.85, sin(azimuth * 14.0) * 0.5 + 0.5);
        vec3 neonBand = mix(vec3(0.05, 0.75, 1.0), vec3(1.0, 0.22, 0.55), sin(azimuth * 5.0) * 0.5 + 0.5);
        baseEnv += neonBand * cityMask * towers * uCityGlowIntensity * mix(0.68, 0.15, roughness);
    }
    return baseEnv;
}

float calcShadowPCF(vec3 N, vec3 L) {
    if (uShadowEnabled < 0.5) return 1.0;
    vec3 projCoords = vShadowCoord.xyz / max(vShadowCoord.w, 0.0001);
    projCoords = projCoords * 0.5 + 0.5;
    if (projCoords.x < 0.01 || projCoords.x > 0.99 || projCoords.y < 0.01 || projCoords.y > 0.99 || projCoords.z > 0.995) {
        return 1.0;
    }
    float bias = max(0.0018 * (1.0 - dot(N, L)), 0.0007);
    if (uShadowSamples < 1.5) {
        float depth = texture(uShadowMap, projCoords.xy).r;
        return (projCoords.z - bias > depth) ? 0.0 : 1.0;
    }
    vec2 texelSize = 1.0 / vec2(textureSize(uShadowMap, 0));
    float shadow = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            float pcfDepth = texture(uShadowMap, projCoords.xy + vec2(float(x), float(y)) * texelSize).r;
            shadow += (projCoords.z - bias > pcfDepth) ? 0.0 : 1.0;
        }
    }
    return shadow / 9.0;
}

void main() {
    float matId = floor(vMatAttr.x + 0.5);
    float ao = vMatAttr.y;
    float emRole = vMatAttr.z;

    // Special ground & volumetric FX decals
    if (uAlphaMode > 0.5) {
        if (uAlphaMode > 4.5) {
            // 5: Volumetric Afterburner Flame Jet & Mach Shock Ring (additive fade along plume vUv.y)
            float axialFade = smoothstep(0.0, 0.08, vUv.y) * pow(clamp(1.0 - vUv.y, 0.0, 1.0), 1.35);
            float corePulse = 0.85 + 0.15 * sin(uTime * 54.0 + vUv.y * 18.0);
            float shockDiamond = 0.65 + 0.45 * pow(max(sin(vUv.y * 22.0 - uTime * 36.0), 0.0), 3.0);
            float alpha = clamp(axialFade * clamp(uNitroIntensity, 0.2, 1.0), 0.0, 0.95);
            vec3 hdrFlame = uPaintColor * corePulse * shockDiamond * (1.4 + 1.8 * (1.0 - vUv.y));
            fragColor = vec4(hdrFlame * alpha, alpha);
            return;
        }
        if (uAlphaMode > 3.5) {
            // 4: Soft Radial Smoke / Plasma Puff Billboard (zero box edges!)
            vec2 c = (vUv - 0.5) * 2.0;
            float r2 = dot(c, c);
            if (r2 >= 1.0) discard;
            float falloff = pow(1.0 - r2, 2.2);
            float alpha = falloff * clamp(uNitroIntensity, 0.05, 0.95);
            fragColor = vec4(uPaintColor, alpha);
            return;
        }
        if (uAlphaMode > 2.5) {
            // 3: Rubber tire skidmark streak
            float edge = 1.0 - abs(vUv.x * 2.0 - 1.0);
            float alpha = smoothstep(0.0, 0.45, edge) * clamp(uNitroIntensity, 0.05, 0.72);
            fragColor = vec4(0.018, 0.02, 0.026, alpha);
            return;
        }
        vec2 centered = (vUv - 0.5) * 2.0;
        float distEdge = max(abs(centered.x), abs(centered.y));
        float radial = length(centered * vec2(1.05, 0.92));
        if (uAlphaMode < 1.5) {
            // 1: Soft car footprint contact shadow
            float mask = smoothstep(1.05, 0.28, radial) * smoothstep(1.05, 0.55, distEdge);
            fragColor = vec4(0.01, 0.012, 0.02, mask * 0.82);
            return;
        } else {
            // 2: Soft neon underglow halo around outer perimeter
            float halo = smoothstep(1.05, 0.45, radial) * smoothstep(0.15, 0.65, radial);
            fragColor = vec4(uPaintColor * 1.8, halo * 0.52);
            return;
        }
    }

    vec3 N = normalize(vNormal);
    vec3 T = normalize(vTangent - N * dot(N, vTangent));
    vec3 B = cross(N, T);
    mat3 TBN = mat3(T, B, N);

    vec3 albedo = vColor;
    float metallic = 0.0;
    float roughness = 0.5;
    float clearCoat = 0.0;
    float clearCoatRoughness = 0.05;
    float emissiveAmt = 0.0;
    vec3 emissiveCol = albedo;

    if (matId < 0.5) {
        // 0: Automotive Metallic Clear-Coat Paint (rich pigment + deep glossy dielectric topcoat)
        albedo = mix(vColor, uPaintColor, uUsePaintOverride);
        metallic = 0.56;
        roughness = 0.21;
        clearCoat = 1.0;
        clearCoatRoughness = 0.022;
    } else if (matId < 1.5) {
        // 1: Autoclave Lacquered Twill Carbon Fibre
        vec4 cTex = texture(uCarbonTex, vUv * 4.5);
        vec3 cNorm = texture(uCarbonNormalTex, vUv * 4.5).xyz * 2.0 - 1.0;
        N = normalize(TBN * mix(vec3(0.0, 0.0, 1.0), cNorm, 0.72));
        albedo = cTex.rgb * 0.36;
        metallic = 0.16;
        roughness = 0.22;
        clearCoat = 0.88;
        clearCoatRoughness = 0.042;
    } else if (matId < 2.5) {
        // 2: Smoked Automotive Visor Glass & Glazing
        albedo = vec3(0.012, 0.020, 0.036);
        metallic = 0.05;
        roughness = 0.025;
        clearCoat = 1.0;
        clearCoatRoughness = 0.016;
    } else if (matId < 3.5) {
        // 3: Vulcanized Tire Rubber
        vec4 tTex = texture(uTireTex, vUv);
        albedo = tTex.rgb;
        metallic = 0.0;
        roughness = tTex.a;
    } else if (matId < 4.5) {
        // 4: Forged Alloy / Brushed Titanium / Chrome
        metallic = 0.92;
        roughness = mix(0.24, 0.14, clamp(dot(vColor, vec3(0.333)), 0.0, 1.0));
        clearCoat = 0.35;
        clearCoatRoughness = 0.06;
    } else if (matId < 5.5) {
        // 5: Deep Matte Interior / Wheelhouse Liner / Mesh Cavity
        metallic = 0.02;
        roughness = 0.90;
    } else if (matId < 6.5) {
        // 6: Wet / Textured Asphalt Road with Dynamic Rain Puddles & Street Reflections
        vec4 aTex = texture(uAsphaltTex, vec2(vUv.x * 2.5, vUv.y));
        vec3 aNorm = texture(uAsphaltNormalTex, vec2(vUv.x * 2.5, vUv.y)).xyz * 2.0 - 1.0;
        float puddle = smoothstep(0.38, 0.84, aTex.a * uRoadWetness);
        N = normalize(TBN * mix(aNorm, vec3(0.0, 0.0, 1.0), puddle * 0.90));
        albedo = aTex.rgb * mix(1.0, 0.52, puddle);
        metallic = 0.04;
        roughness = mix(0.72, 0.045, puddle);
        clearCoat = puddle * 0.95;
        clearCoatRoughness = 0.028;
    } else if (matId < 7.5) {
        // 7: Architectural Skyscraper Glass & Mullions
        vec4 bTex = texture(uBuildingTex, vUv);
        albedo = bTex.rgb;
        float windowMask = bTex.a;
        metallic = mix(0.12, 0.42, windowMask > 0.05 ? 1.0 : 0.0);
        roughness = (windowMask > 0.05) ? 0.06 : 0.68;
        clearCoat = (windowMask > 0.05) ? 0.90 : 0.0;
        emissiveAmt = windowMask * uCityGlowIntensity * 1.65;
        emissiveCol = bTex.rgb;
    } else if (matId < 8.5) {
        // 8: Animated Coastal Ocean Water
        vec2 wUv1 = vUv + vec2(uTime * 0.022, uTime * 0.014);
        vec2 wUv2 = vUv * 1.7 - vec2(uTime * 0.015, uTime * 0.028);
        vec3 wn1 = texture(uWaterNormalTex, wUv1).xyz * 2.0 - 1.0;
        vec3 wn2 = texture(uWaterNormalTex, wUv2).xyz * 2.0 - 1.0;
        vec3 wn = normalize(wn1 + wn2);
        N = normalize(TBN * vec3(wn.x * 0.55, wn.y * 0.55, 1.0));
        albedo = vec3(0.015, 0.07, 0.14);
        metallic = 0.05;
        roughness = 0.06;
        clearCoat = 1.0;
        clearCoatRoughness = 0.03;
    } else if (matId < 9.5) {
        // 9: Roadside Palm / Tree Foliage
        metallic = 0.0;
        roughness = 0.84;
    } else {
        // 10: Anodized Calipers & Road Markings
        metallic = 0.35;
        roughness = 0.32;
        clearCoat = 0.5;
    }

    // Dynamic Emissive Roles (Headlights, Brake Lights, Indicators, Nitro Exhaust)
    if (emRole > 0.01) {
        if (emRole < 1.2) {
            emissiveAmt = emRole * (0.85 + 0.55 * uCityGlowIntensity);
            emissiveCol = mix(albedo, uPaintColor, uUsePaintOverride);
        } else if (emRole < 2.2) {
            // Brake lights flare intensely on braking/drifting
            emissiveAmt = 0.45 + uBrakeIntensity * 3.8;
            emissiveCol = vec3(1.0, 0.05, 0.08);
        } else if (emRole < 3.2) {
            // Left Amber Turn Indicator
            float blink = step(0.5, fract(uTime * 2.6));
            emissiveAmt = (uIndicatorSignal < -0.5) ? (blink * 2.8) : 0.05;
            emissiveCol = vec3(1.0, 0.55, 0.02);
        } else if (emRole < 4.2) {
            // Right Amber Turn Indicator
            float blink = step(0.5, fract(uTime * 2.6));
            emissiveAmt = (uIndicatorSignal > 0.5) ? (blink * 2.8) : 0.05;
            emissiveCol = vec3(1.0, 0.55, 0.02);
        } else if (emRole < 5.2) {
            // LED Headlight Projector
            emissiveAmt = 0.65 + uHeadlightStrength * 3.4;
            emissiveCol = vec3(0.92, 0.98, 1.0);
        } else {
            // Nitro Exhaust Core
            emissiveAmt = 0.25 + uNitroIntensity * 4.2;
            emissiveCol = mix(vec3(0.0, 0.85, 1.0), vec3(1.0, 0.18, 0.72), max(uNitroIntensity - 1.0, 0.0));
        }
    }

    vec3 V = normalize(uCameraPos - vWorldPos);
    vec3 L = normalize(uSunDir);
    vec3 H = normalize(L + V);
    float NdotV = max(dot(N, V), 0.001);
    float NdotL = max(dot(N, L), 0.0);
    float NdotH = max(dot(N, H), 0.0);
    float HdotV = max(dot(H, V), 0.0);

    // Base PBR Cook-Torrance Direct Sun/Moon Contribution
    vec3 F0 = mix(vec3(0.04), albedo, metallic);
    float NDF = D_GGX(NdotH, max(roughness, 0.04));
    float G = G_Smith(NdotV, NdotL, roughness);
    vec3 F = F_Schlick(HdotV, F0);
    vec3 spec = (NDF * G * F) / max(4.0 * NdotV * NdotL, 0.001);
    vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
    vec3 sunDirect = (kD * albedo / PI + spec) * uSunColor * NdotL;

    // Clear-Coat Dielectric Top Layer (essential for glossy wet car paint & glass!)
    if (clearCoat > 0.01) {
        float ccD = D_GGX(NdotH, clearCoatRoughness);
        float ccG = G_Smith(NdotV, NdotL, clearCoatRoughness);
        vec3 ccF = F_Schlick(HdotV, vec3(0.04));
        vec3 ccSpec = (ccD * ccG * ccF) / max(4.0 * NdotV * NdotL, 0.001);
        sunDirect += ccSpec * uSunColor * NdotL * clearCoat;
    }

    float shadow = calcShadowPCF(N, L);
    float creaseAo = (matId < 5.5 || matId > 9.5) ? mix(0.26, 1.0, ao) : 1.0;
    vec3 color = sunDirect * shadow * creaseAo;

    // Hemisphere GI Ambient + IBL Environment Reflections
    vec3 hemiAmbient = mix(uAmbientGround, uAmbientSky, N.y * 0.5 + 0.5);
    vec3 diffuseIBL = hemiAmbient * albedo * (1.0 - metallic) * ao;

    vec3 R = reflect(-V, N);
    vec3 envColor = sampleEnvReflection(R, roughness);
    vec3 F_env = F_Schlick(NdotV, F0);
    vec3 specIBL = envColor * F_env * mix(1.0, 0.35, roughness) * ao;

    if (clearCoat > 0.01) {
        vec3 ccEnv = sampleEnvReflection(R, clearCoatRoughness);
        float ccBase = (matId > 1.5 && matId < 2.5) ? 0.075 : 0.045;
        vec3 ccF_env = F_Schlick(NdotV, vec3(ccBase));
        specIBL += ccEnv * ccF_env * clearCoat * ao;
    }

    color += diffuseIBL + specIBL;

    // Player Headlight Twin Spotlight Cone onto road & scenery
    if (uHeadlightStrength > 0.05 && matId > 5.5) {
        vec3 toFrag = vWorldPos - uHeadlightPos;
        float fragDist = length(toFrag);
        vec3 fragDir = toFrag / max(fragDist, 0.001);
        float spotCos = dot(fragDir, normalize(uHeadlightDir));
        float spot = smoothstep(0.76, 0.96, spotCos) * clamp(1.0 - fragDist / 95.0, 0.0, 1.0);
        float beamNdotL = max(dot(N, -fragDir), 0.15);
        color += albedo * vec3(0.88, 0.95, 1.0) * spot * beamNdotL * uHeadlightStrength * 1.45;
        // Wet asphalt headlight specular gleam
        vec3 hLight = normalize(-fragDir + V);
        float hlSpec = pow(max(dot(N, hLight), 0.0), mix(16.0, 140.0, 1.0 - roughness));
        color += vec3(0.95, 0.98, 1.0) * hlSpec * spot * uHeadlightStrength * 0.55;
    }

    // Add HDR Emissive Lights (Headlights, Brakes, Skyline Windows, Nitro)
    color += emissiveCol * emissiveAmt;

    // Atmospheric Perspective (Distance & Height Exponential Fog)
    float viewDist = length(uCameraPos - vWorldPos);
    float heightFactor = exp(-max(vWorldPos.y, 0.0) * 0.018);
    float fogAmt = clamp((1.0 - exp(-viewDist * uFogDensity)) * mix(0.65, 1.0, heightFactor), 0.0, 0.94);
    color = mix(color, uFogColor, fogAmt);

    fragColor = vec4(color, 1.0);
}
"""

    private const val QUAD_VS = """#version 300 es
layout(location = 0) in vec2 aPosition;
out vec2 vUv;
void main() {
    vUv = aPosition * 0.5 + 0.5;
    gl_Position = vec4(aPosition, 0.0, 1.0);
}
"""

    private const val BLOOM_THRESHOLD_FS = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uSceneTex;
uniform float uThreshold;
void main() {
    vec3 col = texture(uSceneTex, vUv).rgb;
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    float soft = clamp((luma - uThreshold) / max(luma, 0.001), 0.0, 1.0);
    fragColor = vec4(col * soft * 1.15, 1.0);
}
"""

    private const val BLUR_FS = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uInputTex;
uniform vec2 uTexelOffset;
void main() {
    vec3 res = texture(uInputTex, vUv).rgb * 0.227027;
    res += texture(uInputTex, vUv + uTexelOffset * 1.384615).rgb * 0.316216;
    res += texture(uInputTex, vUv - uTexelOffset * 1.384615).rgb * 0.316216;
    res += texture(uInputTex, vUv + uTexelOffset * 3.230769).rgb * 0.070270;
    res += texture(uInputTex, vUv - uTexelOffset * 3.230769).rgb * 0.070270;
    fragColor = vec4(res, 1.0);
}
"""

    private const val COMPOSITE_FS = """#version 300 es
precision highp float;
precision highp sampler2D;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uSceneTex;
uniform sampler2D uBloomTex;
uniform sampler2D uDepthTex;
uniform vec2 uTexelSize;
uniform float uBloomStrength;
uniform float uExposure;
uniform float uMotionBlurAmount;
uniform float uDofStrength;
uniform float uDofFocusDepth;
uniform float uFxaaEnabled;

vec3 acesToneMap(vec3 x) {
    float a = 2.51;
    float b = 0.03;
    float c = 2.43;
    float d = 0.59;
    float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

float luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

vec3 sampleSceneAntiAliased(vec2 uv) {
    vec3 center = texture(uSceneTex, uv).rgb;
    if (uFxaaEnabled < 0.5) return center;

    vec3 nw = texture(uSceneTex, uv + vec2(-uTexelSize.x, -uTexelSize.y)).rgb;
    vec3 ne = texture(uSceneTex, uv + vec2(uTexelSize.x, -uTexelSize.y)).rgb;
    vec3 sw = texture(uSceneTex, uv + vec2(-uTexelSize.x, uTexelSize.y)).rgb;
    vec3 se = texture(uSceneTex, uv + vec2(uTexelSize.x, uTexelSize.y)).rgb;

    float lC = luma(center);
    float lNW = luma(nw);
    float lNE = luma(ne);
    float lSW = luma(sw);
    float lSE = luma(se);

    float lMin = min(lC, min(min(lNW, lNE), min(lSW, lSE)));
    float lMax = max(lC, max(max(lNW, lNE), max(lSW, lSE)));
    if (lMax - lMin < max(0.0312, lMax * 0.125)) return center;

    vec2 dir = vec2(
        -((lNW + lNE) - (lSW + lSE)),
        (lNW + lSW) - (lNE + lSE)
    );
    float dirReduce = max((lNW + lNE + lSW + lSE) * 0.03125, 0.0078125);
    float rcpDirMin = 1.0 / (min(abs(dir.x), abs(dir.y)) + dirReduce);
    dir = clamp(dir * rcpDirMin, vec2(-6.0), vec2(6.0)) * uTexelSize;

    vec3 rgbA = 0.5 * (
        texture(uSceneTex, uv + dir * (1.0 / 3.0 - 0.5)).rgb +
        texture(uSceneTex, uv + dir * (2.0 / 3.0 - 0.5)).rgb
    );
    vec3 rgbB = rgbA * 0.5 + 0.25 * (
        texture(uSceneTex, uv + dir * -0.5).rgb +
        texture(uSceneTex, uv + dir * 0.5).rgb
    );
    float lB = luma(rgbB);
    return (lB < lMin || lB > lMax) ? rgbA : rgbB;
}

void main() {
    vec3 hdr = sampleSceneAntiAliased(vUv);

    // High-speed radial motion blur radiating from chase center (keeps car center sharp!)
    if (uMotionBlurAmount > 0.002) {
        vec2 center = vec2(0.5, 0.44);
        vec2 delta = vUv - center;
        float radiusMask = smoothstep(0.18, 0.72, length(delta));
        vec2 stepUv = delta * uMotionBlurAmount * radiusMask * 0.035;
        vec3 blurAcc = hdr;
        for (int i = 1; i <= 5; i++) {
            blurAcc += texture(uSceneTex, clamp(vUv - stepUv * float(i), 0.002, 0.998)).rgb;
        }
        hdr = mix(hdr, blurAcc / 6.0, radiusMask * 0.78);
    }

    // Garage Showroom Depth-of-Field Bokeh on distant studio background
    if (uDofStrength > 0.005) {
        float depth = texture(uDepthTex, vUv).r;
        float coc = clamp((depth - uDofFocusDepth) * 18.0, 0.0, 1.0) * uDofStrength;
        if (coc > 0.04) {
            vec2 off = uTexelSize * (2.5 + coc * 6.5);
            vec3 bokeh = hdr;
            bokeh += texture(uSceneTex, vUv + vec2(off.x, 0.0)).rgb;
            bokeh += texture(uSceneTex, vUv - vec2(off.x, 0.0)).rgb;
            bokeh += texture(uSceneTex, vUv + vec2(0.0, off.y)).rgb;
            bokeh += texture(uSceneTex, vUv - vec2(0.0, off.y)).rgb;
            bokeh += texture(uSceneTex, vUv + vec2(off.x, off.y)).rgb;
            bokeh += texture(uSceneTex, vUv - vec2(off.x, off.y)).rgb;
            hdr = mix(hdr, bokeh / 7.0, coc * 0.85);
        }
    }

    // Add HDR Bloom
    if (uBloomStrength > 0.005) {
        hdr += texture(uBloomTex, vUv).rgb * uBloomStrength;
    }

    // ACES Filmic Tone Mapping + Exposure + Subtle Cinematic Vignette
    vec3 mapped = acesToneMap(hdr * uExposure);
    vec3 srgb = pow(mapped, vec3(1.0 / 2.2));
    float vig = 1.0 - dot(vUv - 0.5, vUv - 0.5) * 0.34;
    fragColor = vec4(srgb * clamp(vig, 0.76, 1.0), 1.0);
}
"""

    class ShadowDepthProgram {
        val programId = compileProgram(SHADOW_VS, SHADOW_FS)
        val uLightMvp = GLES30.glGetUniformLocation(programId, "uLightMvp")
    }

    class SkyDomeProgram {
        val programId = compileProgram(SKY_VS, SKY_FS)
        val uCamForward = GLES30.glGetUniformLocation(programId, "uCamForward")
        val uCamRight = GLES30.glGetUniformLocation(programId, "uCamRight")
        val uCamUp = GLES30.glGetUniformLocation(programId, "uCamUp")
        val uTanHalfFov = GLES30.glGetUniformLocation(programId, "uTanHalfFov")
        val uAspect = GLES30.glGetUniformLocation(programId, "uAspect")
        val uSunDir = GLES30.glGetUniformLocation(programId, "uSunDir")
        val uSkyZenith = GLES30.glGetUniformLocation(programId, "uSkyZenith")
        val uSkyHorizon = GLES30.glGetUniformLocation(programId, "uSkyHorizon")
        val uSkySunGlow = GLES30.glGetUniformLocation(programId, "uSkySunGlow")
        val uStarVisibility = GLES30.glGetUniformLocation(programId, "uStarVisibility")
        val uNitroGlow = GLES30.glGetUniformLocation(programId, "uNitroGlow")
        val uTime = GLES30.glGetUniformLocation(programId, "uTime")
    }

    class PbrSceneProgram {
        val programId = compileProgram(PBR_VS, PBR_FS)
        val uMvpMatrix = GLES30.glGetUniformLocation(programId, "uMvpMatrix")
        val uModelMatrix = GLES30.glGetUniformLocation(programId, "uModelMatrix")
        val uLightVpMatrix = GLES30.glGetUniformLocation(programId, "uLightVpMatrix")

        val uAsphaltTex = GLES30.glGetUniformLocation(programId, "uAsphaltTex")
        val uAsphaltNormalTex = GLES30.glGetUniformLocation(programId, "uAsphaltNormalTex")
        val uCarbonTex = GLES30.glGetUniformLocation(programId, "uCarbonTex")
        val uCarbonNormalTex = GLES30.glGetUniformLocation(programId, "uCarbonNormalTex")
        val uBuildingTex = GLES30.glGetUniformLocation(programId, "uBuildingTex")
        val uWaterNormalTex = GLES30.glGetUniformLocation(programId, "uWaterNormalTex")
        val uTireTex = GLES30.glGetUniformLocation(programId, "uTireTex")
        val uShadowMap = GLES30.glGetUniformLocation(programId, "uShadowMap")

        val uCameraPos = GLES30.glGetUniformLocation(programId, "uCameraPos")
        val uSunDir = GLES30.glGetUniformLocation(programId, "uSunDir")
        val uSunColor = GLES30.glGetUniformLocation(programId, "uSunColor")
        val uSkyZenith = GLES30.glGetUniformLocation(programId, "uSkyZenith")
        val uSkyHorizon = GLES30.glGetUniformLocation(programId, "uSkyHorizon")
        val uSkySunGlow = GLES30.glGetUniformLocation(programId, "uSkySunGlow")
        val uAmbientSky = GLES30.glGetUniformLocation(programId, "uAmbientSky")
        val uAmbientGround = GLES30.glGetUniformLocation(programId, "uAmbientGround")
        val uFogColor = GLES30.glGetUniformLocation(programId, "uFogColor")
        val uFogDensity = GLES30.glGetUniformLocation(programId, "uFogDensity")
        val uRoadWetness = GLES30.glGetUniformLocation(programId, "uRoadWetness")
        val uHeadlightStrength = GLES30.glGetUniformLocation(programId, "uHeadlightStrength")
        val uCityGlowIntensity = GLES30.glGetUniformLocation(programId, "uCityGlowIntensity")
        val uTime = GLES30.glGetUniformLocation(programId, "uTime")

        val uHeadlightPos = GLES30.glGetUniformLocation(programId, "uHeadlightPos")
        val uHeadlightDir = GLES30.glGetUniformLocation(programId, "uHeadlightDir")

        val uPaintColor = GLES30.glGetUniformLocation(programId, "uPaintColor")
        val uUsePaintOverride = GLES30.glGetUniformLocation(programId, "uUsePaintOverride")
        val uBrakeIntensity = GLES30.glGetUniformLocation(programId, "uBrakeIntensity")
        val uIndicatorSignal = GLES30.glGetUniformLocation(programId, "uIndicatorSignal")
        val uNitroIntensity = GLES30.glGetUniformLocation(programId, "uNitroIntensity")
        val uShadowEnabled = GLES30.glGetUniformLocation(programId, "uShadowEnabled")
        val uShadowSamples = GLES30.glGetUniformLocation(programId, "uShadowSamples")
        val uEnvQuality = GLES30.glGetUniformLocation(programId, "uEnvQuality")
        val uAlphaMode = GLES30.glGetUniformLocation(programId, "uAlphaMode")
    }

    class BloomThresholdProgram {
        val programId = compileProgram(QUAD_VS, BLOOM_THRESHOLD_FS)
        val uSceneTex = GLES30.glGetUniformLocation(programId, "uSceneTex")
        val uThreshold = GLES30.glGetUniformLocation(programId, "uThreshold")
    }

    class GaussianBlurProgram {
        val programId = compileProgram(QUAD_VS, BLUR_FS)
        val uInputTex = GLES30.glGetUniformLocation(programId, "uInputTex")
        val uTexelOffset = GLES30.glGetUniformLocation(programId, "uTexelOffset")
    }

    class CompositeProgram {
        val programId = compileProgram(QUAD_VS, COMPOSITE_FS)
        val uSceneTex = GLES30.glGetUniformLocation(programId, "uSceneTex")
        val uBloomTex = GLES30.glGetUniformLocation(programId, "uBloomTex")
        val uDepthTex = GLES30.glGetUniformLocation(programId, "uDepthTex")
        val uTexelSize = GLES30.glGetUniformLocation(programId, "uTexelSize")
        val uBloomStrength = GLES30.glGetUniformLocation(programId, "uBloomStrength")
        val uExposure = GLES30.glGetUniformLocation(programId, "uExposure")
        val uMotionBlurAmount = GLES30.glGetUniformLocation(programId, "uMotionBlurAmount")
        val uDofStrength = GLES30.glGetUniformLocation(programId, "uDofStrength")
        val uDofFocusDepth = GLES30.glGetUniformLocation(programId, "uDofFocusDepth")
        val uFxaaEnabled = GLES30.glGetUniformLocation(programId, "uFxaaEnabled")
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e("ApexPbrShaders", "Shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun compileProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSource)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            Log.e("ApexPbrShaders", "Program link error: ${GLES30.glGetProgramInfoLog(program)}")
            GLES30.glDeleteProgram(program)
            return 0
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }
}
