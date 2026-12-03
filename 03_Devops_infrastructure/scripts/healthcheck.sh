#!/usr/bin/env bash
# ==============================================================================
# Requirement 5: Automation - Server Health Check Script
# Displays Hostname, Uptime, CPU Usage, Memory Usage, Disk Usage,
# Nginx Running Status, and Top 5 Memory-Consuming Processes.
# Works on both Linux (Ubuntu/Rocky) and macOS.
# ==============================================================================
set -euo pipefail

OS_TYPE="$(uname -s)"

get_hostname() {
  hostname -s 2>/dev/null || hostname
}

get_uptime() {
  if [[ "${OS_TYPE}" == "Linux" ]] && [[ -r /proc/uptime ]]; then
    awk '{
      secs = int($1);
      days = int(secs / 86400);
      hours = int((secs % 86400) / 3600);
      mins = int((secs % 3600) / 60);
      if (days > 0) printf "%d Days, %d Hours\n", days, hours;
      else if (hours > 0) printf "%d Hours, %d Minutes\n", hours, mins;
      else printf "%d Minutes\n", mins;
    }' /proc/uptime
  else
    uptime | sed -E 's/.*up[[:space:]]+([^,]+(,[^,]+)?),.*/\1/' | xargs
  fi
}

get_cpu_usage() {
  if [[ "${OS_TYPE}" == "Linux" ]] && [[ -r /proc/stat ]]; then
    read -r _ u1 n1 s1 i1 w1 q1 sq1 st1 _ < /proc/stat
    sleep 0.5
    read -r _ u2 n2 s2 i2 w2 q2 sq2 st2 _ < /proc/stat
    awk -v u1="$u1" -v n1="$n1" -v s1="$s1" -v i1="$i1" -v w1="$w1" -v q1="$q1" -v sq1="$sq1" -v st1="$st1" \
        -v u2="$u2" -v n2="$n2" -v s2="$s2" -v i2="$i2" -v w2="$w2" -v q2="$q2" -v sq2="$sq2" -v st2="$st2" '
      BEGIN {
        idle1 = i1 + w1; idle2 = i2 + w2;
        total1 = u1 + n1 + s1 + i1 + w1 + q1 + sq1 + st1;
        total2 = u2 + n2 + s2 + i2 + w2 + q2 + sq2 + st2;
        dt = total2 - total1;
        di = idle2 - idle1;
        if (dt <= 0) { printf "0%%\n"; exit }
        printf "%.0f%%\n", ((dt - di) / dt) * 100;
      }'
  else
    top -l 1 -n 0 2>/dev/null | awk -F'[:,%]' '/CPU usage/ {
      gsub(/ /, "", $2); gsub(/ /, "", $4);
      printf "%.0f%%\n", ($2 + $4);
      exit
    }'
  fi
}

get_memory_usage() {
  if [[ "${OS_TYPE}" == "Linux" ]] && command -v free >/dev/null 2>&1; then
    free -m | awk '/^Mem:/ { printf "%.0f%%\n", ($3 / $2) * 100 }'
  else
    vm_stat | awk '
      /Pages active/    { active = $NF }
      /Pages wired/     { wired = $NF }
      /Pages occupied by compressor/ { comp = $NF }
      /Pages free/      { free = $NF }
      /Pages inactive/  { inactive = $NF }
      /Pages speculative/ { spec = $NF }
      END {
        gsub(/\./, "", active); gsub(/\./, "", wired); gsub(/\./, "", comp);
        gsub(/\./, "", free); gsub(/\./, "", inactive); gsub(/\./, "", spec);
        used = active + wired + comp;
        total = used + free + inactive + spec;
        if (total <= 0) { printf "0%%\n"; exit }
        printf "%.0f%%\n", (used / total) * 100;
      }'
  fi
}

get_disk_usage() {
  df -P / | awk 'NR==2 { print $5 }'
}

get_nginx_status() {
  if command -v systemctl >/dev/null 2>&1; then
    if systemctl is-active --quiet nginx 2>/dev/null; then
      echo "Running"
      return
    fi
  fi

  if pgrep -x nginx >/dev/null 2>&1; then
    echo "Running"
  elif command -v nginx >/dev/null 2>&1; then
    echo "Stopped"
  else
    echo "Not Installed"
  fi
}

get_top_processes() {
  if [[ "${OS_TYPE}" == "Linux" ]]; then
    ps -eo comm --sort=-%mem | awk 'NR>1 && NF>0 { print $1 }' | head -n 5
  else
    ps -axo comm -m | awk 'NR>1 && NF>0 {
      n = split($0, parts, "/");
      print parts[n];
    }' | head -n 5
  fi
}

printf 'Server Health Report\n'
printf '%s\n' '----------------------'
printf 'Hostname     : %s\n' "$(get_hostname)"
printf 'Uptime       : %s\n' "$(get_uptime)"
printf 'CPU Usage    : %s\n' "$(get_cpu_usage)"
printf 'Memory Usage : %s\n' "$(get_memory_usage)"
printf 'Disk Usage   : %s\n' "$(get_disk_usage)"
printf 'Services\n'
printf 'Nginx        : %s\n' "$(get_nginx_status)"
printf 'Top Processes\n'
get_top_processes
