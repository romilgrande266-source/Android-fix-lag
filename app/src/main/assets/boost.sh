# AyosLag boost script (tumatakbo sa Shizuku). Puwede mong i-edit.

if [ "$(id -u)" = "0" ]; then
  echo "Level: ROOT"
else
  echo "Level: ADB shell (hindi root)"
fi

step() {
  label="$1"
  shift
  if "$@" >/dev/null 2>&1; then
    echo "OK - $label"
  else
    echo "HINDI GUMANA - $label"
  fi
}

step "Animation 0.5x (window)" settings put global window_animation_scale 0.5
step "Animation 0.5x (transition)" settings put global transition_animation_scale 0.5
step "Animation 0.5x (animator)" settings put global animator_duration_scale 0.5
step "Linisin ang cache ng apps" pm trim-caches 999G
step "Isara ang cached background apps" am kill-all
