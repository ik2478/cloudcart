# CloudCart

A small e-commerce store built to exercise the [**AWS Emulator**](https://docs.aws.amazon.com/emulator/latest/userguide/what-is-service.html) locally.

- **Backend:** Java 21 + Spring Boot 4 (Gradle) + AWS SDK for Java v2
- **Data:** Amazon DynamoDB table `cloudcart-products`
- **Images:** Amazon S3 bucket `cloudcart-images`
- **Frontend:** React (Vite) storefront with a product grid, search, categories, cart and a Manage page

Everything AWS runs on the AWS Emulator at `https://127.0.0.1:9297`. The backend refuses to start
without an emulator endpoint, so it can't reach real AWS by accident.

## Prerequisites

- JDK 21 (the Gradle wrapper is committed)
- Node.js 18+ and npm
- Docker (Rancher Desktop here: its CLI is `~/.rd/bin/docker`)
- AWS Emulator running in Docker on port 9297, with `~/.aws/emulator/9297.env` written
  (see "Emulator" below).You can also use the [aws-emulator](https://docs.aws.amazon.com/emulator/latest/userguide/getting-started-agent.html) skills agent to install the emulator

## Run it

```bash
# 1. Backend (http://localhost:8080). Creates the table and bucket and seeds 8 products if empty.
./scripts/run-backend.sh

# 2. Frontend (http://localhost:5173), in another terminal
cd frontend
npm install
npm run dev
```

## Test it

```bash
./scripts/test-backend.sh
```

`EmulatorIntegrationTest` runs the real DynamoDB and S3 code against the emulator: create, get,
scan, update, image upload/replace/download and delete. It uses its own table and bucket
(`cloudcart-products-it`, `cloudcart-images-it`). Without `AWS_ENDPOINT_URL` it is skipped.

## API

| Method | Path | What it does |
|---|---|---|
| `GET` | `/api/products?category=` | List products (DynamoDB Scan) |
| `GET` | `/api/products/{id}` | One product (GetItem) |
| `POST` | `/api/products` | Create: `{name, description, category, price, stock}` |
| `PUT` | `/api/products/{id}` | Update |
| `DELETE` | `/api/products/{id}` | Delete the item and its image |
| `POST` | `/api/products/{id}/image` | Upload an image (multipart field `file`; PNG, JPEG, GIF, WebP or SVG, max 5 MB) to S3 |
| `GET` | `/api/products/{id}/image` | Stream the image from S3 |

Errors come back as `{"error": "..."}`. AWS errors return `502` with the AWS error code.

## How it connects to the emulator

`scripts/emulator-env.sh` checks the emulator's health endpoint, sources
`~/.aws/emulator/9297.env` and stops unless `aws sts get-caller-identity` returns account
`000000000000`. The backend then reads:

| Variable | Used for |
|---|---|
| `AWS_ENDPOINT_URL` | `endpointOverride` on the DynamoDB and S3 clients (S3 also uses path-style addressing) |
| `AWS_CA_BUNDLE` | The emulator's per-run CA, trusted only by the AWS SDK's HTTP client (`AwsConfig`) |
| `AWS_SHARED_CREDENTIALS_FILE`, `AWS_CONFIG_FILE` | The emulator's per-run credentials |
| `AWS_REGION` | Region (`us-east-1`) |

The emulator generates a new certificate every time it starts. Restart the backend after
restarting the emulator.

## Emulator

The emulator keeps everything in memory. When it restarts, the table, bucket and products are
gone, and the backend recreates and reseeds them on its next start.

```bash
~/.rd/bin/docker ps --filter name=aws-emulator      # is it running?
~/.rd/bin/docker stop aws-emulator                  # stop it (state is lost)
( . ~/.aws/emulator/9297.env && aws dynamodb scan --table-name cloudcart-products --select COUNT )
( . ~/.aws/emulator/9297.env && aws s3 ls s3://cloudcart-images --recursive )
```

To start it again after stopping:

```bash
mkdir -p ~/.aws/emulator/9297
~/.rd/bin/docker run -d --rm --name aws-emulator --network aws-emulator \
  --cap-drop ALL --security-opt no-new-privileges --read-only \
  -p 127.0.0.1:9297:9297 \
  -v "$HOME/.aws/emulator/9297:/home/emulator/.aws/emulator/9297" aws-emulator
```

Telemetry is on by default. Add `-e EMULATOR_TELEMETRY=off` to that command to turn it off.

## Layout

```
backend/src/main/java/com/example/cloudcart/
  config/      AwsProperties, AwsConfig (SDK clients, emulator endpoint + CA)
  bootstrap/   AwsResourceInitializer (table + bucket), CatalogSeeder (sample data)
  model/       Product (DynamoDB bean)
  repository/  ProductRepository (DynamoDB enhanced client)
  service/     ProductService, ImageStorage (S3)
  controller/  ProductController, ApiExceptionHandler
frontend/src/
  App.jsx, api.js, components/ (Header, Storefront, ProductModal, CartDrawer, Manage)
scripts/       emulator-env.sh, run-backend.sh, test-backend.sh
```
