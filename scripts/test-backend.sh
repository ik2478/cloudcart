#!/usr/bin/env bash
# Run the backend tests, including the DynamoDB + S3 integration test, against the AWS Emulator.
set -euo pipefail
. "$(dirname "$0")/emulator-env.sh"
cd "$(dirname "$0")/../backend"
exec ./gradlew test --rerun-tasks "$@"
