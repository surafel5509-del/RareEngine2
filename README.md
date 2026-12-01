# Unity Mobile

**Unity Mobile** is a professional, Unity-class 3D game engine for Android —
a from-scratch, pure-Java engine core with an OpenGL ES 3.0 renderer, a dark,
editor-style application shell, procedural demo scenes and a complete asset
pipeline (textures, materials, animation, skeletons) with **zero binary assets
shipped in the repository**.

> *Create without limits.*

---

## ✨ What it is

| Pillar | What you get |
| --- | --- |
| **Engine core** (`engine-core`) | Pure Java 17, no Android dependencies — math (vectors, quaternions, matrices, frustum, rays & AABB picking), scene graph with a Unity-like `GameObject`/`Component` lifecycle, animation (curves, clips, crossfade blending, biped skeletons), graphics data (meshes, sub-meshes, materials, procedural textures, mipmaps, atlases), and a deterministic **3D physics system** (gravity, sphere rigid bodies, contacts, sleeping). |
| **Renderer** (`app/gl`) | OpenGL ES 3.0 via GLES30 — gradient sky dome, lit (Blinn-Phong) / unlit / GPU-skinned shader paths, opaque→transparent sort, blob contact shadows, frame statistics, and editor **play/pause/step** simulation control. |
| **Editor-style shell** (`app`) | Dark UI inspired by the Unity 6 editor chrome: branded splash → project hub → fullscreen viewport with HUD, or straight into the **in-app editor**: live hierarchy, inspector (transform / material / components), engine console, spawn menu — with play / pause / step / reset on the live scene. |
| **Demos** | Three procedural scenes — **3D Showcase**, **Material Lab**, **Skeletal Animation** (authored Idle / March / Wave clips with blended crossfades) — plus the **Editor Sandbox**, a fully editable open scene with live physics. |

---

## 📱 Screenshots & flow

Cold start lands on the **Unity Mobile splash** (mark, wordmark, tagline), then the
**hub**: scene cards (editor first, then the three demos), an engine/render chip row, and a bottom action bar
(Settings · About). Tapping a scene opens the **demo viewport** — drag to orbit,
pinch to zoom, tap to interact — with a translucent HUD (close, scene title,
reset camera, FPS / draw-call / triangle overlay, dynamic mode chip).

---

## 🏗️ Architecture

```
UnityMobile/
├─ engine-core/                 # Pure Java engine — no Android imports
│  └─ com.unitymobile.engine
│     ├─ math/                  # Vector2/3, Quaternion, Matrix4, Frustum, Plane, Ray3 (AABB intersect), …
│     ├─ physics/               # PhysicsWorld (deterministic sphere dynamics) + RigidBody3D
│     ├─ scene/                 # GameObject, Component, Transform, Scene, SceneManager, EngineLoop
│     ├─ animation/             # AnimationClip, curves, Animator (hierarchy + GPU skinning), Skeleton
│     ├─ graphics/              # Mesh (+SubMesh, skinning), Material, Texture2D (+ procedural factories), PrimitiveFactory, TextureAtlas, MipmapGenerator, ObjLoader
│     ├─ render/                # Camera, Light, MeshRenderer
│     └─ util/                  # Log (sink-installable)
├─ app/                         # Android shell — GLES3 renderer + dark UI
│  ├─ assets/shaders/           # GLSL ES 3.00: Lit, LitSkinned, Unlit, Sky (.vert/.frag)
│  └─ java/com/unitymobile/app/
│     ├─ SplashActivity · MainMenuActivity · EditorActivity · EngineDemoActivity · SettingsActivity · AboutActivity · CrashHandler
│     ├─ gl/                    # EngineGlRenderer (play/pause/step + scene reload), GlEngineView, GlProgram, GlMesh, GlTexture, ShaderAssets
│     ├─ util/                  # InMemoryLog (console ring buffer)
│     └─ demos/                 # DemoSceneFactory (4 scenes incl. editor sandbox), OrbitCamera, RobotController, Spin
└─ .github/workflows/           # ci.yml (engine self-test + debug APK) · smoke.yml (emulator: menu → editor + demos)
```

**Design conventions** — right-handed, Y-up world; camera/forward = local **−Z**;
local TRS composed up the parent chain; world scale = component-wise product of
local scales; skinning attributes land on locations 3 (indices, floats) and
4 (weights, floats).

---

## 🚀 Build & run

