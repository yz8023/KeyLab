#!/system/bin/sh
# Read-only, bounded log snapshots for the system-side input readers.

printf '\n=== KeyLab input access diagnostics v2 ===\n'
date
id
printf '\n=== System server identity ===\n'
ps -AZ | grep '[s]ystem_server'
printf '\n=== Module and input-related denial logs ===\n'
logcat -b all -d -t 20000 2>&1 | grep -i -E 'KeyLab physical reader|keylab-raw|avc:.*(system_server|sysfs|input_device)|KeyLab.*(bridge|reader|source)|logcat:|Permission denied'
printf '\n=== Kernel input-related denial logs ===\n'
dmesg 2>&1 | grep -i -E 'avc:.*(system_server|sysfs|input_device)|Permission denied|Operation not permitted'
printf '\n=== End of diagnostics ===\n'
