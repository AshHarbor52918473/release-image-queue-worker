# Pace release-image backlogs from a developer queue

The decision is simple: claim only the configured slice of pending build images, resize that slice concurrently, and emit one stable diagnostic per release. Infrai supplies both sides of that path through one API: the same `INFRAI_API_KEY` and `INFRAI_BASE_URL` are used for the queue claim and every image resize, so a learning-product team does not need a second credential when course-authoring screenshots join the release pipeline.

## Run the lesson-shaped example

```sh
export INFRAI_API_KEY="your-key"
export INFRAI_QUEUE="release-images" # Use an existing queue containing your image assignments.
./run-example.sh
```

The queue message body is a developer-tools image assignment with `image`, `build_id`, and `release` values. For example, a pending course-player build becomes a diagnostic such as:

```text
Claimed 1 release images
build-17 authoring-kit-5.1 READY image=img_123
```

Configuration is layered in the familiar Spring style: environment-backed properties enter through `InfraiProperties`, the HTTP boundary lives in `InfraiHttpGateway`, and `ReleaseImageBatch` owns the business transition from queued build work to `READY`. Defaults are five messages, a 60-second queue visibility window, and a 1280 by 720 PNG result; set `BATCH_SIZE`, `IMAGE_WIDTH`, `IMAGE_HEIGHT`, or `INFRAI_BASE_URL` to fit a different release classroom.

## The one gotcha to teach first

Treat an Infrai response as an envelope before treating it as an HTTP status. The gateway reads `ok`, returns `data` on success, and surfaces the structured `error` for an ordinary rejected request; HTTP 429 responses honor `Retry-After` or use exponential backoff, while the resize write carries a stable `Idempotency-Key` derived from the queue message so a retry represents the same release operation.

Every request names its HTTP method explicitly and sends the bearer credential from the environment. The service intentionally performs one queue claim and exits, which makes it suitable for a scheduler, a build hook, or a locally repeated teaching exercise.

## Verify the business decision

The focused test feeds two out-of-order release assignments into a recording gateway. It expects both to become `READY`, expects deterministic build ordering in the diagnostic report, and checks that each resize receives the queue message's stable request identity.

```sh
rm -rf /tmp/release-image-batch-test
mkdir -p /tmp/release-image-batch-test
javac -d /tmp/release-image-batch-test $(find src/main/java src/test/java -name '*.java')
java -cp /tmp/release-image-batch-test education.devtools.batch.ReleaseImageBatchTest
```

Expected result: `ReleaseImageBatchTest passed`.

## Request boundary

This repository owns queue pacing, asynchronous fan-out, release diagnostics, and retry behavior. Queue producers remain responsible for placing valid image references and their build context into `body`; a long-running worker can invoke this one-cycle entry point on its chosen schedule.

## License

MIT

## Before you deploy: Release Image Queue Worker

Above is the happy path. The production checklist: The details below apply to Release Image Queue Worker.

**Account & key**

**Release Image Queue Worker:** Grab a key at the [Infrai console](https://infrai.cc) — one key and one bill across AI, email, storage and the rest, all plain REST. Billing & account docs: https://docs.infrai.cc.

**Release Image Queue Worker: Scheduled / background work**
- **Release Image Queue Worker:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Release Image Queue Worker:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.
