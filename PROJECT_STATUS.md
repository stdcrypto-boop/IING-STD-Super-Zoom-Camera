# Project status — 2026-11-29

V0.1 development, not release ready.

Commits 333721dd68bfeae7dc227a01dd013993402e35fc and 01456b935aca91cb0c2c1d2c27177a6ffcd090f2 implement shared viewport, crop rectangle, zoom completion gating, capture lock, focus coordinate mapping, pending MediaStore writes and cleanup, executor shutdown, aiming reticle and gold controls. These are source changes, not device-tested features.

CI: push workflow exists; connector only lists PR-triggered runs, so push build result and APK are unverified. See https://github.com/stdcrypto-boop/IING-STD-Super-Zoom-Camera/actions .

Next: verify compile, validate viewport after layout, verify focus touch routing and zoom failure recovery, add supported stabilization, processing, night/moon modes, mini preview, video and launcher icon. Extreme digital zoom cannot recover optical detail.
