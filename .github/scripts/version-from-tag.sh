#!/usr/bin/env bash
# Validate a GitHub release tag and emit VERSION_NAME, VERSION_CODE, and IS_PRERELEASE for Gradle/CI.
set -euo pipefail

TAG="${1:?tag required}"
RAW="${TAG#v}"

# Match strict SemVer: MAJOR.MINOR.PATCH with an optional -<channel>.<n> prerelease suffix.
# Supported prerelease channels (in promotion order): dev, alpha, beta, rc.
# Prerelease counter <n> must be a positive integer without leading zeros.
if [[ ! "$RAW" =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(-(dev|alpha|beta|rc)\.([1-9][0-9]*))?$ ]]; then
  echo "Unsupported release tag '$TAG'." >&2
  echo "Use a SemVer tag such as v2.13.0 or v2.13.0-dev.2 (channels: dev, alpha, beta, rc; positive counter without leading zeros)." >&2
  exit 1
fi

MAJOR="${BASH_REMATCH[1]}"
MINOR="${BASH_REMATCH[2]}"
PATCH="${BASH_REMATCH[3]}"
PRERELEASE_SUFFIX="${BASH_REMATCH[4]:-}"
CHANNEL="${BASH_REMATCH[5]:-}"
PRERELEASE_NUM="${BASH_REMATCH[6]:-}"

if (( ${#MAJOR} > 3 || ${#MINOR} > 2 || ${#PATCH} > 2 )); then
  echo "Version components exceed the supported versionCode range (major: 0..209, minor: 0..99, patch: 0..99)." >&2
  exit 1
fi

if (( MAJOR > 209 || MINOR > 99 || PATCH > 99 )); then
  echo "Version components must satisfy major 0..209, minor 0..99, patch 0..99." >&2
  exit 1
fi

# Encoding layout (fits cleanly inside Android's 1..2100000000 limit with spacing between releases):
#   VERSION_CODE = MAJOR * 10_000_000 + MINOR * 100_000 + PATCH * 1_000 + STAGE_CODE
#
# STAGE_CODE allocates 1,000 slots per (major, minor, patch):
#   dev.<n>   (1..199): 0   + n  ->   1..199
#   alpha.<n> (1..199): 200 + n  -> 201..399
#   beta.<n>  (1..199): 400 + n  -> 401..599
#   rc.<n>    (1..199): 600 + n  -> 601..799
#   stable            : 999
#
# Slots 800..998 are reserved for future pre-stable stages.
# Even v1.0.0-dev.1 (10000001) exceeds the highest legacy packed code v1.0.9 (1000009).
IS_PRERELEASE="false"
if [[ -z "$PRERELEASE_SUFFIX" ]]; then
  STAGE_CODE=999
else
  IS_PRERELEASE="true"
  if (( ${#PRERELEASE_NUM} > 3 || PRERELEASE_NUM < 1 || PRERELEASE_NUM > 199 )); then
    echo "Prerelease counter '$PRERELEASE_NUM' in '$TAG' must be between 1 and 199." >&2
    exit 1
  fi
  case "$CHANNEL" in
    dev)   STAGE_CODE=$(( PRERELEASE_NUM )) ;;
    alpha) STAGE_CODE=$(( 200 + PRERELEASE_NUM )) ;;
    beta)  STAGE_CODE=$(( 400 + PRERELEASE_NUM )) ;;
    rc)    STAGE_CODE=$(( 600 + PRERELEASE_NUM )) ;;
    *)
      echo "Unsupported prerelease channel '$CHANNEL' in '$TAG'." >&2
      exit 1
      ;;
  esac
fi

VERSION_CODE=$(( MAJOR * 10000000 + MINOR * 100000 + PATCH * 1000 + STAGE_CODE ))
VERSION_NAME="$RAW"

if (( VERSION_CODE < 1 || VERSION_CODE > 2100000000 )); then
  echo "Version '$RAW' produces an Android versionCode outside 1..2100000000." >&2
  exit 1
fi

echo "VERSION_NAME=$VERSION_NAME"
echo "VERSION_CODE=$VERSION_CODE"
echo "IS_PRERELEASE=$IS_PRERELEASE"