Requirements: JDK 17+, Android SDK (platform 34, build-tools 34), Gradle wrapper (bundled, Gradle 8.9).

```bash
# Engine only (headless, fast)
./gradlew :engine-core:classes :engine-core:engineSelfTest

# Android app (debug APK)
./gradlew :app:assembleDebug

# Install on a device / emulator (API 24+, GLES 3.0 GPU required)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> `engineSelfTest` compiles and runs `com.unitymobile.engine.SelfTest` — a zero-dependency
> suite covering math, primitives, animation sampling/blending, the scene graph, the
> component lifecycle and color parsing.

---

## 🎬 The four scenes

| Scene | What to look for |
| --- | --- |
| **ENGINE · Editor** | The full in-app editor: hierarchy panel, live inspector, engine console, spawn menu (Cube / Sphere / Capsule / Rock / Point Light), tap-to-select in the viewport, play / pause / step / reset, and a bouncy-ball rigid body on a real physics solver. |
| **DEMO_01 · 3D Showcase** | Gradient sky dome, key-light Blinn-Phong shading, procedural grass (noise texture, tiled UVs), stone pedestal, spinning hero cube, accent capsules, rock, blob contact shadows. |
| **DEMO_02 · Material Lab** | Dark showroom, grid-panel floor, three pedestals: Polished Chrome vs Weathered Stone vs a preset-cycled sphere (Chrome → Stone → Neon Circuit → Hazard Check) with a UV-tiled neon grid texture. |
| **DEMO_03 · Skeletal Animation** | Procedurally rigged biped (pelvis/spine/chest/head/arms/legs) driven by authored **Idle**, **March** and **Wave** clips. Tap to cycle modes — crossfade blending is visible live in the HUD chip. |

---

## 🧱 Engine feature map (selected)

- **Scene graph** — `GameObject` + `Component` lifecycle (`awake → onEnable → start → update → lateUpdate → onDisable → onDestroy`), tag/layer, pre-order `walk()`, instantiate-with-component-copy.
- **Physics** — deterministic `PhysicsWorld` (semi-implicit Euler, sphere-vs-sphere impulses, positional de-penetration, ground plane, sleep) driving `RigidBody3D` components; honours `Time.timeScale` so the editor's pause/step buttons freeze or single-step the simulation.
- **Picking** — `Ray3.intersectAabb` + world-space mesh bounds give tap-to-select in the editor viewport; transparent decals are excluded.
- **In-app editor** — `EditorActivity`: live hierarchy (indented tree, CAM/LIGHT/BODY/SIM tags), inspector (transform readouts, nudge/rotate/scale, material swatch + color cycling, component list), engine console (`InMemoryLog` ring buffer), spawn menu, undo-free scene reset.
- **Animation** — `AnimationClip` builders (`position/rotation/scale` path-bound channels), smoothstep-crossfaded clip blending, `Skeleton` bind poses, GPU palette export (`uBones[48]`, ≤ 48 bones), hierarchy mode for bone-node rigs.
- **Textures** — RGBA8 `Texture2D` with mip chain generation, anisotropic filtering, wrap/filter modes, plus procedural factories: `noise`, `grid`, `checkerboard`, `radialGradient`; `TextureAtlas` bin packing; `MipmapGenerator` box filter; `ObjLoader`.
- **Materials & shaders** — `Material` (Lit / LitSkinned / Unlit) with float/color/texture slots; shaders live in `app/src/main/assets/shaders/` and are authored in GLSL ES 3.00.
- **Robustness** — global crash handler (`crash_*.txt` reports + copy-to-clipboard screen), installable `Log` sinks, `Time` with configurable scale, self-test suite.

---

## ✅ Verification status

- engine-core: **syntax-clean** (all files parse) and **symbol-clean** (every statically-resolvable call site verified against declarations — no missing members); self-test suite ships and runs in CI.
- app: syntax-clean and symbol-clean against engine-core declarations; **APK assembly requires the Android SDK** and runs in CI (`.github/workflows/ci.yml`) — it is not possible to link `android.*` in a sandbox without the SDK.

---

## 📄 License & credits

- Unity Mobile Engine & editor shell — **MIT License**, © 2025-2026 Rare Developer.
- Physics: vendored **jbox2d** (zlib license) — see `engine-core/ENGINE-CORE-THIRD-PARTY-LICENSE.txt`.
- "Unity" is a trademark of Unity Technologies; Unity Mobile is an independent, clean-room project not affiliated with or endorsed by Unity Technologies.
