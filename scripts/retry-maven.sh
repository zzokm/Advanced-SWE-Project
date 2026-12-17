#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -eq 0 ]; then
  echo "Usage: $0 <maven-goal> [maven-goal...]"
  exit 2
fi

if command -v mvn >/dev/null 2>&1; then
  maven_command=(mvn)
elif [ -f ./mvnw ]; then
  maven_command=(bash ./mvnw)
else
  echo "Neither mvn nor the Maven wrapper is available"
  exit 2
fi

for attempt in 1 2 3; do
  echo "Maven attempt ${attempt}/3"
  if "${maven_command[@]}" -U "$@"; then
    exit 0
  fi

  if [ "$attempt" -eq 3 ]; then
    echo "Maven failed after 3 attempts"
    exit 1
  fi

  delay=$((attempt * 20))
  echo "Dependency resolution failed; retrying in ${delay} seconds..."
  sleep "$delay"
done
