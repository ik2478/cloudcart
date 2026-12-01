#!/usr/bin/env bash
# Start the CloudCart backend against the AWS Emulator.
set -euo pipefail
. "$(dirname "$0")/emulator-env.sh"
cd "$(dirname "$0")/../backend"
exec ./gradlew bootRun
