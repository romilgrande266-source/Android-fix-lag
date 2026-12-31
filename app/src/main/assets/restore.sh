for key in window_animation_scale transition_animation_scale animator_duration_scale; do
  if settings put global "$key" 1; then
    echo "OK - $key = 1x"
  else
    echo "HINDI GUMANA - $key"
  fi
done
