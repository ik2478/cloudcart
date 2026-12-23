# CloudCart

A small e-commerce store built to exercise the [**AWS Emulator**](https://docs.aws.amazon.com/emulator/latest/userguide/what-is-service.html) locally.

- **Backend:** Java 21 + Spring Boot 4 (Gradle) + AWS SDK for Java v2
- **Data:** Amazon DynamoDB table `cloudcart-products`
- **Images:** Amazon S3 bucket `cloudcart-images`
- **Frontend:** React (Vite) storefront with a product grid, search, categories, cart and a Manage page

Everything AWS runs on the AWS Emulator at `https://127.0.0.1:9297`. The backend refuses to start
without an emulator endpoint, so it can't reach real AWS by accident.

<img width="1200" height="800" alt="Screenshot 2026-12-01 at 11 24 34 AM" src="https://github.com/user-attachments/assets/e4a8b381-e80f-4e5b-a2c8-dcad1736f97b" />


## Prerequisites

- JDK 21 (the Gradle wrapper is committed)
- Node.js 18+ and npm
- Docker
- AWS Emulator running in Docker on port 9297, with [`~/.aws/emulator/9297.env`](https://docs.aws.amazon.com/emulator/latest/userguide/point-sdk-to-emulator.html#point-sdk-env) written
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

### Build the image

There is no prebuilt AWS Emulator image. `emulator/Dockerfile` builds one from the latest LTS
Linux package for your machine's CPU (arm64 or x86-64):

```dockerfile
FROM public.ecr.aws/amazonlinux/amazonlinux:2023-minimal
ARG TARGETARCH
RUN case "$TARGETARCH" in arm64) a=aarch64 ;; amd64) a=x86_64 ;; *) exit 1 ;; esac \
    && curl -fsSLo /tmp/aws-emulator.rpm \
       "https://downloads.aws.com/aws-emulator/packages/aws-emulator/LTS/latest/aws-emulator-$a.rpm" \
    && rpm -i /tmp/aws-emulator.rpm && rm /tmp/aws-emulator.rpm \
    && mkdir -p /home/emulator && chown 1000 /home/emulator
USER 1000
ENV HOME=/home/emulator
ENV PATH=/opt/aws-emulator/bin:$PATH
EXPOSE 9297
ENTRYPOINT ["aws-emulator", "-b", "0.0.0.0"]
```

It installs the emulator on Amazon Linux 2023, runs it as a non-root user (UID 1000) and starts it
listening on all interfaces so Docker's port mapping can reach it. Arguments after the image name in
`docker run` (such as `-p $PORT`) are appended to the `aws-emulator` command.

Build it from the repo root:

```bash
docker build --pull --no-cache -t aws-emulator emulator
```

`--pull` fetches the newest base image and `--no-cache` downloads the emulator package again, so
running the same command later upgrades the emulator.

### Run and manage it

The emulator keeps everything in memory. When it restarts, the table, bucket and products are
gone, and the backend recreates and reseeds them on its next start.

```bash
mkdir -p ~/.aws/emulator/9297
PORT=9297
docker run --rm --memory=2g --memory-swap=2g -p 127.0.0.1:$PORT:$PORT \
  -e HOME="$HOME" -v "$HOME/.aws/emulator:$HOME/.aws/emulator" \
  aws-emulator -p $PORT
( . ~/.aws/emulator/9297.env && aws dynamodb scan --table-name cloudcart-products --select COUNT )
( . ~/.aws/emulator/9297.env && aws s3 ls s3://cloudcart-images --recursive )  
```

Telemetry is on by default. Add `-e EMULATOR_TELEMETRY=off` to that command to turn it off.

## Project structure

```
cloudcart/
├── README.md
├── .gitignore
├── emulator/
│   └── Dockerfile                     # Builds the aws-emulator image (see "Emulator")
├── scripts/
│   ├── emulator-env.sh                # Sourced by the others: checks the emulator is up, loads
│   │                                  #   ~/.aws/emulator/9297.env, verifies account 000000000000
│   ├── run-backend.sh                 # Starts the backend against the emulator (./gradlew bootRun)
│   └── test-backend.sh                # Runs the backend tests against the emulator (./gradlew test)
├── backend/                           # Spring Boot 4 + AWS SDK for Java v2 (Gradle, JDK 21)
│   ├── build.gradle                   # Dependencies, AWS SDK BOM, test logging
│   ├── settings.gradle
│   ├── gradlew                        # Gradle wrapper (no local Gradle install needed)
│   ├── gradle/wrapper/
│   └── src/
│       ├── main/
│       │   ├── resources/
│       │   │   └── application.yml    # Port, upload limits, emulator endpoint, table and bucket names
│       │   └── java/com/example/cloudcart/
│       │       ├── CloudCartApplication.java       # Entry point
│       │       ├── config/
│       │       │   ├── AwsProperties.java          # cloudcart.aws.* settings
│       │       │   └── AwsConfig.java              # DynamoDB and S3 clients: emulator endpoint,
│       │       │                                   #   path-style S3, trust for the emulator's CA
│       │       ├── bootstrap/
│       │       │   ├── AwsResourceInitializer.java # Creates the table and bucket before the server starts
│       │       │   └── CatalogSeeder.java          # Seeds 8 sample products with generated SVG images
│       │       ├── model/
│       │       │   └── Product.java                # DynamoDB item (partition key: id)
│       │       ├── dto/
│       │       │   ├── ProductRequest.java         # Validated create/update body
│       │       │   └── ProductResponse.java        # API response, with the image URL
│       │       ├── repository/
│       │       │   └── ProductRepository.java      # DynamoDB enhanced client: scan, get, put, delete
│       │       ├── service/
│       │       │   ├── ProductService.java         # Product logic, image attach/replace/delete
│       │       │   ├── ImageStorage.java           # S3 put/get/delete, allowed image types
│       │       │   └── NotFoundException.java
│       │       └── controller/
│       │           ├── ProductController.java      # REST API under /api/products
│       │           └── ApiExceptionHandler.java    # Errors as {"error": "..."}; AWS errors as 502
│       └── test/java/com/example/cloudcart/
│           └── EmulatorIntegrationTest.java        # DynamoDB + S3 round trip on the emulator
└── frontend/                          # React 18 + Vite
    ├── package.json
    ├── vite.config.js                 # Dev server on 5173, proxies /api to the backend on 8080
    ├── index.html
    └── src/
        ├── main.jsx                   # React entry point
        ├── App.jsx                    # Page shell: view switching, product loading, cart state
        ├── api.js                     # Fetch wrapper for the backend API, price formatting
        ├── styles.css                 # All styling
        └── components/
            ├── Header.jsx             # Logo, search, Shop/Manage tabs, cart button
            ├── Storefront.jsx         # Hero, category chips, sorting, product grid
            ├── ProductModal.jsx       # Product detail popup with quantity picker
            ├── CartDrawer.jsx         # Slide-out cart with quantities, total, demo checkout
            ├── Manage.jsx             # Add/edit/delete products, image upload, catalog table
            └── ProductImage.jsx       # Product image with a placeholder when there is none
```

Not committed (see `.gitignore`): `frontend/node_modules/`, `backend/build/`, `backend/.gradle/`
and `.aws-emulator/` (local logs). The emulator's per-run files live in `~/.aws/emulator/9297/`,
outside the repo.

## License

[Apache License 2.0](LICENSE)
