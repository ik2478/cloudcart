# Sourced by the other scripts: points the AWS SDK at the AWS Emulator on port 9297 and
# refuses to continue unless requests really reach the emulator (account 000000000000).
PORT="${EMULATOR_PORT:-9297}"
ENV_FILE="$HOME/.aws/emulator/$PORT.env"
CA="$HOME/.aws/emulator/$PORT/ca.pem"

if [ ! -f "$ENV_FILE" ]; then
  echo "Missing $ENV_FILE - set up the AWS Emulator first." >&2; exit 1
fi
if ! curl -sf --max-time 3 --cacert "$CA" "https://127.0.0.1:$PORT/__admin/health" >/dev/null; then
  echo "AWS Emulator is not answering on 127.0.0.1:$PORT. Start it with:" >&2
  echo "  docker start aws-emulator   (or the docker run command from the README)" >&2
  exit 1
fi
. "$ENV_FILE"
if command -v aws >/dev/null; then
  acct=$(aws sts get-caller-identity --query Account --output text 2>/dev/null || true)
  if [ "$acct" != "000000000000" ]; then
    echo "Requests are not reaching the emulator (account: '${acct:-none}'). Stopping." >&2; exit 1
  fi
fi
echo "Using AWS Emulator at $AWS_ENDPOINT_URL"
