#!/usr/bin/env bash
set -euo pipefail
pico_emulator_root="${PICO_EMULATOR_DIR:-$HOME/Library/PICO/swan_rls_spaceos_K_pico_emulator_mac_20260902}"
if [[ ! -x "$pico_emulator_root/picoemulator/emulator" ]]; then
    printf '%s\n' '未找到 PICO 模拟器，请通过 PICO_EMULATOR_DIR 指定官方模拟器解压目录。' >&2
    exit 1
fi
exec "$pico_emulator_root/picoemulator/emulator" -avd Pico -port 5564 -gpu "${PICO_GPU:-angle_indirect}" -allow-host-audio -writable-system -feature GuestAngle,GuestUsesAngle,VulkanNativeSwapchain "$@"
