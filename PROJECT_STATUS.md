# Project status — 2026-11-29

V0.1 development, not release ready.

Commits 333721dd68bfeae7dc227a01dd013993402e35fc and 01456b935aca91cb0c2c1d2c27177a6ffcd090f2 implement shared viewport, crop rectangle, zoom completion gating, capture lock, focus coordinate mapping, pending MediaStore writes and cleanup, executor shutdown, aiming reticle and gold controls. These are source changes, not device-tested features.

CI: push workflow exists; connector only lists PR-triggered runs, so push build result and APK are unverified. See https://github.com/stdcrypto-boop/IING-STD-Super-Zoom-Camera/actions .

Next: verify compile, validate viewport after layout, verify focus touch routing and zoom failure recovery, add supported stabilization, processing, night/moon modes, mini preview, video and launcher icon. Extreme digital zoom cannot recover optical detail.

## Session 4 — 29 Nov 2026
Source changes: d96f05a51225b1ef71e061cc86e1b1eab0cd994f (viewport readiness, startup guard, destroyed activity guard, permission feedback, zoom generation token, zoom failure recovery, crop bounds); 60a8f3a76db9ed634fe93466b1f2180201ed4e7b (bounded sharpening, spatial smoothing and gamma); d76f8e4dd319ef0efc8f895b0c8a1d15c2156526 (normal/detail/night/moon presets, exposure compensation, torch); aad53354a957952bd57b2403b2788b7510e3f05d and 3ccc23627080f1c6db1ab914e3651b3ae6c6fed1 (launcher icon and manifest). Night/moon are basic presets, not computational night capture. Processing skips images above 12 MP and tiny crops. Five source commits, push CI configured, zero verified builds: connector returned empty PR-only workflow lists for all five. No device testing. Next: verify compile, stabilize supported preview, mini preview and video; test focus routing, extreme zoom output and memory use. APK not verified.
