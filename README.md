# Tuner (`com.kenzo.tuner`)

<p align="center">
  <img src="icon-512.png" width="112" alt="Tuner icon" />
</p>

Ultra-lightweight, **100% offline** Android root hardware tuner built specifically for **Xiaomi Redmi Note 3 (`kenzo`)** running KenzoOS v2.0.2 (Android 8.1 Oreo, Kernel `3.10.108`) with SukiSU-Nova / KernelSU.

## Highlights

- **Zero bloat:** Pure Java + native Android SDK (`minSdk 26`, `targetSdk 27`), R8 + `shrinkResources`, **no external dependencies** → release APK well under **1 MB**.
- **Zero permissions:** No `INTERNET`, no `STORAGE`, no `LOCATION`, no `RECEIVE_BOOT_COMPLETED`.
- **Zero background services:** Live telemetry refreshes every 2s *only* while the app is open (`onResume` → `onPause`).
- **Fast batched `su` engine:** Applies an entire profile in a single `su` shell call (< 200 ms).
- **Safe Apply-on-Boot:** Optional `/data/adb/service.d/tuner_boot.sh` (`chmod 755`, Unix LF) running after `sys.boot_completed=1` + 20s.
- **OLED black UI:** `#000000` background, `#14181A` charcoal cards, `#5EE6D4` mint-cyan accents.

## Hardware Controls

| Subsystem | Sysfs Controls |
| --- | --- |
| **CPU Little (4×A53)** | `scaling_{min,max}_freq` (`400–1401.6 MHz`) + `msm_performance` sync |
| **CPU Big (2×A72)** | `scaling_{min,max}_freq` (`400–1804.8 MHz`) + `msm_performance` sync |
| **Hotplug & Boost** | `cpu[1-5]/online` (`cpu0` locked ON) + `touchboost` |
| **GPU (Adreno 510)** | `min_freq`, `max_freq`, `governor`, `adrenoboost` (`0..3`) |
| **RAM / DDR Bus** | `cpubw` (`805–7104 MB/s`) + `qcom,cci.48` (`307.2–614.4 MHz`) |
| **Storage (eMMC 5.1)** | `scheduler`, `read_ahead_kb`, `iostats`, `clk_scaling/enable` |
| **Charging (PMI8952)** | `charging_enabled` + USB current limit (`300–2000 mA` clamped) |

## Built-in Editable Profiles

1. **Ultra Idle** — `cpu0` only (`400–691 MHz`), GPU `266.7 MHz` `powersave`, `cpubw` `805–1611`, `cci` `307.2`, `noop` `128 KB`.
2. **Media / YT** — `cpu0–3` (`400–1017 MHz`), GPU `266.7–300 MHz`, `cpubw` `805–2929`, `cci` `307–441`, `maple` `256 KB`.
3. **Balanced** — All 6 cores (`400–1190` / `400–1382 MHz`), GPU `266.7–480 MHz`, `cpubw` `805–5126`, `cci` `307–556`, `bfq` `512 KB`.
4. **Gaming Max** — All 6 cores (`400–1401.6` / `400–1804.8 MHz`), `touchboost=1`, GPU `266.7–600 MHz`, `adrenoboost=2`, `cpubw` `805–7104`, `cci` `307–614.4`, `deadline` `1024 KB`.

Built-in profiles are editable and can be restored anytime via **Reset Defaults**. Create unlimited custom profiles via **+ New**.

## Automated Signed Releases

GitHub Actions builds, signs, hashes (`.sha256`), and publishes a GitHub Release automatically whenever a `v*` tag is pushed (or triggered manually via `workflow_dispatch`).
