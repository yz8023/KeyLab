#!/system/bin/sh
# Read-only input discovery diagnostics. Never opens an evdev event stream.

printf '\n=== KeyLab input diagnostics v1 ===\n'
date
id
printf '\n=== Execution security context ===\n'
cat /proc/self/attr/current 2>&1
printf '\n=== Device and Android ===\n'
getprop ro.product.model
getprop ro.build.version.release
getprop ro.build.version.sdk
printf '\n=== SELinux mode ===\n'
getenforce 2>&1
printf '\n=== Kernel input device registry ===\n'
cat /proc/bus/input/devices 2>&1
printf '\n=== Sysfs input directory ===\n'
ls -ldZ /sys/class/input 2>&1
ls -l /sys/class/input 2>&1
printf '\n=== Per-event names and access ===\n'
for entry in /sys/class/input/event*; do
    [ -e "$entry" ] || continue
    printf '\n--- %s ---\n' "$entry"
    ls -ldZ "$entry" "$entry/device" "$entry/device/name" 2>&1
    printf 'device/name: '
    cat "$entry/device/name" 2>&1
    printf '\n'
    node="/dev/input/${entry##*/}"
    ls -lZ "$node" 2>&1
    if [ -r "$node" ]; then
        printf 'readable_by_current_context=yes\n'
    else
        printf 'readable_by_current_context=no\n'
    fi
done
printf '\n=== Dev input directory ===\n'
ls -ldZ /dev/input 2>&1
ls -lZ /dev/input 2>&1
printf '\n=== Recent KeyLab log lines (bounded snapshot) ===\n'
logcat -d -t 1500 2>&1 | grep -i -E 'keylab|customsidebuttonfunctions|com\.arena\.sidekeylab'
printf '\n=== End of diagnostics ===\n'
